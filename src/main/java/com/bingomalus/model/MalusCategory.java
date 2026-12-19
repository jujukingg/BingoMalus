package com.bingomalus.model;

public enum MalusCategory {
    RULE("RULE", "Contrainte manche", "minecraft:iron_pickaxe"),
    POTION("POTION", "Potions manche", "minecraft:splash_potion"),
    SABOTAGE("SABOTAGE", "Sabotage Client", "minecraft:ender_eye"),
    INVENTORY_LOSS("DROP", "Perte d'inventaire", "minecraft:chest"),
    AMBUSH("AMBUSH", "Embuscade", "minecraft:creeper_head"),
    TRAP("TRAP", "Piège env.", "minecraft:anvil"),
    COMMAND("COMMAND", "Commande custom", "minecraft:command_block");

    private final String shortLabel;
    private final String displayName;
    private final String defaultIcon;

    MalusCategory(String shortLabel, String displayName, String defaultIcon) {
        this.shortLabel = shortLabel;
        this.displayName = displayName;
        this.defaultIcon = defaultIcon;
    }

    public String getShortLabel() {
        return shortLabel;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDefaultIcon() {
        return defaultIcon;
    }

    /**
     * Retourne true pour les catégories continues qui durent toute la manche quand durationSeconds == 0.
     */
    public boolean isContinuous() {
        return this == RULE || this == POTION || this == SABOTAGE;
    }

    public static MalusCategory fromString(String raw) {
        if (raw == null) {
            return RULE;
        }
        String u = raw.trim().toUpperCase();
        if ("DROP".equals(u) || "INVENTORY".equals(u)) {
            return INVENTORY_LOSS;
        }
        if ("RESTRICTION".equals(u) || "CONTRAINTE".equals(u) || "REGLE".equals(u)) {
            return RULE;
        }
        for (MalusCategory c : values()) {
            if (c.name().equals(u) || c.shortLabel.equals(u)) {
                return c;
            }
        }
        return COMMAND;
    }
}
