package mz.co.zelaurbana.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import mz.co.zelaurbana.dto.AdministrativePostResponse;
import mz.co.zelaurbana.dto.DistrictResponse;
import mz.co.zelaurbana.dto.NeighborhoodResponse;
import mz.co.zelaurbana.dto.ProvinceResponse;
import mz.co.zelaurbana.service.TerritoryService;

/**
 * Consulta da geografia administrativa para os seletores de âmbito
 * territorial. Apenas leitura; os dados são preservados da base existente.
 */
@RestController
@RequestMapping("/territories")
public class TerritoryController {

    private final TerritoryService territoryService;

    public TerritoryController(TerritoryService territoryService) {
        this.territoryService = territoryService;
    }

    @GetMapping("/provinces")
    public List<ProvinceResponse> provinces() {
        return territoryService.listProvinces().stream()
                .map(ProvinceResponse::from)
                .toList();
    }

    @GetMapping("/districts")
    public List<DistrictResponse> districts(@RequestParam(required = false) Integer provinceId) {
        return territoryService.listDistricts(provinceId).stream()
                .map(DistrictResponse::from)
                .toList();
    }

    @GetMapping("/administrative-posts")
    public List<AdministrativePostResponse> administrativePosts(
            @RequestParam(required = false) Long districtId) {
        return territoryService.listAdministrativePosts(districtId).stream()
                .map(AdministrativePostResponse::from)
                .toList();
    }

    @GetMapping("/neighborhoods")
    public List<NeighborhoodResponse> neighborhoods(
            @RequestParam(required = false) Long districtId,
            @RequestParam(required = false) Long administrativePostId) {
        return territoryService.listNeighborhoods(districtId, administrativePostId).stream()
                .map(NeighborhoodResponse::from)
                .toList();
    }
}
