package mz.co.zelaurbana.dto;

public record CreateOccurrenceRequest(
    String title,
    String description,
    String street,
    Long categoryId,
    double latitude,
    double longitude
) {
}
