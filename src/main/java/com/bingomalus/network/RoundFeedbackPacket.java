package com.bingomalus.network;

import com.bingomalus.client.ClientPacketHandlers;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.function.Supplier;

public class RoundFeedbackPacket {
    public final boolean positive;
    public final String kicker;
    public final String title;
    public final String subtitle;
    public final String badge;
    public final String iconItemId;

    public RoundFeedbackPacket(boolean positive, String kicker, String title, String subtitle, String badge, String iconItemId) {
        this.positive = positive;
        this.kicker = kicker == null ? "" : kicker;
        this.title = title == null ? "" : title;
        this.subtitle = subtitle == null ? "" : subtitle;
        this.badge = badge == null ? "" : badge;
        this.iconItemId = iconItemId == null ? "minecraft:diamond" : iconItemId;
    }

    public static void encode(RoundFeedbackPacket msg, PacketBuffer buf) {
        buf.writeBoolean(msg.positive);
        buf.writeUtf(msg.kicker, 80);
        buf.writeUtf(msg.title, 110);
        buf.writeUtf(msg.subtitle, 140);
        buf.writeUtf(msg.badge, 24);
        buf.writeUtf(msg.iconItemId, 128);
    }

    public static RoundFeedbackPacket decode(PacketBuffer buf) {
        return new RoundFeedbackPacket(
                buf.readBoolean(),
                buf.readUtf(80),
                buf.readUtf(110),
                buf.readUtf(140),
                buf.readUtf(24),
                buf.readUtf(128)
        );
    }

    public static void handle(RoundFeedbackPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleRoundFeedback(msg))
        );
        ctx.setPacketHandled(true);
    }
}
