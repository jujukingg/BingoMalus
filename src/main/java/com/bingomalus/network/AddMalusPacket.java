package com.bingomalus.network;

import com.bingomalus.config.BingoConfigManager;
import com.bingomalus.game.BingoGameManager;
import com.bingomalus.model.MalusDefinition;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.PacketBuffer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Util;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.function.Supplier;

public class AddMalusPacket {
    public final MalusDefinition malus;

    public AddMalusPacket(MalusDefinition malus) {
        this.malus = malus;
    }

    public static void encode(AddMalusPacket msg, PacketBuffer buf) {
        msg.malus.encode(buf);
    }

    public static AddMalusPacket decode(PacketBuffer buf) {
        return new AddMalusPacket(MalusDefinition.decode(buf));
    }

    public static void handle(AddMalusPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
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
            msg.malus.custom = true;
            msg.malus.enabled = true;
            BingoConfigManager.get().addMalus(msg.malus);
            sender.sendMessage(new StringTextComponent(
                    TextFormatting.GOLD + "[BingoMalus] " + TextFormatting.RED
                            + "Malus ajouté à la roue : " + TextFormatting.WHITE + msg.malus.name
            ), Util.NIL_UUID);
            BingoGameManager.get().syncAllPlayers(server);
        });
        ctx.setPacketHandled(true);
    }
}
