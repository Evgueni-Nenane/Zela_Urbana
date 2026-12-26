package mz.co.zelaurbana.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;

@Service
public class ProvinceImportService {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public ProvinceImportService(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }
    @Transactional
    public void importProvinces() throws IOException {
        String sql = """
                INSERT INTO province (
                   code,
                   name,
                   geometry
               )
               VALUES (
                   ?,
                   ?,
                   ST_Multi(
                       ST_SetSRID(
                           ST_GeomFromGeoJSON(?),
                           4326
                       )
                   )
               )
               """;
        try (InputStream input = new ClassPathResource(
                "geojson/provincias.geojson").getInputStream()) {

            JsonNode root = objectMapper.readTree(input);
            JsonNode features = root.get("features");

            for (JsonNode feature : features) {
                JsonNode properties = feature.get("properties");
                JsonNode geometry = feature.get("geometry");

                String code = properties.get("codigo_provincia").asString();
                String name = properties.get("nome").asString();
                String geoJson = geometry.toString();

                jdbcTemplate.update(
                        sql,
                        code,
                        name,
                        geoJson
                );
            }
        }
    }
}
