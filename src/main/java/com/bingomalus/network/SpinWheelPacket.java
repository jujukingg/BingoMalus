package com.bingomalus.network;

import com.bingomalus.client.ClientPacketHandlers;
import com.bingomalus.model.ChallengeDefinition;
import com.bingomalus.model.MalusDefinition;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Diffusé par le serveur à TOUS les joueurs au moment où l'admin lance la roue.
 * Chaque client reçoit exactement les mêmes bandes et le même vainqueur (index 28).
 */
public class SpinWheelPacket {
    public final int roundNumber;
    public final int totalSpinTicks;
    public final int winnerIndex;
    public final int playerCount;
    public final List<ChallengeDefinition> challengeReel;
    public final List<MalusDefinition> malusReel;

    public SpinWheelPacket(int roundNumber, int totalSpinTicks, int winnerIndex, int playerCount,
                           List<ChallengeDefinition> challengeReel, List<MalusDefinition> malusReel) {
        this.roundNumber = roundNumber;
        this.totalSpinTicks = totalSpinTicks;
        this.winnerIndex = winnerIndex;
        this.playerCount = playerCount;
        this.challengeReel = challengeReel;
        this.malusReel = malusReel;
    }

    public static void encode(SpinWheelPacket msg, PacketBuffer buf) {
        buf.writeVarInt(msg.roundNumber);
        buf.writeVarInt(msg.totalSpinTicks);
        buf.writeVarInt(msg.winnerIndex);
        buf.writeVarInt(msg.playerCount);

        buf.writeVarInt(msg.challengeReel.size());
        for (ChallengeDefinition c : msg.challengeReel) {
            c.encode(buf);
        }

        buf.writeVarInt(msg.malusReel.size());
        for (MalusDefinition m : msg.malusReel) {
            m.encode(buf);
        }
    }

    public static SpinWheelPacket decode(PacketBuffer buf) {
        int roundNumber = buf.readVarInt();
        int totalSpinTicks = buf.readVarInt();
        int winnerIndex = buf.readVarInt();
        int playerCount = buf.readVarInt();

        int cSize = buf.readVarInt();
        List<ChallengeDefinition> challengeReel = new ArrayList<ChallengeDefinition>(cSize);
        for (int i = 0; i < cSize; i++) {
            challengeReel.add(ChallengeDefinition.decode(buf));
        }

        int mSize = buf.readVarInt();
        List<MalusDefinition> malusReel = new ArrayList<MalusDefinition>(mSize);
        for (int i = 0; i < mSize; i++) {
            malusReel.add(MalusDefinition.decode(buf));
        }

        return new SpinWheelPacket(roundNumber, totalSpinTicks, winnerIndex, playerCount, challengeReel, malusReel);
    }

    public static void handle(SpinWheelPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleSpinWheel(msg))
        );
        ctx.setPacketHandled(true);
    }
}
