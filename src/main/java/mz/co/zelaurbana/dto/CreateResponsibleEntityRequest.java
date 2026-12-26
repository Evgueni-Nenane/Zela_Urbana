package mz.co.zelaurbana.dto;

import java.util.List;

public record CreateResponsibleEntityRequest(
        String name,
        String contact,
        String email,
        List<Long> categoryIds,
        Long headUserId) {
}
