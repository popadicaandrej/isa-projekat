package com.onlykicks.factory;

import com.onlykicks.common.ApiException;
import com.onlykicks.common.CursorPage;
import com.onlykicks.common.Sql;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class FactoryService {

    private static final int COUNT_LIMIT = 10_000;

    public record FactoryRequest(String name, String address, String city, String country, Long version) {
    }

    private final FactoryRepository factories;
    private final NamedParameterJdbcTemplate jdbc;

    public FactoryService(FactoryRepository factories, NamedParameterJdbcTemplate jdbc) {
        this.factories = factories;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public FactoryDto get(long id) {
        return factories.findById(id).map(FactoryDto::from)
                .orElseThrow(() -> ApiException.notFound("This factory no longer exists."));
    }

    @Transactional
    public FactoryDto create(FactoryRequest request) {
        Factory factory = new Factory();
        apply(factory, request);
        return FactoryDto.from(factories.saveAndFlush(factory));
    }

    /**
     * Ako se verzija iz zahteva ne poklapa sa verzijom u bazi, neko je u medjuvremenu izmenio fabriku:
     * vraca se 409 sa trenutnim stanjem, da admin vidi sta je promenjeno.
     * Ako se izmena desi izmedju citanja i upisa, Hibernate baca ObjectOptimisticLockingFailureException,
     * koji kontroler takodje pretvara u 409.
     */
    @Transactional
    public FactoryDto update(long id, FactoryRequest request) {
        Factory factory = factories.findById(id)
                .orElseThrow(() -> ApiException.notFound("This factory no longer exists."));
        if (request.version() == null || request.version() != factory.getVersion()) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Someone else changed this factory in the meantime.", FactoryDto.from(factory));
        }
        apply(factory, request);
        return FactoryDto.from(factories.saveAndFlush(factory));
    }

    @Transactional
    public void delete(long id) {
        if (factories.deleteByIdReturningCount(id) == 0) {
            throw ApiException.notFound("This factory no longer exists.");
        }
    }

    public CursorPage<FactoryDto> search(String q, String country, String city, String cursor, int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String where = "";
        if (q != null && !q.isBlank()) {
            params.addValue("q", "%" + Sql.escapeLike(q.trim().toLowerCase(Locale.ROOT)) + "%");
            where = Sql.and(where, "(lower(name) LIKE :q OR lower(address) LIKE :q)");
        }
        if (country != null && !country.isBlank()) {
            params.addValue("country", Sql.escapeLike(country.trim().toLowerCase(Locale.ROOT)) + "%");
            where = Sql.and(where, "lower(country) LIKE :country");
        }
        if (city != null && !city.isBlank()) {
            params.addValue("city", Sql.escapeLike(city.trim().toLowerCase(Locale.ROOT)) + "%");
            where = Sql.and(where, "lower(city) LIKE :city");
        }

        String pageWhere = where;
        if (cursor != null && !cursor.isBlank()) {
            params.addValue("cursor", Sql.parseIdCursor(cursor));
            pageWhere = Sql.and(where, "id < :cursor");
        }
        params.addValue("limit", limit + 1);

        List<FactoryDto> rows = new ArrayList<>(jdbc.query(
                "SELECT id, name, address, city, country, version FROM factories " + pageWhere
                        + " ORDER BY id DESC LIMIT :limit",
                params, (rs, i) -> new FactoryDto(rs.getLong("id"), rs.getString("name"), rs.getString("address"),
                        rs.getString("city"), rs.getString("country"), rs.getLong("version"))));

        String nextCursor = null;
        if (rows.size() > limit) {
            rows.remove(rows.size() - 1);
            nextCursor = String.valueOf(rows.get(rows.size() - 1).id());
        }
        return new CursorPage<>(rows, nextCursor, count(where, params));
    }

    private long count(String where, MapSqlParameterSource params) {
        if (where.isEmpty()) {
            Long estimate = jdbc.queryForObject(
                    "SELECT reltuples::bigint FROM pg_class WHERE oid = 'factories'::regclass",
                    new MapSqlParameterSource(), Long.class);
            if (estimate != null && estimate > 0) {
                return estimate;
            }
        }
        params.addValue("countLimit", COUNT_LIMIT);
        Long count = jdbc.queryForObject(
                "SELECT count(*) FROM (SELECT 1 FROM factories " + where + " LIMIT :countLimit) t", params, Long.class);
        return count == null ? 0 : count;
    }

    private static void apply(Factory factory, FactoryRequest request) {
        factory.setName(required(request.name(), "Enter the factory name.", 150));
        factory.setAddress(required(request.address(), "Enter the address.", 255));
        factory.setCity(required(request.city(), "Enter the city.", 100));
        factory.setCountry(required(request.country(), "Enter the country.", 100));
    }

    private static String required(String value, String message, int maxLength) {
        if (value == null || value.isBlank()) {
            throw ApiException.badRequest(message);
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw ApiException.badRequest("Text is too long (max " + maxLength + " characters).");
        }
        return trimmed;
    }
}
