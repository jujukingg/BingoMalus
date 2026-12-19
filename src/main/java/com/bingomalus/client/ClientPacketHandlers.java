package com.bingomalus.client;

import com.bingomalus.client.gui.BingoMenuScreen;
import com.bingomalus.network.RoundFeedbackPacket;
import com.bingomalus.network.SpinWheelPacket;
import com.bingomalus.network.SyncGameStatePacket;
import com.bingomalus.network.TriggerMalusPacket;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ClientPacketHandlers {

    public static void handleSyncState(SyncGameStatePacket msg) {
        ClientBingoState.get().applySync(msg);
        if (msg.includePools) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen instanceof BingoMenuScreen) {
                ((BingoMenuScreen) mc.screen).onStateUpdated();
            }
        }
    }

    public static void handleSpinWheel(SpinWheelPacket msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof BingoMenuScreen) {
            mc.setScreen(null);
        }
        ClientBingoState.get().startWheel(msg);
    }

    public static void handleTriggerMalus(TriggerMalusPacket msg) {
        ClientBingoState.get().applyMalusPacket(msg);
    }

    public static void handleRoundFeedback(RoundFeedbackPacket msg) {
        ClientBingoState.get().applyFeedbackPacket(msg);
    }
}
