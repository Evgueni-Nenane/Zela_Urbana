package mz.co.zelaurbana.dto;

public record ScopeResponse(
        Long id,
        String level,
        Integer provinceId,
        String provinceName,
        Long districtId,
        String districtName,
        Long administrativePostId,
        String administrativePostName,
        Long neighborhoodId,
        String neighborhoodName) {
}
