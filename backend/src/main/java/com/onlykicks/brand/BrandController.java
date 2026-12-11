package com.onlykicks.brand;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class BrandController {

    public record BrandDto(long id, String name) {
    }

    private final JdbcTemplate jdbc;

    public BrandController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/brands")
    public List<BrandDto> brands() {
        return jdbc.query("SELECT id, name FROM brands ORDER BY name",
                (rs, i) -> new BrandDto(rs.getLong("id"), rs.getString("name")));
    }
}
