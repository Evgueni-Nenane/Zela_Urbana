package mz.co.zelaurbana.dto;

import mz.co.zelaurbana.entity.Neighborhood;

public record NeighborhoodResponse(
        Long id,
        String name,
        Long districtId,
        Long administrativePostId) {

    public static NeighborhoodResponse from(Neighborhood neighborhood) {
        return new NeighborhoodResponse(
                neighborhood.getNeighborhoodId(),
                neighborhood.getName(),
                neighborhood.getDistrict() == null ? null : neighborhood.getDistrict().getDistrictId(),
                neighborhood.getAdministrativePost() == null ? null
                        : neighborhood.getAdministrativePost().getAdministrativePostId());
    }
}
