package mz.co.zelaurbana.dto;

import java.util.List;

import mz.co.zelaurbana.entity.ResponsibleEntity;

public record ResponsibleEntityResponse(
        Long id,
        String name,
        String contact,
        String email,
        Long headUserId,
        String headUserName,
        List<ShortCategoryResponse> categories,
        List<ScopeResponse> scopes) {

    public static ResponsibleEntityResponse from(ResponsibleEntity entity, List<ScopeResponse> scopes) {
        return new ResponsibleEntityResponse(
                entity.getResponsibleId(),
                entity.getName(),
                entity.getContact(),
                entity.getEmail(),
                entity.getHeadUser() == null ? null : entity.getHeadUser().getUserId(),
                entity.getHeadUser() == null ? null : entity.getHeadUser().fullName(),
                entity.getCategories().stream()
                        .map(ShortCategoryResponse::from)
                        .sorted((a, b) -> a.name().compareTo(b.name()))
                        .toList(),
                scopes);
    }
}
