package mz.co.zelaurbana.dto;

public record ScopeRequest(
        Integer provinceId,
        Long districtId,
        Long administrativePostId,
        Long neighborhoodId) {
}
