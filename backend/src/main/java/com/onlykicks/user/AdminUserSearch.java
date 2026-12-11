package com.onlykicks.user;

import com.onlykicks.common.ApiException;
import com.onlykicks.common.CursorPage;
import com.onlykicks.storage.StorageService;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pretraga korisnika za admin stranicu. Pisana u SQL-u da bi se tacno znalo koji indeks se koristi.
 * Paginacija je keyset (WHERE id < kursor ORDER BY id DESC), nikad OFFSET.
 */
@Repository
public class AdminUserSearch {

    // Brojanje sa filterima se zaustavlja ovde, da count nad milion redova ne bi trajao predugo
    static final int COUNT_LIMIT = 10_000;

    public record Filter(String q, Role role, Boolean active, Integer joinedWithinDays) {
    }

    public record UserRow(long id, String firstName, String lastName, String email, String role, boolean active,
                          Instant createdAt, String cardLast4, String avatarUrl) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final StorageService storage;

    public AdminUserSearch(NamedParameterJdbcTemplate jdbc, StorageService storage) {
        this.jdbc = jdbc;
        this.storage = storage;
    }

    public CursorPage<UserRow> search(Filter filter, String cursor, int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String where = buildWhere(filter, params);

        String pageWhere = where;
        if (cursor != null && !cursor.isBlank()) {
            params.addValue("cursor", parseCursor(cursor));
            pageWhere = and(where, "u.id < :cursor");
        }
        params.addValue("limit", limit + 1);

        String sql = """
                SELECT u.id, u.first_name, u.last_name, u.email, u.role, u.active, u.created_at,
                       right(u.card_number, 4) AS card_last4, u.profile_image_key
                FROM users u
                """ + pageWhere + """
                 ORDER BY u.id DESC
                LIMIT :limit
                """;
        List<UserRow> rows = new ArrayList<>(jdbc.query(sql, params, (rs, i) -> new UserRow(
                rs.getLong("id"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("email"),
                rs.getString("role"),
                rs.getBoolean("active"),
                rs.getTimestamp("created_at").toInstant(),
                rs.getString("card_last4"),
                storage.publicUrl(rs.getString("profile_image_key")))));

        String nextCursor = null;
        if (rows.size() > limit) {
            rows.remove(rows.size() - 1);
            nextCursor = String.valueOf(rows.get(rows.size() - 1).id());
        }
        return new CursorPage<>(rows, nextCursor, count(where, params));
    }

    /**
     * Bez filtera: procena iz statistike (pg_class.reltuples), bez citanja tabele.
     * Sa filterima: pravi count, ali najvise do COUNT_LIMIT redova.
     */
    private long count(String where, MapSqlParameterSource params) {
        if (where.isEmpty()) {
            Long estimate = jdbc.queryForObject(
                    "SELECT reltuples::bigint FROM pg_class WHERE oid = 'users'::regclass",
                    new MapSqlParameterSource(), Long.class);
            if (estimate != null && estimate > 0) {
                return estimate;
            }
        }
        params.addValue("countLimit", COUNT_LIMIT);
        Long count = jdbc.queryForObject(
                "SELECT count(*) FROM (SELECT 1 FROM users u " + where + " LIMIT :countLimit) t",
                params, Long.class);
        return count == null ? 0 : count;
    }

    private String buildWhere(Filter filter, MapSqlParameterSource params) {
        String where = "";
        String q = filter.q() == null ? "" : filter.q().trim().toLowerCase(Locale.ROOT);
        if (!q.isEmpty()) {
            String escaped = q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            if (q.length() < 3) {
                // Trigram indeks ne pomaze za 1-2 znaka, pa se trazi po pocetku imena, prezimena ili emaila
                params.addValue("prefix", escaped + "%");
                where = and(where, """
                        (lower(u.first_name) LIKE :prefix OR lower(u.last_name) LIKE :prefix
                         OR lower(u.email) LIKE :prefix)""");
            } else {
                params.addValue("contains", "%" + escaped + "%");
                where = and(where, """
                        (lower(u.first_name || ' ' || u.last_name) LIKE :contains
                         OR lower(u.email) LIKE :contains)""");
            }
        }
        if (filter.role() != null) {
            params.addValue("role", filter.role().name());
            where = and(where, "u.role = :role");
        }
        if (filter.active() != null) {
            params.addValue("active", filter.active());
            where = and(where, "u.active = :active");
        }
        if (filter.joinedWithinDays() != null) {
            params.addValue("joinedAfter",
                    java.sql.Timestamp.from(Instant.now().minus(filter.joinedWithinDays(), ChronoUnit.DAYS)));
            where = and(where, "u.created_at >= :joinedAfter");
        }
        return where;
    }

    private static String and(String where, String condition) {
        return where.isEmpty() ? "WHERE " + condition : where + " AND " + condition;
    }

    private static long parseCursor(String cursor) {
        try {
            return Long.parseLong(cursor);
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("Invalid cursor.");
        }
    }
}
