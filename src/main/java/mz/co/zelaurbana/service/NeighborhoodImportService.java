
package mz.co.zelaurbana.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.InputStream;

@Service
public class NeighborhoodImportService {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public NeighborhoodImportService(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void importNeighborhoods() throws Exception {
        ClassPathResource resource = new ClassPathResource("geojson/bairros.geojson");

        try (InputStream inputStream = resource.getInputStream()) {
            JsonNode root = objectMapper.readTree(inputStream);
            JsonNode features = root.get("features");

            if (features == null || !features.isArray()) {
                throw new IllegalStateException("O GeoJSON não contém uma lista válida de features.");
            }

            int imported = 0;

            for (JsonNode feature : features) {
                JsonNode properties = feature.get("properties");
                JsonNode geometry = feature.get("geometry");

                String provinceCode = properties.path("codigo_provincia").asString();

                // Importar apenas Maputo Província e Maputo Cidade.
                if (!provinceCode.equals("10") && !provinceCode.equals("11")) {
                    continue;
                }

                String sourceId = properties.path("id").asString();
                String name = properties.path("nome").asString();
                String districtSourceId = properties.path("id_distrito").asString();

                JsonNode postNode = properties.get("id_posto");
                String postSourceId = (postNode == null || postNode.isNull()) ? null : postNode.asString();

                if (sourceId.isBlank() || name.isBlank() || districtSourceId.isBlank() || geometry == null || geometry.isNull()) {
                    throw new IllegalStateException("Dados obrigatórios ausentes no bairro: " + sourceId);
                }

                // Procurar o distrito e obter o respetivo ID.
                Long districtId = jdbcTemplate.query(
                        """
                        SELECT district_id
                        FROM district
                        WHERE source_id = ?
                          AND province_id = (
                              SELECT province_id
                              FROM province
                              WHERE code = ?
                          )
                        """,
                        rs -> rs.next() ? rs.getLong("district_id") : null,
                        districtSourceId,
                        provinceCode
                );

                if (districtId == null) {
                    throw new IllegalStateException("Distrito não encontrado para o bairro " + name + " (" + districtSourceId + ")");
                }

                // Associação opcional ao posto administrativo.
                Long administrativePostId = null;

                if (postSourceId != null) {
                    administrativePostId = jdbcTemplate.query(
                            """
                            SELECT administrative_post_id
                            FROM administrative_post
                            WHERE source_id = ?
                              AND district_id = ?
                            """,
                            rs -> rs.next() ? rs.getLong("administrative_post_id") : null,
                            postSourceId,
                            districtId
                    );

                    if (administrativePostId == null) {
                        throw new IllegalStateException("Posto administrativo não encontrado ou incompatível com o distrito. Bairro: " + name + ", posto: " + postSourceId);
                    }
                }

                String geometryJson = objectMapper.writeValueAsString(geometry);

                jdbcTemplate.update(
                        """
                        INSERT INTO neighborhood (
                            source_id,
                            name,
                            geometry,
                            district_id,
                            administrative_post_id
                        )
                        VALUES (
                            ?,
                            ?,
                            ST_Multi(
                                ST_SetSRID(
                                    ST_GeomFromGeoJSON(?),
                                    4326
                                )
                            ),
                            ?,
                            ?
                        )
                        """,
                        sourceId,
                        name,
                        geometryJson,
                        districtId,
                        administrativePostId
                );

                imported++;
            }

            System.out.println("Bairros importados: " + imported);
        }
    }
}
