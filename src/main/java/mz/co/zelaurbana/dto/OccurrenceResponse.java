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
        Integer provinceId,
        String provinceName,
        Long districtId,
        String districtName,
        String districtType,
        Long administrativePostId,
        String administrativePostName,
        Long neighborhoodId,
        String neighborhoodName,
        List<String> urls,
        Long responsibleEntityId,
        String responsibleEntityName,
        Long derivationId,
        String derivationName,
        String derivationContact,
        Boolean derivationActive,
        String routingIssue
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
                occurrence.getProvince() == null ? null : occurrence.getProvince().getProvinceId(),
                occurrence.getProvince() == null ? null : occurrence.getProvince().getName(),
                occurrence.getDistrict() == null ? null : occurrence.getDistrict().getDistrictId(),
                occurrence.getDistrict() == null ? null : occurrence.getDistrict().getName(),
                occurrence.getDistrict() == null || occurrence.getDistrict().getType() == null
                        ? null : occurrence.getDistrict().getType().name(),
                occurrence.getAdministrativePost() == null ? null : occurrence.getAdministrativePost().getAdministrativePostId(),
                occurrence.getAdministrativePost() == null ? null : occurrence.getAdministrativePost().getName(),
                occurrence.getNeighborhood() == null ? null : occurrence.getNeighborhood().getNeighborhoodId(),
                occurrence.getNeighborhood() == null ? null : occurrence.getNeighborhood().getName(),
                occurrence.getEvidences() == null ? List.of()
                        : occurrence.getEvidences().stream()
                        .map(Evidence::getFileUrl).toList(),
                occurrence.getResponsibleEntity() == null ? null : occurrence.getResponsibleEntity().getResponsibleId(),
                occurrence.getResponsibleEntity() == null ? null : occurrence.getResponsibleEntity().getName(),
                occurrence.getDerivation() == null ? null : occurrence.getDerivation().getDerivationId(),
                occurrence.getDerivation() == null ? null : occurrence.getDerivation().getName(),
                occurrence.getDerivation() == null ? null : occurrence.getDerivation().getContact(),
                occurrence.getDerivation() == null ? null : occurrence.getDerivation().isActive(),
                occurrence.getRoutingIssue() == null ? null : occurrence.getRoutingIssue().name()
        );
    }
}
