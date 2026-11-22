package com.bingomalus.network;

import com.bingomalus.config.BingoConfigManager;
import com.bingomalus.game.BingoGameManager;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.PacketBuffer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Util;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.function.Supplier;

public class AdminActionPacket {
    public enum Action {
        SPIN_WHEEL,
        SKIP_ROUND,
        STOP_GAME,
        TOGGLE_CHALLENGE,
        DELETE_CHALLENGE,
        TOGGLE_MALUS,
        DELETE_MALUS,
        TOGGLE_SURVIVAL_POOL,
        TOGGLE_UNLIMITED_TIME
    }

    public final Action action;
    public final String targetId;

    public AdminActionPacket(Action action, String targetId) {
        this.action = action;
        this.targetId = targetId == null ? "" : targetId;
    }

    public static void encode(AdminActionPacket msg, PacketBuffer buf) {
        buf.writeEnum(msg.action);
        buf.writeUtf(msg.targetId, 64);
    }

    public static AdminActionPacket decode(PacketBuffer buf) {
        return new AdminActionPacket(buf.readEnum(Action.class), buf.readUtf(64));
    }

    public static void handle(AdminActionPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayerEntity sender = ctx.getSender();
            if (sender == null || !sender.hasPermissions(2)) {
                return;
            }
            MinecraftServer server = sender.getServer();
            if (server == null) {
                return;
            }
            BingoGameManager manager = BingoGameManager.get();
            BingoConfigManager cfg = BingoConfigManager.get();

            switch (msg.action) {
                case SPIN_WHEEL:
                    manager.startOrSpinNextRound(server, sender.getScoreboardName());
                    break;
                case SKIP_ROUND:
                    manager.skipRound(server);
                    break;
                case STOP_GAME:
                    manager.stopGame(server);
                    break;
                case TOGGLE_CHALLENGE:
                    cfg.toggleChallenge(msg.targetId);
                    manager.syncAllPlayers(server);
                    break;
                case DELETE_CHALLENGE:
                    cfg.removeChallenge(msg.targetId);
                    manager.syncAllPlayers(server);
                    break;
                case TOGGLE_MALUS:
                    cfg.toggleMalus(msg.targetId);
                    manager.syncAllPlayers(server);
                    break;
                case DELETE_MALUS:
                    cfg.removeMalus(msg.targetId);
                    manager.syncAllPlayers(server);
                    break;
                case TOGGLE_SURVIVAL_POOL:
                    cfg.getDefisFile().includeSurvivalRandomPool = !cfg.getDefisFile().includeSurvivalRandomPool;
                    cfg.saveDefis();
                    sender.sendMessage(new StringTextComponent(
                            TextFormatting.GOLD + "[BingoMalus] " + TextFormatting.WHITE
                                    + "Pool survie aléatoire : "
                                    + (cfg.getDefisFile().includeSurvivalRandomPool ? TextFormatting.GREEN + "ON" : TextFormatting.RED + "OFF")
                    ), Util.NIL_UUID);
                    manager.syncAllPlayers(server);
                    break;
                case TOGGLE_UNLIMITED_TIME:
                    manager.toggleUnlimitedTime(server);
                    break;
            }
        });
        ctx.setPacketHandled(true);
    }
}
