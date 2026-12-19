package com.bingomalus.model;

public enum ChallengeType {
    ITEM("ITEM", "Récupérer", "minecraft:diamond"),
    KILL("KILL", "Tuer", "minecraft:iron_sword"),
    MINE("MINE", "Miner", "minecraft:iron_pickaxe"),
    EAT("EAT", "Manger", "minecraft:golden_apple");

    private final String shortLabel;
    private final String frenchVerb;
    private final String defaultIcon;

    ChallengeType(String shortLabel, String frenchVerb, String defaultIcon) {
        this.shortLabel = shortLabel;
        this.frenchVerb = frenchVerb;
        this.defaultIcon = defaultIcon;
    }

    public String getShortLabel() {
        return shortLabel;
    }

    public String getFrenchVerb() {
        return frenchVerb;
    }

    public String getDefaultIcon() {
        return defaultIcon;
    }

    public static ChallengeType fromString(String raw) {
        if (raw == null) {
            return ITEM;
        }
        String upper = raw.trim().toUpperCase();
        for (ChallengeType t : values()) {
            if (t.name().equals(upper)) {
                return t;
            }
        }
        return ITEM;
    }
}
