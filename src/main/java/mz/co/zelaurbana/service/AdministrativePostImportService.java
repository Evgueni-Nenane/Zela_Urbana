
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
public class AdministrativePostImportService {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public AdministrativePostImportService(
            JdbcTemplate jdbcTemplate,
            ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void importAdministrativePosts() throws IOException {

        ClassPathResource resource = new ClassPathResource(
                "geojson/postos_administrativos.geojson"
        );

        try (InputStream input = resource.getInputStream()) {

            JsonNode root = objectMapper.readTree(input);
            JsonNode features = root.get("features");

            String sql = """
                INSERT INTO administrative_post (
                source_id,
                code,
                name,
                geometry,
                district_id
                )
                SELECT
                ?, ?, ?,
                ST_Multi(
                ST_SetSRID(
                    ST_GeomFromGeoJSON(?),
                    4326
                )
                ),
                district_id
                FROM district
                WHERE source_id = ?
            """;

            int total = 0;

            for (JsonNode feature : features) {

                JsonNode properties = feature.get("properties");

                String sourceId = properties
                        .get("id_posto").asString();

                String code = properties
                        .get("codigo_posto").asString();

                String name = properties
                        .get("nome").asString();

                String districtSourceId = properties
                        .get("id_distrito").asString();

                String geoJson = feature
                        .get("geometry").toString();

                int inserted = jdbcTemplate.update(
                        sql,
                        sourceId,
                        code,
                        name,
                        geoJson,
                        districtSourceId
                );

                if (inserted != 1) {
                    throw new IllegalStateException(
                            "Não foi possível associar o posto "
                                    + name + " ao distrito "
                                    + districtSourceId
                    );
                }

                total++;
            }

            System.out.println(
                    "Postos administrativos importados: " + total
            );
        }
    }
}
