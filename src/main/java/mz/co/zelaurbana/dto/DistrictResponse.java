package mz.co.zelaurbana.dto;

import mz.co.zelaurbana.entity.District;

public record DistrictResponse(
        Long id,
        String name,
        String code,
        String districtType,
        Integer provinceId) {

    public static DistrictResponse from(District district) {
        return new DistrictResponse(
                district.getDistrictId(),
                district.getName(),
                district.getCode(),
                district.getType() == null ? null : district.getType().name(),
                district.getProvince() == null ? null : district.getProvince().getProvinceId());
    }
}
