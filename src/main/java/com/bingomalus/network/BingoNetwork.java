package com.bingomalus.network;

import com.bingomalus.BingoMalusMod;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.simple.SimpleChannel;

import java.util.Optional;

public class BingoNetwork {
    private static final String PROTOCOL_VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(BingoMalusMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int nextId = 0;

    public static void register() {
        // Serveur -> Client
        CHANNEL.registerMessage(nextId++, SyncGameStatePacket.class,
                SyncGameStatePacket::encode, SyncGameStatePacket::decode, SyncGameStatePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        CHANNEL.registerMessage(nextId++, SpinWheelPacket.class,
                SpinWheelPacket::encode, SpinWheelPacket::decode, SpinWheelPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        CHANNEL.registerMessage(nextId++, TriggerMalusPacket.class,
                TriggerMalusPacket::encode, TriggerMalusPacket::decode, TriggerMalusPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        CHANNEL.registerMessage(nextId++, RoundFeedbackPacket.class,
                RoundFeedbackPacket::encode, RoundFeedbackPacket::decode, RoundFeedbackPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        // Client -> Serveur (vérification OP lvl 2 obligatoire côté serveur)
        CHANNEL.registerMessage(nextId++, AdminActionPacket.class,
                AdminActionPacket::encode, AdminActionPacket::decode, AdminActionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        CHANNEL.registerMessage(nextId++, AddChallengePacket.class,
                AddChallengePacket::encode, AddChallengePacket::decode, AddChallengePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        CHANNEL.registerMessage(nextId++, AddMalusPacket.class,
                AddMalusPacket::encode, AddMalusPacket::decode, AddMalusPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
}
