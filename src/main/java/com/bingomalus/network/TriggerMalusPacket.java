package com.bingomalus.network;

import com.bingomalus.client.ClientPacketHandlers;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.function.Supplier;

public class TriggerMalusPacket {
    public static final int SABOTAGE_NONE = 0;
    public static final int SABOTAGE_INVERT = 1;
    public static final int SABOTAGE_WOBBLE = 2;
    public static final int SABOTAGE_FLIP = 3;
    public static final int SABOTAGE_NO_JUMP = 4;
    public static final int SABOTAGE_NO_SPRINT = 5;
    public static final int SABOTAGE_FORCE_SNEAK = 6;

    public final String title;
    public final String detail;
    public final String iconItemId;
    public final int durationSeconds;
    public final int sabotageCode;
    public final boolean clearSabotageOnly;
    public final boolean fullRound;

    public TriggerMalusPacket(String title, String detail, String iconItemId,
                              int durationSeconds, int sabotageCode, boolean clearSabotageOnly) {
        this(title, detail, iconItemId, durationSeconds, sabotageCode, clearSabotageOnly, false);
    }

    public TriggerMalusPacket(String title, String detail, String iconItemId,
                              int durationSeconds, int sabotageCode, boolean clearSabotageOnly,
                              boolean fullRound) {
        this.title = title == null ? "" : title;
        this.detail = detail == null ? "" : detail;
        this.iconItemId = iconItemId == null ? "minecraft:splash_potion" : iconItemId;
        this.durationSeconds = Math.max(0, durationSeconds);
        this.sabotageCode = sabotageCode;
        this.clearSabotageOnly = clearSabotageOnly;
        this.fullRound = fullRound;
    }

    public static TriggerMalusPacket clearPacket() {
        return new TriggerMalusPacket("", "", "minecraft:barrier", 0, SABOTAGE_NONE, true, false);
    }

    public static void encode(TriggerMalusPacket msg, PacketBuffer buf) {
        buf.writeUtf(msg.title, 96);
        buf.writeUtf(msg.detail, 160);
        buf.writeUtf(msg.iconItemId, 128);
        buf.writeVarInt(msg.durationSeconds);
        buf.writeByte(msg.sabotageCode);
        buf.writeBoolean(msg.clearSabotageOnly);
        buf.writeBoolean(msg.fullRound);
    }

    public static TriggerMalusPacket decode(PacketBuffer buf) {
        String title = buf.readUtf(96);
        String detail = buf.readUtf(160);
        String icon = buf.readUtf(128);
        int dur = buf.readVarInt();
        int sab = buf.readByte();
        boolean clear = buf.readBoolean();
        boolean fullRound = buf.readBoolean();
        return new TriggerMalusPacket(title, detail, icon, dur, sab, clear, fullRound);
    }

    public static void handle(TriggerMalusPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleTriggerMalus(msg))
        );
        ctx.setPacketHandled(true);
    }
}
