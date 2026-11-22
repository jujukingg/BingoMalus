package com.bingomalus.network;

import com.bingomalus.client.ClientPacketHandlers;
import com.bingomalus.model.ChallengeDefinition;
import com.bingomalus.model.GamePhase;
import com.bingomalus.model.MalusDefinition;
import com.bingomalus.model.PlayerStatusSnapshot;
import com.bingomalus.model.RoundHistoryEntry;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class SyncGameStatePacket {
    public final GamePhase phase;
    public final int roundNumber;
    public final int remainingTicks;
    public final int totalRoundTicks;
    public final int targetScore;
    public final boolean includeSurvivalPool;
    public final boolean receiverIsOp;
    public final ChallengeDefinition currentChallenge;
    public final MalusDefinition currentMalus;
    public final List<PlayerStatusSnapshot> players;
    public final List<RoundHistoryEntry> history;
    public final List<ChallengeDefinition> challengePool;
    public final List<MalusDefinition> malusPool;

    public SyncGameStatePacket(GamePhase phase, int roundNumber, int remainingTicks, int totalRoundTicks,
                               int targetScore, boolean includeSurvivalPool, boolean receiverIsOp,
                               ChallengeDefinition currentChallenge, MalusDefinition currentMalus,
                               List<PlayerStatusSnapshot> players, List<RoundHistoryEntry> history,
                               List<ChallengeDefinition> challengePool, List<MalusDefinition> malusPool) {
        this.phase = phase;
        this.roundNumber = roundNumber;
        this.remainingTicks = Math.max(0, remainingTicks);
        this.totalRoundTicks = Math.max(0, totalRoundTicks);
        this.targetScore = Math.max(1, targetScore);
        this.includeSurvivalPool = includeSurvivalPool;
        this.receiverIsOp = receiverIsOp;
        this.currentChallenge = currentChallenge;
        this.currentMalus = currentMalus;
        this.players = players;
        this.history = history;
        this.challengePool = challengePool;
        this.malusPool = malusPool;
    }

    public static void encode(SyncGameStatePacket msg, PacketBuffer buf) {
        buf.writeEnum(msg.phase);
        buf.writeVarInt(msg.roundNumber);
        buf.writeVarInt(msg.remainingTicks);
        buf.writeVarInt(msg.totalRoundTicks);
        buf.writeVarInt(msg.targetScore);
        buf.writeBoolean(msg.includeSurvivalPool);
        buf.writeBoolean(msg.receiverIsOp);

        buf.writeBoolean(msg.currentChallenge != null);
        if (msg.currentChallenge != null) {
            msg.currentChallenge.encode(buf);
        }

        buf.writeBoolean(msg.currentMalus != null);
        if (msg.currentMalus != null) {
            msg.currentMalus.encode(buf);
        }

        buf.writeVarInt(msg.players.size());
        for (PlayerStatusSnapshot p : msg.players) {
            p.encode(buf);
        }

        buf.writeVarInt(msg.history.size());
        for (RoundHistoryEntry h : msg.history) {
            h.encode(buf);
        }

        buf.writeVarInt(msg.challengePool.size());
        for (ChallengeDefinition c : msg.challengePool) {
            c.encode(buf);
        }

        buf.writeVarInt(msg.malusPool.size());
        for (MalusDefinition m : msg.malusPool) {
            m.encode(buf);
        }
    }

    public static SyncGameStatePacket decode(PacketBuffer buf) {
        GamePhase phase = buf.readEnum(GamePhase.class);
        int roundNumber = buf.readVarInt();
        int remainingTicks = buf.readVarInt();
        int totalRoundTicks = buf.readVarInt();
        int targetScore = buf.readVarInt();
        boolean includeSurvivalPool = buf.readBoolean();
        boolean receiverIsOp = buf.readBoolean();

        ChallengeDefinition currentChallenge = buf.readBoolean() ? ChallengeDefinition.decode(buf) : null;
        MalusDefinition currentMalus = buf.readBoolean() ? MalusDefinition.decode(buf) : null;

        int pCount = buf.readVarInt();
        List<PlayerStatusSnapshot> players = new ArrayList<PlayerStatusSnapshot>(pCount);
        for (int i = 0; i < pCount; i++) {
            players.add(PlayerStatusSnapshot.decode(buf));
        }

        int hCount = buf.readVarInt();
        List<RoundHistoryEntry> history = new ArrayList<RoundHistoryEntry>(hCount);
        for (int i = 0; i < hCount; i++) {
            history.add(RoundHistoryEntry.decode(buf));
        }

        int cCount = buf.readVarInt();
        List<ChallengeDefinition> challengePool = new ArrayList<ChallengeDefinition>(cCount);
        for (int i = 0; i < cCount; i++) {
            challengePool.add(ChallengeDefinition.decode(buf));
        }

        int mCount = buf.readVarInt();
        List<MalusDefinition> malusPool = new ArrayList<MalusDefinition>(mCount);
        for (int i = 0; i < mCount; i++) {
            malusPool.add(MalusDefinition.decode(buf));
        }

        return new SyncGameStatePacket(phase, roundNumber, remainingTicks, totalRoundTicks,
                targetScore, includeSurvivalPool, receiverIsOp, currentChallenge, currentMalus,
                players, history, challengePool, malusPool);
    }

    public static void handle(SyncGameStatePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleSyncState(msg))
        );
        ctx.setPacketHandled(true);
    }
}
