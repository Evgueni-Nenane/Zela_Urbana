package mz.co.zelaurbana.service;

import mz.co.zelaurbana.entity.AdministrativePost;
import mz.co.zelaurbana.entity.District;
import mz.co.zelaurbana.entity.Neighborhood;
import mz.co.zelaurbana.entity.Province;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.repository.AdministrativePostRepository;
import mz.co.zelaurbana.repository.DistrictRepository;
import mz.co.zelaurbana.repository.NeighborhoodRepository;
import mz.co.zelaurbana.repository.ProvinceRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class LocationResolutionService {

    private static final String RESOLVE_LOCATION_SQL = """
            WITH pt AS (
                SELECT ST_SetSRID(ST_MakePoint(?, ?), 4326) AS geom
            ),
            neighborhood_match AS (
                SELECT nb.neighborhood_id, nb.district_id, nb.administrative_post_id
                FROM neighborhood nb, pt
                WHERE ST_Covers(nb.geometry, pt.geom)
                ORDER BY nb.neighborhood_id
                LIMIT 1
            ),
            post_match AS (
                SELECT pa.administrative_post_id, pa.district_id
                FROM administrative_post pa, pt
                WHERE NOT EXISTS (SELECT 1 FROM neighborhood_match)
                  AND ST_Covers(pa.geometry, pt.geom)
                ORDER BY pa.administrative_post_id
                LIMIT 1
            ),
            district_match AS (
                SELECT d.district_id
                FROM district d, pt
                WHERE ST_Covers(d.geometry, pt.geom)
                ORDER BY d.district_id
                LIMIT 1
            )
            SELECT
                d.province_id,
                d.district_id,
                (SELECT neighborhood_id FROM neighborhood_match) AS neighborhood_id,
                COALESCE(
                    (SELECT administrative_post_id FROM neighborhood_match),
                    (SELECT administrative_post_id FROM post_match)
                ) AS administrative_post_id
            FROM district d
            JOIN province p ON p.province_id = d.province_id
            WHERE d.district_id = COALESCE(
                    (SELECT district_id FROM neighborhood_match),
                    (SELECT district_id FROM post_match),
                    (SELECT district_id FROM district_match)
                )
              AND p.code IN ('10', '11')
            """;

    private final JdbcTemplate jdbcTemplate;
    private final ProvinceRepository provinceRepository;
    private final DistrictRepository districtRepository;
    private final AdministrativePostRepository administrativePostRepository;
    private final NeighborhoodRepository neighborhoodRepository;

    public LocationResolutionService(
            JdbcTemplate jdbcTemplate,
            ProvinceRepository provinceRepository,
            DistrictRepository districtRepository,
            AdministrativePostRepository administrativePostRepository,
            NeighborhoodRepository neighborhoodRepository
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.provinceRepository = provinceRepository;
        this.districtRepository = districtRepository;
        this.administrativePostRepository = administrativePostRepository;
        this.neighborhoodRepository = neighborhoodRepository;
    }

    public ResolvedLocation resolve(double latitude, double longitude) {
        List<LocationIds> matches = jdbcTemplate.query(
                RESOLVE_LOCATION_SQL,
                (rs, rowNum) -> new LocationIds(
                        rs.getInt("province_id"),
                        rs.getLong("district_id"),
                        rs.getObject("neighborhood_id", Long.class),
                        rs.getObject("administrative_post_id", Long.class)
                ),
                longitude,
                latitude
        );

        if (matches.isEmpty()) {
            throw new BadRequestException(
                    "A localização seleccionada está fora do âmbito do projecto (Província de Maputo e Cidade de Maputo)");
        }

        LocationIds ids = matches.get(0);
        Province province = provinceRepository.findById(ids.provinceId())
                .orElseThrow(() -> new IllegalStateException("Província não encontrada: " + ids.provinceId()));
        District district = districtRepository.findById(ids.districtId())
                .orElseThrow(() -> new IllegalStateException("Distrito não encontrado: " + ids.districtId()));
        Neighborhood neighborhood = ids.neighborhoodId() == null ? null :
                neighborhoodRepository.findById(ids.neighborhoodId())
                        .orElseThrow(() -> new IllegalStateException("Bairro não encontrado: " + ids.neighborhoodId()));
        AdministrativePost administrativePost = ids.administrativePostId() == null ? null :
                administrativePostRepository.findById(ids.administrativePostId())
                        .orElseThrow(() -> new IllegalStateException(
                                "Posto administrativo não encontrado: " + ids.administrativePostId()));

        return new ResolvedLocation(province, district, neighborhood, administrativePost);
    }

    private record LocationIds(
            int provinceId,
            long districtId,
            Long neighborhoodId,
            Long administrativePostId
    ) {
    }

    public record ResolvedLocation(
            Province province,
            District district,
            Neighborhood neighborhood,
            AdministrativePost administrativePost
    ) {
    }
}
