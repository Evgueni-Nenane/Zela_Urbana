package mz.co.zelaurbana.dto;

import mz.co.zelaurbana.entity.Province;

public record ProvinceResponse(
        Integer id,
        String name,
        String code) {

    public static ProvinceResponse from(Province province) {
        return new ProvinceResponse(
                province.getProvinceId(),
                province.getName(),
                province.getCode());
    }
}
