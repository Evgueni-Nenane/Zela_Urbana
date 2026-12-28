package mz.co.zelaurbana.dto;

import java.time.LocalDateTime;

import mz.co.zelaurbana.entity.OccurrenceReferral;

public record OccurrenceReferralResponse(
        Long id,
        Long fromEntityId,
        String fromEntityName,
        Long fromDerivationId,
        String fromDerivationName,
        Long toEntityId,
        String toEntityName,
        Long toDerivationId,
        String toDerivationName,
        String reason,
        String description,
        Long referredById,
        String referredByName,
        LocalDateTime referredAt) {

    public static OccurrenceReferralResponse from(OccurrenceReferral referral) {
        return new OccurrenceReferralResponse(
                referral.getReferralId(),
                referral.getFromEntity() == null ? null : referral.getFromEntity().getResponsibleId(),
                referral.getFromEntity() == null ? null : referral.getFromEntity().getName(),
                referral.getFromDerivation() == null ? null : referral.getFromDerivation().getDerivationId(),
                referral.getFromDerivation() == null ? null : referral.getFromDerivation().getName(),
                referral.getToEntity().getResponsibleId(),
                referral.getToEntity().getName(),
                referral.getToDerivation() == null ? null : referral.getToDerivation().getDerivationId(),
                referral.getToDerivation() == null ? null : referral.getToDerivation().getName(),
                referral.getReason(),
                referral.getDescription(),
                referral.getReferredBy() == null ? null : referral.getReferredBy().getUserId(),
                referral.getReferredBy() == null ? null : referral.getReferredBy().fullName(),
                referral.getReferredAt());
    }
}
