package mz.co.zelaurbana.dto;

import java.util.List;

public record UpdateResponsibleEntityRequest(
        String name,
        String contact,
        String email,
        List<Long> categoryIds) {
}
