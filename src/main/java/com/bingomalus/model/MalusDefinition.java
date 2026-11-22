package com.bingomalus.model;

import net.minecraft.network.PacketBuffer;

public class MalusDefinition {
    public String id;
    public String name;
    public String description;
    public MalusCategory category;
    public String param;
    public int durationSeconds;
    public String iconItemId;
    public boolean enabled;
    public boolean custom;
    public int weight;

    public MalusDefinition() {
        this.id = "default_malus";
        this.name = "Potions lourdes";
        this.description = "Lenteur II, Nausée, Cécité ou Fatigue II";
        this.category = MalusCategory.POTION;
        this.param = "RANDOM_HEAVY";
        this.durationSeconds = 45;
        this.iconItemId = "minecraft:splash_potion";
        this.enabled = true;
        this.custom = false;
        this.weight = 10;
    }

    public MalusDefinition(String id, String name, String description, MalusCategory category,
                           String param, int durationSeconds, String iconItemId,
                           boolean enabled, boolean custom, int weight) {
        this.id = id;
        this.name = name;
        this.description = description == null ? "" : description;
        this.category = category == null ? MalusCategory.COMMAND : category;
        this.param = param == null ? "" : param;
        this.durationSeconds = Math.max(0, durationSeconds);
        this.iconItemId = (iconItemId == null || iconItemId.isEmpty()) ? this.category.getDefaultIcon() : iconItemId;
        this.enabled = enabled;
        this.custom = custom;
        this.weight = Math.max(1, weight);
    }

    public String getDurationBadge() {
        if (durationSeconds > 0) {
            return durationSeconds + "s";
        }
        if (category != null && category.isContinuous()) {
            return "Manche";
        }
        switch (category) {
            case AMBUSH:
                return "Mob";
            case TRAP:
                return "Piège";
            default:
                return "Inst.";
        }
    }

    public void normalize() {
        if (id == null || id.trim().isEmpty()) {
            id = "malus_" + Math.abs((name == null ? "m" : name).hashCode());
        }
        if (category == null) {
            category = MalusCategory.COMMAND;
        }
        if (name == null || name.trim().isEmpty()) {
            name = category.getDisplayName();
        }
        if (description == null) {
            description = "";
        }
        if (param == null) {
            param = "";
        }
        if (durationSeconds < 0) {
            durationSeconds = 0;
        }
        if (iconItemId == null || iconItemId.trim().isEmpty()) {
            iconItemId = category.getDefaultIcon();
        }
        if (weight < 1) {
            weight = 10;
        }
    }

    public void encode(PacketBuffer buf) {
        normalize();
        buf.writeUtf(id, 64);
        buf.writeUtf(name, 96);
        buf.writeUtf(description, 160);
        buf.writeEnum(category);
        buf.writeUtf(param, 256);
        buf.writeVarInt(durationSeconds);
        buf.writeUtf(iconItemId, 128);
        buf.writeBoolean(enabled);
        buf.writeBoolean(custom);
        buf.writeVarInt(weight);
    }

    public static MalusDefinition decode(PacketBuffer buf) {
        String id = buf.readUtf(64);
        String name = buf.readUtf(96);
        String description = buf.readUtf(160);
        MalusCategory category = buf.readEnum(MalusCategory.class);
        String param = buf.readUtf(256);
        int durationSeconds = buf.readVarInt();
        String iconItemId = buf.readUtf(128);
        boolean enabled = buf.readBoolean();
        boolean custom = buf.readBoolean();
        int weight = buf.readVarInt();
        return new MalusDefinition(id, name, description, category, param, durationSeconds, iconItemId, enabled, custom, weight);
    }
}
