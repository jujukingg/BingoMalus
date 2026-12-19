package com.bingomalus.model;

import net.minecraft.network.PacketBuffer;

import java.util.UUID;

public class PlayerStatusSnapshot {
    public static final int STATUS_SEARCHING = 0;
    public static final int STATUS_MALUS = 1;
    public static final int STATUS_DEAD = 2;
    public static final int STATUS_WINNER = 3;

    public final UUID uuid;
    public final String name;
    public final int score;
    public final int progress;
    public final int statusCode;
    public final String statusText;

    public PlayerStatusSnapshot(UUID uuid, String name, int score, int progress, int statusCode, String statusText) {
        this.uuid = uuid;
        this.name = name == null ? "Joueur" : name;
        this.score = score;
        this.progress = progress;
        this.statusCode = statusCode;
        this.statusText = statusText == null ? "" : statusText;
    }

    public void encode(PacketBuffer buf) {
        buf.writeUUID(uuid);
        buf.writeUtf(name, 64);
        buf.writeVarInt(score);
        buf.writeVarInt(progress);
        buf.writeByte(statusCode);
        buf.writeUtf(statusText, 64);
    }

    public static PlayerStatusSnapshot decode(PacketBuffer buf) {
        UUID uuid = buf.readUUID();
        String name = buf.readUtf(64);
        int score = buf.readVarInt();
        int progress = buf.readVarInt();
        int statusCode = buf.readByte();
        String statusText = buf.readUtf(64);
        return new PlayerStatusSnapshot(uuid, name, score, progress, statusCode, statusText);
    }
}
