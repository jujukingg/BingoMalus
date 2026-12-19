package com.bingomalus.model;

import net.minecraft.network.PacketBuffer;

public class ChallengeDefinition {
    public String id;
    public String title;
    public ChallengeType type;
    public String targetId;
    public int count;
    public String iconItemId;
    public boolean enabled;
    public boolean custom;
    public int weight;

    public ChallengeDefinition() {
        this.id = "default";
        this.title = "Diamant";
        this.type = ChallengeType.ITEM;
        this.targetId = "minecraft:diamond";
        this.count = 1;
        this.iconItemId = "minecraft:diamond";
        this.enabled = true;
        this.custom = false;
        this.weight = 10;
    }

    public ChallengeDefinition(String id, String title, ChallengeType type, String targetId,
                               int count, String iconItemId, boolean enabled, boolean custom, int weight) {
        this.id = id;
        this.title = title;
        this.type = type == null ? ChallengeType.ITEM : type;
        this.targetId = targetId == null ? "minecraft:diamond" : targetId;
        this.count = Math.max(1, count);
        this.iconItemId = (iconItemId == null || iconItemId.isEmpty()) ? this.type.getDefaultIcon() : iconItemId;
        this.enabled = enabled;
        this.custom = custom;
        this.weight = Math.max(1, weight);
    }

    public void normalize() {
        if (id == null || id.trim().isEmpty()) {
            id = "defi_" + Math.abs((title == null ? "x" : title).hashCode());
        }
        if (type == null) {
            type = ChallengeType.ITEM;
        }
        if (targetId == null || targetId.trim().isEmpty()) {
            targetId = "minecraft:diamond";
        }
        if (title == null || title.trim().isEmpty()) {
            title = targetId;
        }
        if (count < 1) {
            count = 1;
        }
        if (iconItemId == null || iconItemId.trim().isEmpty()) {
            iconItemId = (type == ChallengeType.ITEM || type == ChallengeType.EAT || type == ChallengeType.MINE)
                    ? targetId : type.getDefaultIcon();
        }
        if (weight < 1) {
            weight = 10;
        }
    }

    public void encode(PacketBuffer buf) {
        normalize();
        buf.writeUtf(id, 64);
        buf.writeUtf(title, 96);
        buf.writeEnum(type);
        buf.writeUtf(targetId, 128);
        buf.writeVarInt(count);
        buf.writeUtf(iconItemId, 128);
        buf.writeBoolean(enabled);
        buf.writeBoolean(custom);
        buf.writeVarInt(weight);
    }

    public static ChallengeDefinition decode(PacketBuffer buf) {
        String id = buf.readUtf(64);
        String title = buf.readUtf(96);
        ChallengeType type = buf.readEnum(ChallengeType.class);
        String targetId = buf.readUtf(128);
        int count = buf.readVarInt();
        String iconItemId = buf.readUtf(128);
        boolean enabled = buf.readBoolean();
        boolean custom = buf.readBoolean();
        int weight = buf.readVarInt();
        return new ChallengeDefinition(id, title, type, targetId, count, iconItemId, enabled, custom, weight);
    }
}
