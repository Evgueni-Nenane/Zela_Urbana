package mz.co.zelaurbana.dto;

import mz.co.zelaurbana.entity.AdministrativePost;

public record AdministrativePostResponse(
        Long id,
        String name,
        String code,
        Long districtId) {

    public static AdministrativePostResponse from(AdministrativePost post) {
        return new AdministrativePostResponse(
                post.getAdministrativePostId(),
                post.getName(),
                post.getCode(),
                post.getDistrict() == null ? null : post.getDistrict().getDistrictId());
    }
}
