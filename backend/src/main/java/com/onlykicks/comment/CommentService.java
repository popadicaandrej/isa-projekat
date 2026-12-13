package com.onlykicks.comment;

import com.onlykicks.common.ApiException;
import com.onlykicks.common.CursorPage;
import com.onlykicks.common.Sql;
import com.onlykicks.security.AuthUser;
import com.onlykicks.storage.StorageService;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CommentService {

    static final int MAX_DEPTH = 4;
    private static final int MAX_TEXT = 2000;

    private static final String COLUMNS = """
            c.id, c.parent_id, c.depth, c.text, c.created_at, c.edited_at,
            u.id AS author_id, u.first_name, u.last_name, u.role, u.profile_image_key""";

    private record Row(long id, Long parentId, CommentDto dto) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final StorageService storage;

    public CommentService(NamedParameterJdbcTemplate jdbc, StorageService storage) {
        this.jdbc = jdbc;
        this.storage = storage;
    }

    /**
     * Strana korenskih komentara (najnoviji prvi) zajedno sa celim stablom odgovora.
     * Sve se ucitava jednim WITH RECURSIVE upitom, a stablo se sklapa u Javi.
     */
    @Transactional(readOnly = true)
    public CursorPage<CommentDto> page(long sneakerId, String cursor, int limit, AuthUser viewer) {
        requireSneaker(sneakerId);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("sneakerId", sneakerId)
                .addValue("limit", limit + 1);
        String cursorCondition = "";
        if (cursor != null && !cursor.isBlank()) {
            params.addValue("cursor", Sql.parseIdCursor(cursor));
            cursorCondition = "AND c.id < :cursor";
        }

        String sql = """
                WITH RECURSIVE tree AS (
                    (SELECT c.id FROM comments c
                     WHERE c.sneaker_id = :sneakerId AND c.parent_id IS NULL %s
                     ORDER BY c.id DESC
                     LIMIT :limit)
                    UNION ALL
                    SELECT c.id FROM comments c JOIN tree t ON c.parent_id = t.id
                )
                SELECT %s
                FROM tree
                JOIN comments c ON c.id = tree.id
                JOIN users u ON u.id = c.author_id
                """.formatted(cursorCondition, COLUMNS);
        List<Row> rows = jdbc.query(sql, params, rowMapper(viewer));

        Map<Long, CommentDto> byId = new LinkedHashMap<>();
        for (Row row : rows) {
            byId.put(row.id(), row.dto());
        }
        List<CommentDto> roots = new ArrayList<>();
        for (Row row : rows) {
            if (row.parentId() == null) {
                roots.add(row.dto());
            } else {
                CommentDto parent = byId.get(row.parentId());
                if (parent != null) {
                    parent.replies().add(row.dto());
                }
            }
        }
        Comparator<CommentDto> newestFirst = Comparator.comparingLong(CommentDto::id).reversed();
        byId.values().forEach(c -> c.replies().sort(newestFirst));
        roots.sort(newestFirst);

        String nextCursor = null;
        if (roots.size() > limit) {
            roots = new ArrayList<>(roots.subList(0, limit));
            nextCursor = String.valueOf(roots.get(roots.size() - 1).id());
        }
        Long total = jdbc.queryForObject("SELECT count(*) FROM comments WHERE sneaker_id = :sneakerId",
                params, Long.class);
        return new CursorPage<>(roots, nextCursor, total);
    }

    @Transactional
    public CommentDto create(long sneakerId, String text, Long parentId, AuthUser author) {
        String cleanText = cleanText(text);
        requireSneaker(sneakerId);
        int depth = 0;
        if (parentId != null) {
            List<Integer> parentDepth = jdbc.queryForList(
                    "SELECT depth FROM comments WHERE id = :parentId AND sneaker_id = :sneakerId",
                    new MapSqlParameterSource().addValue("parentId", parentId).addValue("sneakerId", sneakerId),
                    Integer.class);
            if (parentDepth.isEmpty()) {
                throw ApiException.notFound("The comment you're replying to no longer exists.");
            }
            depth = parentDepth.get(0) + 1;
            if (depth > MAX_DEPTH) {
                throw ApiException.badRequest("Replies can only go 5 levels deep.");
            }
        }
        Long id = jdbc.queryForObject("""
                        INSERT INTO comments (sneaker_id, parent_id, author_id, depth, text)
                        VALUES (:sneakerId, :parentId, :authorId, :depth, :text)
                        RETURNING id
                        """,
                new MapSqlParameterSource()
                        .addValue("sneakerId", sneakerId)
                        .addValue("parentId", parentId)
                        .addValue("authorId", author.id())
                        .addValue("depth", depth)
                        .addValue("text", cleanText),
                Long.class);
        return load(id, author);
    }

    @Transactional
    public CommentDto update(long commentId, String text, AuthUser user) {
        String cleanText = cleanText(text);
        long authorId = authorOf(commentId);
        if (authorId != user.id()) {
            throw ApiException.forbidden("You can only edit your own comments.");
        }
        jdbc.update("UPDATE comments SET text = :text, edited_at = now() WHERE id = :id",
                new MapSqlParameterSource().addValue("text", cleanText).addValue("id", commentId));
        return load(commentId, user);
    }

    /** Brise komentar i sve odgovore ispod njega (ON DELETE CASCADE nad parent_id). */
    @Transactional
    public void delete(long commentId, AuthUser user) {
        long authorId = authorOf(commentId);
        if (authorId != user.id() && !user.isAdmin()) {
            throw ApiException.forbidden("You can only delete your own comments.");
        }
        jdbc.update("DELETE FROM comments WHERE id = :id", new MapSqlParameterSource("id", commentId));
    }

    private CommentDto load(long id, AuthUser viewer) {
        List<Row> rows = jdbc.query("SELECT " + COLUMNS + """
                         FROM comments c JOIN users u ON u.id = c.author_id
                        WHERE c.id = :id""",
                new MapSqlParameterSource("id", id), rowMapper(viewer));
        return rows.get(0).dto();
    }

    // FOR UPDATE: izmena i brisanje istog komentara se ne preplicu
    private long authorOf(long commentId) {
        List<Long> author = jdbc.queryForList("SELECT author_id FROM comments WHERE id = :id FOR UPDATE",
                new MapSqlParameterSource("id", commentId), Long.class);
        if (author.isEmpty()) {
            throw ApiException.notFound("This comment no longer exists.");
        }
        return author.get(0);
    }

    private void requireSneaker(long sneakerId) {
        Boolean exists = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM sneakers WHERE id = :id)",
                new MapSqlParameterSource("id", sneakerId), Boolean.class);
        if (!Boolean.TRUE.equals(exists)) {
            throw ApiException.notFound("This sneaker doesn't exist.");
        }
    }

    private RowMapper<Row> rowMapper(AuthUser viewer) {
        return (rs, i) -> {
            long authorId = rs.getLong("author_id");
            String first = rs.getString("first_name");
            String last = rs.getString("last_name");
            boolean authorIsAdmin = "ADMIN".equals(rs.getString("role"));
            var author = new CommentDto.Author(authorId, first + " " + last,
                    initial(first) + initial(last), storage.publicUrl(rs.getString("profile_image_key")),
                    authorIsAdmin);
            boolean isAuthor = viewer != null && viewer.id() == authorId;
            boolean canDelete = isAuthor || (viewer != null && viewer.isAdmin());
            Timestamp edited = rs.getTimestamp("edited_at");
            long parent = rs.getLong("parent_id");
            Long parentId = rs.wasNull() ? null : parent;
            var dto = new CommentDto(rs.getLong("id"), rs.getString("text"),
                    rs.getTimestamp("created_at").toInstant(), edited == null ? null : edited.toInstant(),
                    rs.getInt("depth"), author, isAuthor, canDelete, new ArrayList<>());
            return new Row(dto.id(), parentId, dto);
        };
    }

    private static String cleanText(String text) {
        if (text == null || text.isBlank()) {
            throw ApiException.badRequest("Write something first.");
        }
        String trimmed = text.trim();
        if (trimmed.length() > MAX_TEXT) {
            throw ApiException.badRequest("Comments can have at most " + MAX_TEXT + " characters.");
        }
        return trimmed;
    }

    private static String initial(String name) {
        return name == null || name.isEmpty() ? "" : name.substring(0, 1).toUpperCase();
    }
}
