package mz.co.zelaurbana.dto;

public record DerivationRequest(
        String name,
        String description,
        Long parentDerivationId,
        String contact,
        Boolean active) {

    public DerivationRequest(String name, String description, Long parentDerivationId) {
        this(name, description, parentDerivationId, null, null);
    }
}
