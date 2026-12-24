package mz.co.zelaurbana.dto;

import mz.co.zelaurbana.entity.Evidence;
import mz.co.zelaurbana.entity.Occurrence;

import java.time.LocalDateTime;
import java.util.List;

public record OccurrenceResponse(
        String occurrenceId,
        String title,
        String description,
        String street,
        String status,
        Long categoryId,
        String categoryName,
        LocalDateTime registrationDate,
        LocalDateTime lastUpdateDate,
        double latitude,
        double longitude,
        List<String> urls
){

    public static OccurrenceResponse from(Occurrence occurrence) {
        return new OccurrenceResponse(
                occurrence.getOccurrenceId(),
                occurrence.getTitle(),
                occurrence.getDescription(),
                occurrence.getStreet(),
                occurrence.getStatus() == null ? null : occurrence.getStatus().toString(),
                occurrence.getCategory() == null ? null : occurrence.getCategory().getCategoryId(),
                occurrence.getCategory() == null ? null : occurrence.getCategory().getName(),
                occurrence.getRegistrationDate(),
                occurrence.getLastUpdateDate(),
                occurrence.getLatitude(),
                occurrence.getLongitude(),
                occurrence.getEvidences() == null ? List.of()
                        : occurrence.getEvidences().stream()
                        .map(Evidence::getFileUrl).toList()
        );
    }
}
