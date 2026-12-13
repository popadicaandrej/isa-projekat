package com.onlykicks.sneaker;

import com.onlykicks.common.ApiException;
import com.onlykicks.common.CursorPage;
import com.onlykicks.common.Sql;
import com.onlykicks.sneaker.SneakerDtos.BrandRef;
import com.onlykicks.sneaker.SneakerDtos.ImageDto;
import com.onlykicks.sneaker.SneakerDtos.SizeDto;
import com.onlykicks.sneaker.SneakerDtos.SneakerCard;
import com.onlykicks.sneaker.SneakerDtos.SneakerDetail;
import com.onlykicks.storage.StorageService;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Citanje patika (katalog i detalji) direktno u SQL-u.
 * Keyset paginacija radi za sva tri sortiranja; kursor sadrzi vrednost po kojoj se sortira i id.
 */
@Repository
public class SneakerQueries {

    private static final int COUNT_LIMIT = 10_000;

    public record Filter(String q, Long brandId, Integer size, boolean inStock, String sort) {
    }

    private record Row(long id, String name, String brand, int totalStock) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final StorageService storage;

    public SneakerQueries(NamedParameterJdbcTemplate jdbc, StorageService storage) {
        this.jdbc = jdbc;
        this.storage = storage;
    }

    public CursorPage<SneakerCard> search(Filter filter, String cursor, int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String where = buildWhere(filter, params);
        String sort = filter.sort() == null ? "newest" : filter.sort();

        String pageWhere = where;
        String orderBy;
        String[] parts = cursor == null || cursor.isBlank() ? null : decodeCursor(cursor);
        switch (sort) {
            case "name" -> {
                orderBy = "lower(s.name), s.id";
                if (parts != null) {
                    params.addValue("cName", parts[0]).addValue("cId", parseLong(parts[1]));
                    pageWhere = Sql.and(where, "(lower(s.name), s.id) > (:cName, :cId)");
                }
            }
            case "stock" -> {
                orderBy = "s.total_stock DESC, s.id DESC";
                if (parts != null) {
                    params.addValue("cStock", (int) parseLong(parts[0])).addValue("cId", parseLong(parts[1]));
                    pageWhere = Sql.and(where, "(s.total_stock, s.id) < (:cStock, :cId)");
                }
            }
            case "newest" -> {
                orderBy = "s.id DESC";
                if (parts != null) {
                    params.addValue("cId", parseLong(parts[0]));
                    pageWhere = Sql.and(where, "s.id < :cId");
                }
            }
            default -> throw ApiException.badRequest("Unknown sort.");
        }
        params.addValue("limit", limit + 1);

        List<Row> rows = new ArrayList<>(jdbc.query("""
                        SELECT s.id, s.name, b.name AS brand, s.total_stock
                        FROM sneakers s JOIN brands b ON b.id = s.brand_id
                        """ + pageWhere + " ORDER BY " + orderBy + " LIMIT :limit",
                params, (rs, i) -> new Row(rs.getLong("id"), rs.getString("name"), rs.getString("brand"),
                        rs.getInt("total_stock"))));

        String nextCursor = null;
        if (rows.size() > limit) {
            rows.remove(rows.size() - 1);
            Row last = rows.get(rows.size() - 1);
            nextCursor = switch (sort) {
                case "name" -> encodeCursor(last.name().toLowerCase(Locale.ROOT), String.valueOf(last.id()));
                case "stock" -> encodeCursor(String.valueOf(last.totalStock()), String.valueOf(last.id()));
                default -> encodeCursor(String.valueOf(last.id()));
            };
        }
        return new CursorPage<>(toCards(rows), nextCursor, count(where, params));
    }

    public SneakerDetail detail(long id) {
        MapSqlParameterSource params = new MapSqlParameterSource("id", id);
        List<SneakerDetail> found = jdbc.query("""
                        SELECT s.id, s.name, s.version, b.id AS brand_id, b.name AS brand_name
                        FROM sneakers s JOIN brands b ON b.id = s.brand_id
                        WHERE s.id = :id
                        """, params,
                (rs, i) -> new SneakerDetail(rs.getLong("id"), rs.getString("name"), reference(rs.getLong("id")),
                        new BrandRef(rs.getLong("brand_id"), rs.getString("brand_name")), List.of(), List.of(),
                        rs.getLong("version")));
        if (found.isEmpty()) {
            throw ApiException.notFound("This sneaker doesn't exist.");
        }
        SneakerDetail base = found.get(0);
        List<ImageDto> images = jdbc.query(
                "SELECT image_key FROM sneaker_images WHERE sneaker_id = :id ORDER BY position", params,
                (rs, i) -> new ImageDto(rs.getString("image_key"), storage.publicUrl(rs.getString("image_key"))));
        List<SizeDto> sizes = jdbc.query(
                "SELECT size, quantity FROM sneaker_sizes WHERE sneaker_id = :id ORDER BY size", params,
                (rs, i) -> new SizeDto(rs.getInt("size"), rs.getInt("quantity")));
        return new SneakerDetail(base.id(), base.name(), base.reference(), base.brand(), images, sizes,
                base.version());
    }

    private List<SneakerCard> toCards(List<Row> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource params = new MapSqlParameterSource("ids", rows.stream().map(Row::id).toList());
        Map<Long, List<SizeDto>> sizes = new HashMap<>();
        jdbc.query("SELECT sneaker_id, size, quantity FROM sneaker_sizes WHERE sneaker_id IN (:ids)", params, rs -> {
            sizes.computeIfAbsent(rs.getLong("sneaker_id"), k -> new ArrayList<>())
                    .add(new SizeDto(rs.getInt("size"), rs.getInt("quantity")));
        });
        Map<Long, String> covers = new HashMap<>();
        jdbc.query("SELECT sneaker_id, image_key FROM sneaker_images WHERE sneaker_id IN (:ids) AND position = 0",
                params, rs -> {
                    covers.put(rs.getLong("sneaker_id"), rs.getString("image_key"));
                });

        List<SneakerCard> cards = new ArrayList<>();
        for (Row row : rows) {
            List<SizeDto> all = sizes.getOrDefault(row.id(), List.of());
            // Top 5: velicine na stanju sa najvise parova, prikazane po redu velicina
            List<Integer> top = all.stream()
                    .filter(s -> s.quantity() > 0)
                    .sorted(Comparator.comparingInt(SizeDto::quantity).reversed())
                    .limit(5)
                    .map(SizeDto::size)
                    .sorted()
                    .toList();
            boolean lowStock = all.stream().anyMatch(s -> s.quantity() >= 1 && s.quantity() <= 3);
            cards.add(new SneakerCard(row.id(), row.name(), row.brand(), storage.publicUrl(covers.get(row.id())),
                    top, lowStock));
        }
        return cards;
    }

    private String buildWhere(Filter filter, MapSqlParameterSource params) {
        String where = "";
        if (filter.q() != null && !filter.q().isBlank()) {
            String q = filter.q().trim().toLowerCase(Locale.ROOT);
            // Za 1-2 znaka trigram indeks ne pomaze, pa se trazi po pocetku naziva
            String pattern = q.length() < 3 ? Sql.escapeLike(q) + "%" : "%" + Sql.escapeLike(q) + "%";
            params.addValue("q", pattern);
            // Brendova je malo, pa se odgovarajuci id-jevi nadju unapred. Podupit unutar OR-a bi
            // naterao bazu da proveri svaku patiku redom, umesto da koristi indeks nad nazivom.
            List<Long> brandIds = jdbc.queryForList("SELECT id FROM brands WHERE lower(name) LIKE :q",
                    params, Long.class);
            if (brandIds.isEmpty()) {
                where = Sql.and(where, "lower(s.name) LIKE :q");
            } else {
                params.addValue("qBrandIds", brandIds);
                where = Sql.and(where, "(lower(s.name) LIKE :q OR s.brand_id IN (:qBrandIds))");
            }
        }
        if (filter.brandId() != null) {
            params.addValue("brandId", filter.brandId());
            where = Sql.and(where, "s.brand_id = :brandId");
        }
        if (filter.size() != null) {
            params.addValue("size", filter.size());
            where = Sql.and(where, """
                    EXISTS (SELECT 1 FROM sneaker_sizes z
                            WHERE z.sneaker_id = s.id AND z.size = :size AND z.quantity > 0)""");
        }
        if (filter.inStock()) {
            where = Sql.and(where, "s.total_stock > 0");
        }
        return where;
    }

    private long count(String where, MapSqlParameterSource params) {
        if (where.isEmpty()) {
            Long estimate = jdbc.queryForObject(
                    "SELECT reltuples::bigint FROM pg_class WHERE oid = 'sneakers'::regclass",
                    new MapSqlParameterSource(), Long.class);
            if (estimate != null && estimate > 0) {
                return estimate;
            }
        }
        params.addValue("countLimit", COUNT_LIMIT);
        Long count = jdbc.queryForObject(
                "SELECT count(*) FROM (SELECT 1 FROM sneakers s " + where + " LIMIT :countLimit) t",
                params, Long.class);
        return count == null ? 0 : count;
    }

    static String reference(long id) {
        return "OK-%07d".formatted(id);
    }

    private static String encodeCursor(String... parts) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(String.join("\n", parts).getBytes(StandardCharsets.UTF_8));
    }

    private static String[] decodeCursor(String cursor) {
        try {
            String text = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            return text.split("\n", -1);
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Invalid cursor.");
        }
    }

    private static long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("Invalid cursor.");
        }
    }
}
