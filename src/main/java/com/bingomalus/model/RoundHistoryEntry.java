package com.bingomalus.model;

import net.minecraft.network.PacketBuffer;

public class RoundHistoryEntry {
    public static final int STATUS_ACTIVE = 0;
    public static final int STATUS_FOUND = 1;
    public static final int STATUS_FAILED = 2;

    public int roundNumber;
    public String challengeTitle;
    public String challengeIconId;
    public String malusName;
    public int status;
    public String winnerName;
    public int elapsedSeconds;

    public RoundHistoryEntry(int roundNumber, String challengeTitle, String challengeIconId,
                             String malusName, int status, String winnerName, int elapsedSeconds) {
        this.roundNumber = roundNumber;
        this.challengeTitle = challengeTitle == null ? "" : challengeTitle;
        this.challengeIconId = challengeIconId == null ? "minecraft:diamond" : challengeIconId;
        this.malusName = malusName == null ? "" : malusName;
        this.status = status;
        this.winnerName = winnerName == null ? "" : winnerName;
        this.elapsedSeconds = Math.max(0, elapsedSeconds);
    }

    public void encode(PacketBuffer buf) {
        buf.writeVarInt(roundNumber);
        buf.writeUtf(challengeTitle, 96);
        buf.writeUtf(challengeIconId, 128);
        buf.writeUtf(malusName, 96);
        buf.writeByte(status);
        buf.writeUtf(winnerName, 64);
        buf.writeVarInt(elapsedSeconds);
    }

    public static RoundHistoryEntry decode(PacketBuffer buf) {
        int round = buf.readVarInt();
        String title = buf.readUtf(96);
        String icon = buf.readUtf(128);
        String malus = buf.readUtf(96);
        int status = buf.readByte();
        String winner = buf.readUtf(64);
        int elapsed = buf.readVarInt();
        return new RoundHistoryEntry(round, title, icon, malus, status, winner, elapsed);
    }
}
