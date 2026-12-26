package mz.co.zelaurbana.entity;

public enum TerritoryLevel {
    PROVINCE(1),
    DISTRICT(2),
    ADMINISTRATIVE_POST(3),
    NEIGHBORHOOD(4);

    private final int specificity;

    TerritoryLevel(int specificity) {
        this.specificity = specificity;
    }

    public int specificity() {
        return specificity;
    }
}
