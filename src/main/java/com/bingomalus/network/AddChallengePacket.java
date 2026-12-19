package com.bingomalus.network;

import com.bingomalus.config.BingoConfigManager;
import com.bingomalus.game.BingoGameManager;
import com.bingomalus.model.ChallengeDefinition;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.PacketBuffer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Util;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.function.Supplier;

public class AddChallengePacket {
    public final ChallengeDefinition challenge;

    public AddChallengePacket(ChallengeDefinition challenge) {
        this.challenge = challenge;
    }

    public static void encode(AddChallengePacket msg, PacketBuffer buf) {
        msg.challenge.encode(buf);
    }

    public static AddChallengePacket decode(PacketBuffer buf) {
        return new AddChallengePacket(ChallengeDefinition.decode(buf));
    }

    public static void handle(AddChallengePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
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
            msg.challenge.custom = true;
            msg.challenge.enabled = true;
            BingoConfigManager.get().addChallenge(msg.challenge);
            sender.sendMessage(new StringTextComponent(
                    TextFormatting.GOLD + "[BingoMalus] " + TextFormatting.GREEN
                            + "Défi ajouté à la roue : " + TextFormatting.WHITE + msg.challenge.title
            ), Util.NIL_UUID);
            BingoGameManager.get().syncAllPlayers(server);
        });
        ctx.setPacketHandled(true);
    }
}
