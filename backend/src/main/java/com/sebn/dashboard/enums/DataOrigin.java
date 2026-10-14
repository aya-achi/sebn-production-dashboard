package com.sebn.dashboard.enums;

public enum DataOrigin {
    REAL("Données réelles de production"),
    SYNTHETIC("Données de démonstration synthétiques"),
    UNKNOWN("Origine inconnue");

    private final String description;

    DataOrigin(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
