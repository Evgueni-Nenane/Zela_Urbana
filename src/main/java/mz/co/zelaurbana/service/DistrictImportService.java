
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
public class DistrictImportService {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public DistrictImportService(
            JdbcTemplate jdbcTemplate,
            ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void importDistricts() throws IOException {

        String sql = """
            INSERT INTO district (
                source_id,
                code,
                name,
                district_type,
                geometry,
                province_id
            )
            SELECT
                ?,
                ?,
                ?,
                ?,
                ST_Multi(
                    ST_SetSRID(
                        ST_GeomFromGeoJSON(?),
                        4326
                    )
                ),
                province_id
            FROM province
            WHERE code = ?
            """;

        try (InputStream input = new ClassPathResource(
                "geojson/distritos.geojson"
        ).getInputStream()) {

            JsonNode root = objectMapper.readTree(input);
            JsonNode features = root.get("features");

            if (features == null || !features.isArray() || features.isEmpty()) {
                throw new IllegalArgumentException("GeoJSON sem features válidas.");
            }

            for (JsonNode feature : features) {
                JsonNode properties = feature.get("properties");
                JsonNode geometry = feature.get("geometry");

                if (properties == null || geometry == null
                        || geometry.isNull()) {
                    throw new IllegalArgumentException(
                            "Feature sem propriedades ou geometria."
                    );
                }

                String sourceId = properties
                        .get("id_distrito").asString();

                String code = properties
                        .get("codigo_distrito").asString();

                String provinceCode = properties
                        .get("codigo_provincia").asString();

                String name = properties
                        .get("nome").asString();

                String sourceType = properties
                        .get("tipo").asString();

                String districtType = switch (sourceType) {
                    case "Distrito" -> "DISTRICT";
                    case "Distrito Municipal" -> "MUNICIPAL_DISTRICT";
                    default -> throw new IllegalArgumentException(
                            "Tipo desconhecido: " + sourceType
                    );
                };

                String geoJson = geometry.toString();

                int inserted = jdbcTemplate.update(
                        sql,
                        sourceId,
                        code,
                        name,
                        districtType,
                        geoJson,
                        provinceCode
                );

                if (inserted != 1) {
                    throw new IllegalStateException(
                            "Não foi possível associar o distrito "
                                    + name + " à província " + provinceCode
                    );
                }
            }
        }
    }
}
