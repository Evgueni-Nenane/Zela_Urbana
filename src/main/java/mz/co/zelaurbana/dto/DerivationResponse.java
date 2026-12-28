package mz.co.zelaurbana.dto;

import java.util.List;

import mz.co.zelaurbana.entity.Derivation;

public record DerivationResponse(
        Long id,
        Long responsibleEntityId,
        String responsibleEntityName,
        Long parentDerivationId,
        String parentDerivationName,
        String name,
        String description,
        String contact,
        boolean active,
        List<ScopeResponse> scopes) {

    public static DerivationResponse from(Derivation derivation, List<ScopeResponse> scopes) {
        return new DerivationResponse(
                derivation.getDerivationId(),
                derivation.getResponsibleEntity().getResponsibleId(),
                derivation.getResponsibleEntity().getName(),
                derivation.getParentDerivation() == null ? null : derivation.getParentDerivation().getDerivationId(),
                derivation.getParentDerivation() == null ? null : derivation.getParentDerivation().getName(),
                derivation.getName(),
                derivation.getDescription(),
                derivation.getContact(),
                derivation.isActive(),
                scopes);
    }
}
