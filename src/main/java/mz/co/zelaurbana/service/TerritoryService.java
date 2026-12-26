package mz.co.zelaurbana.service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.dto.ScopeRequest;
import mz.co.zelaurbana.dto.ScopeResponse;
import mz.co.zelaurbana.entity.AdministrativePost;
import mz.co.zelaurbana.entity.DerivationScope;
import mz.co.zelaurbana.entity.District;
import mz.co.zelaurbana.entity.EntityScope;
import mz.co.zelaurbana.entity.Neighborhood;
import mz.co.zelaurbana.entity.Occurrence;
import mz.co.zelaurbana.entity.Province;
import mz.co.zelaurbana.entity.TerritoryLevel;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.repository.AdministrativePostRepository;
import mz.co.zelaurbana.repository.DistrictRepository;
import mz.co.zelaurbana.repository.NeighborhoodRepository;
import mz.co.zelaurbana.repository.ProvinceRepository;

@Service
public class TerritoryService {

    private final ProvinceRepository provinceRepository;
    private final DistrictRepository districtRepository;
    private final AdministrativePostRepository administrativePostRepository;
    private final NeighborhoodRepository neighborhoodRepository;

    public TerritoryService(ProvinceRepository provinceRepository,
            DistrictRepository districtRepository,
            AdministrativePostRepository administrativePostRepository,
            NeighborhoodRepository neighborhoodRepository) {
        this.provinceRepository = provinceRepository;
        this.districtRepository = districtRepository;
        this.administrativePostRepository = administrativePostRepository;
        this.neighborhoodRepository = neighborhoodRepository;
    }

    @Transactional(readOnly = true)
    public List<Province> listProvinces() {
        return provinceRepository.findAllByOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public List<District> listDistricts(Integer provinceId) {
        if (provinceId == null) {
            return districtRepository.findAllByOrderByNameAsc();
        }
        return districtRepository.findByProvince_ProvinceIdOrderByNameAsc(provinceId);
    }

    @Transactional(readOnly = true)
    public List<AdministrativePost> listAdministrativePosts(Long districtId) {
        if (districtId == null) {
            return administrativePostRepository.findAllByOrderByNameAsc();
        }
        return administrativePostRepository.findByDistrict_DistrictIdOrderByNameAsc(districtId);
    }

    @Transactional(readOnly = true)
    public List<Neighborhood> listNeighborhoods(Long districtId, Long administrativePostId) {
        if (administrativePostId != null) {
            return neighborhoodRepository
                    .findByAdministrativePost_AdministrativePostIdOrderByNameAsc(administrativePostId);
        }
        if (districtId != null) {
            return neighborhoodRepository.findByDistrict_DistrictIdOrderByNameAsc(districtId);
        }
        return neighborhoodRepository.findAllByOrderByNameAsc();
    }

    public ResolvedTerritory resolve(ScopeRequest request) {
        if (request == null) {
            throw new BadRequestException("Âmbito territorial obrigatório");
        }
        List<TerritoryLevel> levels = selectedLevels(request);
        if (levels.size() != 1) {
            throw new BadRequestException("Indique exactamente um nível territorial");
        }

        TerritoryLevel level = levels.get(0);
        if (level == TerritoryLevel.PROVINCE) {
            Province province = provinceRepository.findById(request.provinceId())
                    .orElseThrow(() -> new BadRequestException("Província não encontrada: " + request.provinceId()));
            return new ResolvedTerritory(TerritoryLevel.PROVINCE, province, null, null, null);
        }
        if (level == TerritoryLevel.DISTRICT) {
            District district = districtRepository.findById(request.districtId())
                    .orElseThrow(() -> new BadRequestException("Distrito não encontrado: " + request.districtId()));
            return new ResolvedTerritory(TerritoryLevel.DISTRICT, null, district, null, null);
        }
        if (level == TerritoryLevel.ADMINISTRATIVE_POST) {
            AdministrativePost post = administrativePostRepository.findById(request.administrativePostId())
                    .orElseThrow(() -> new BadRequestException(
                            "Posto administrativo não encontrado: " + request.administrativePostId()));
            return new ResolvedTerritory(TerritoryLevel.ADMINISTRATIVE_POST, null, null, post, null);
        }

        Neighborhood neighborhood = neighborhoodRepository.findById(request.neighborhoodId())
                .orElseThrow(() -> new BadRequestException(
                        "Bairro não encontrado: " + request.neighborhoodId()));
        return new ResolvedTerritory(TerritoryLevel.NEIGHBORHOOD, null, null, null, neighborhood);
    }

    public ResolvedTerritory resolve(EntityScope scope) {
        if (scope.getProvince() != null) {
            return new ResolvedTerritory(TerritoryLevel.PROVINCE, scope.getProvince(), null, null, null);
        }
        if (scope.getDistrict() != null) {
            return new ResolvedTerritory(TerritoryLevel.DISTRICT, null, scope.getDistrict(), null, null);
        }
        if (scope.getAdministrativePost() != null) {
            return new ResolvedTerritory(TerritoryLevel.ADMINISTRATIVE_POST, null, null,
                    scope.getAdministrativePost(), null);
        }
        return new ResolvedTerritory(TerritoryLevel.NEIGHBORHOOD, null, null, null, scope.getNeighborhood());
    }

    public ResolvedTerritory resolve(DerivationScope scope) {
        if (scope.getProvince() != null) {
            return new ResolvedTerritory(TerritoryLevel.PROVINCE, scope.getProvince(), null, null, null);
        }
        if (scope.getDistrict() != null) {
            return new ResolvedTerritory(TerritoryLevel.DISTRICT, null, scope.getDistrict(), null, null);
        }
        if (scope.getAdministrativePost() != null) {
            return new ResolvedTerritory(TerritoryLevel.ADMINISTRATIVE_POST, null, null,
                    scope.getAdministrativePost(), null);
        }
        return new ResolvedTerritory(TerritoryLevel.NEIGHBORHOOD, null, null, null, scope.getNeighborhood());
    }

    public EntityScope entityScope(ScopeRequest request) {
        ResolvedTerritory territory = resolve(request);
        EntityScope scope = new EntityScope();
        apply(scope, territory);
        return scope;
    }

    public DerivationScope derivationScope(ScopeRequest request) {
        ResolvedTerritory territory = resolve(request);
        DerivationScope scope = new DerivationScope();
        apply(scope, territory);
        return scope;
    }

    public void apply(EntityScope scope, ResolvedTerritory territory) {
        scope.setProvince(territory.province());
        scope.setDistrict(territory.district());
        scope.setAdministrativePost(territory.administrativePost());
        scope.setNeighborhood(territory.neighborhood());
    }

    public void apply(DerivationScope scope, ResolvedTerritory territory) {
        scope.setProvince(territory.province());
        scope.setDistrict(territory.district());
        scope.setAdministrativePost(territory.administrativePost());
        scope.setNeighborhood(territory.neighborhood());
    }

    public ScopeResponse toResponse(EntityScope scope) {
        ResolvedTerritory territory = resolve(scope);
        return toResponse(scope.getEntityScopeId(), territory);
    }

    public ScopeResponse toResponse(DerivationScope scope) {
        ResolvedTerritory territory = resolve(scope);
        return toResponse(scope.getDerivationScopeId(), territory);
    }

    private ScopeResponse toResponse(Long id, ResolvedTerritory territory) {
        Province province = territory.province();
        District district = territory.district();
        AdministrativePost post = territory.administrativePost();
        Neighborhood neighborhood = territory.neighborhood();

        if (province == null && district != null) {
            province = district.getProvince();
        } else if (province == null && post != null) {
            district = post.getDistrict();
            province = district == null ? null : district.getProvince();
        } else if (province == null && neighborhood != null) {
            district = neighborhood.getDistrict();
            province = district == null ? null : district.getProvince();
        }

        return new ScopeResponse(
                id,
                territory.level().name(),
                province == null ? null : province.getProvinceId(),
                province == null ? null : province.getName(),
                district == null ? null : district.getDistrictId(),
                district == null ? null : district.getName(),
                post == null ? null : post.getAdministrativePostId(),
                post == null ? null : post.getName(),
                neighborhood == null ? null : neighborhood.getNeighborhoodId(),
                neighborhood == null ? null : neighborhood.getName());
    }

    public boolean sameTerritory(ResolvedTerritory left, ResolvedTerritory right) {
        return key(left).equals(key(right));
    }

    public boolean isWithin(ResolvedTerritory child, ResolvedTerritory parent) {
        return ancestorKeys(child).contains(key(parent));
    }

    public boolean covers(ResolvedTerritory scope, Occurrence occurrence) {
        if (scope.province() != null) {
            return occurrence.getProvince() != null
                    && occurrence.getProvince().getProvinceId().equals(scope.province().getProvinceId());
        }
        if (scope.district() != null) {
            return occurrence.getDistrict() != null
                    && occurrence.getDistrict().getDistrictId().equals(scope.district().getDistrictId());
        }
        if (scope.administrativePost() != null) {
            return occurrence.getAdministrativePost() != null
                    && occurrence.getAdministrativePost().getAdministrativePostId()
                    .equals(scope.administrativePost().getAdministrativePostId());
        }
        return occurrence.getNeighborhood() != null
                && occurrence.getNeighborhood().getNeighborhoodId()
                .equals(scope.neighborhood().getNeighborhoodId());
    }

    private static List<TerritoryLevel> selectedLevels(ScopeRequest request) {
        java.util.ArrayList<TerritoryLevel> levels = new java.util.ArrayList<>();
        if (request.provinceId() != null) {
            levels.add(TerritoryLevel.PROVINCE);
        }
        if (request.districtId() != null) {
            levels.add(TerritoryLevel.DISTRICT);
        }
        if (request.administrativePostId() != null) {
            levels.add(TerritoryLevel.ADMINISTRATIVE_POST);
        }
        if (request.neighborhoodId() != null) {
            levels.add(TerritoryLevel.NEIGHBORHOOD);
        }
        return levels;
    }

    private static TerritoryKey key(ResolvedTerritory territory) {
        Long id = switch (territory.level()) {
            case PROVINCE -> territory.province().getProvinceId().longValue();
            case DISTRICT -> territory.district().getDistrictId();
            case ADMINISTRATIVE_POST -> territory.administrativePost().getAdministrativePostId();
            case NEIGHBORHOOD -> territory.neighborhood().getNeighborhoodId();
        };
        return new TerritoryKey(territory.level(), id);
    }

    private Set<TerritoryKey> ancestorKeys(ResolvedTerritory territory) {
        Set<TerritoryKey> keys = new LinkedHashSet<>();
        keys.add(key(territory));

        District district = territory.district();
        Province province = territory.province();
        AdministrativePost post = territory.administrativePost();
        Neighborhood neighborhood = territory.neighborhood();

        if (territory.level() == TerritoryLevel.NEIGHBORHOOD) {
            if (neighborhood.getAdministrativePost() != null) {
                post = neighborhood.getAdministrativePost();
                keys.add(new TerritoryKey(TerritoryLevel.ADMINISTRATIVE_POST,
                        post.getAdministrativePostId()));
            }
            district = neighborhood.getDistrict();
        } else if (territory.level() == TerritoryLevel.ADMINISTRATIVE_POST) {
            district = post.getDistrict();
        }

        if (district != null) {
            keys.add(new TerritoryKey(TerritoryLevel.DISTRICT, district.getDistrictId()));
            province = district.getProvince();
        }
        if (province != null) {
            keys.add(new TerritoryKey(TerritoryLevel.PROVINCE, province.getProvinceId().longValue()));
        }
        return keys;
    }

    public record ResolvedTerritory(
            TerritoryLevel level,
            Province province,
            District district,
            AdministrativePost administrativePost,
            Neighborhood neighborhood) {
    }

    private record TerritoryKey(TerritoryLevel level, Long id) {
    }
}
