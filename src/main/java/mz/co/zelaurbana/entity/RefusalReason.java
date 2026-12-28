package mz.co.zelaurbana.entity;

public enum RefusalReason {
    OUTSIDE_COMPETENCE,
    TERRITORIAL_IMPOSSIBILITY,
    DUPLICATE_OCCURRENCE,
    INSUFFICIENT_INFORMATION,
    OTHER,
    /* Valores legados mantidos para leitura de registos existentes. */
    @Deprecated
    INSUFFICIENT_HUMAN_RESOURCES,
    @Deprecated
    LACK_EQUIPMENT,
    @Deprecated
    TECHNICAL_LIMITATION,
    @Deprecated
    INCOMPATIBLE_COMPETENCIES;

    public boolean isLegacy() {
        return this == INSUFFICIENT_HUMAN_RESOURCES
                || this == LACK_EQUIPMENT
                || this == TECHNICAL_LIMITATION
                || this == INCOMPATIBLE_COMPETENCIES;
    }
}
