package mz.co.zelaurbana.dto;

import mz.co.zelaurbana.entity.ResponsibleEntity;

public record ResponsibleEntityResponse(
        Long id,
        String name,
        String contact,
        String email) {

    public static ResponsibleEntityResponse from(ResponsibleEntity entity) {
        return new ResponsibleEntityResponse(
                entity.getResponsibleId(),
                entity.getName(),
                entity.getContact(),
                entity.getEmail());
    }
}
