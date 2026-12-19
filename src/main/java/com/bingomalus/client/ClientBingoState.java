package com.bingomalus.client;

import com.bingomalus.model.ChallengeDefinition;
import com.bingomalus.model.GamePhase;
import com.bingomalus.model.MalusDefinition;
import com.bingomalus.model.PlayerStatusSnapshot;
import com.bingomalus.model.RoundHistoryEntry;
import com.bingomalus.network.RoundFeedbackPacket;
import com.bingomalus.network.SpinWheelPacket;
import com.bingomalus.network.SyncGameStatePacket;
import com.bingomalus.network.TriggerMalusPacket;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/**
 * Cache d'état côté client, alimenté uniquement par les paquets serveur SimpleChannel.
 */
@OnlyIn(Dist.CLIENT)
public class ClientBingoState {
    private static final ClientBingoState INSTANCE = new ClientBingoState();

    // État synchronisé de la partie
    public GamePhase phase = GamePhase.IDLE;
    public int roundNumber = 0;
    public int remainingTicks = 0;
    public int totalRoundTicks = 180 * 20;
    public int targetScore = 5;
    public boolean includeSurvivalPool = true;
    public boolean localPlayerIsOp = false;

    public ChallengeDefinition currentChallenge = null;
    public MalusDefinition currentMalus = null;

    public List<PlayerStatusSnapshot> players = new ArrayList<PlayerStatusSnapshot>();
    public List<RoundHistoryEntry> history = new ArrayList<RoundHistoryEntry>();
    public List<ChallengeDefinition> challengePool = new ArrayList<ChallengeDefinition>();
    public List<MalusDefinition> malusPool = new ArrayList<MalusDefinition>();

    // État de l'animation de roue synchronisée
    public boolean wheelActive = false;
    public int wheelRoundNumber = 0;
    public int wheelPlayerCount = 1;
    public int wheelElapsedTicks = 0;
    public int wheelTotalTicks = 100;
    public int wheelWinnerIndex = 28;
    public int wheelLastDefiCardIdx = -1;
    public int wheelLastMalusCardIdx = -1;
    public boolean wheelDefiLockedSoundPlayed = false;
    public boolean wheelMalusLockedSoundPlayed = false;
    public List<ChallengeDefinition> wheelChallengeReel = new ArrayList<ChallengeDefinition>();
    public List<MalusDefinition> wheelMalusReel = new ArrayList<MalusDefinition>();

    // Sabotage / contrainte client active (Inversion G/D, Shader, No Jump, No Sprint, Force Sneak)
    public int activeSabotageCode = TriggerMalusPacket.SABOTAGE_NONE;
    public int sabotageTicksRemaining = 0;
    public int sabotageTotalTicks = 0;
    public boolean sabotageFullRound = false;

    // Puce compacte "Malus actif" sous le HUD
    public String activeChipName = "";
    public int activeChipTicksRemaining = 0;
    public int activeChipTotalTicks = 0;
    public boolean activeChipFullRound = false;

    // Bannière d'alerte Top-Center (Malus rouge ou Succès vert)
    public boolean bannerVisible = false;
    public boolean bannerPositive = false;
    public String bannerKicker = "";
    public String bannerTitle = "";
    public String bannerDesc = "";
    public String bannerBadge = "";
    public String bannerIconId = "minecraft:splash_potion";
    public int bannerTicksRemaining = 0;
    public int bannerTotalTicks = 100;

    // Timestamps d'animations fluides 60 FPS (System.currentTimeMillis)
    public long hudAppearTimeMs = 0L;
    public long challengePopTimeMs = 0L;
    public long wheelStartTimeMs = 0L;
    private String lastChallengeId = "";

    public static ClientBingoState get() {
        return INSTANCE;
    }

    public void resetAll() {
        phase = GamePhase.IDLE;
        roundNumber = 0;
        remainingTicks = 0;
        currentChallenge = null;
        currentMalus = null;
        lastChallengeId = "";
        players.clear();
        history.clear();
        challengePool.clear();
        malusPool.clear();

        wheelActive = false;
        wheelChallengeReel.clear();
        wheelMalusReel.clear();

        clearSabotage();
        activeChipTicksRemaining = 0;
        activeChipFullRound = false;
        activeChipName = "";
        bannerVisible = false;
        bannerTicksRemaining = 0;
    }

    public void applySync(SyncGameStatePacket pkt) {
        GamePhase prevPhase = this.phase;
        this.phase = pkt.phase;
        if (prevPhase == GamePhase.IDLE && pkt.phase != GamePhase.IDLE) {
            this.hudAppearTimeMs = System.currentTimeMillis();
        }

        this.roundNumber = pkt.roundNumber;
        this.remainingTicks = pkt.remainingTicks;
        this.totalRoundTicks = pkt.totalRoundTicks;
        this.targetScore = pkt.targetScore;
        this.includeSurvivalPool = pkt.includeSurvivalPool;
        this.localPlayerIsOp = pkt.receiverIsOp;
        this.players = new ArrayList<PlayerStatusSnapshot>(pkt.players);

        if (pkt.includePools) {
            String nextChallengeKey = pkt.currentChallenge != null
                    ? (pkt.roundNumber + ":" + pkt.currentChallenge.id + ":" + pkt.currentChallenge.title) : "";
            if (!nextChallengeKey.isEmpty() && !nextChallengeKey.equals(this.lastChallengeId)) {
                this.lastChallengeId = nextChallengeKey;
                this.challengePopTimeMs = System.currentTimeMillis();
            }
            this.currentChallenge = pkt.currentChallenge;
            this.currentMalus = pkt.currentMalus;
            this.history = new ArrayList<RoundHistoryEntry>(pkt.history);
            this.challengePool = new ArrayList<ChallengeDefinition>(pkt.challengePool);
            this.malusPool = new ArrayList<MalusDefinition>(pkt.malusPool);
        }

        if (pkt.phase != GamePhase.SPINNING && wheelActive && wheelElapsedTicks >= wheelTotalTicks) {
            wheelActive = false;
        }
        if (pkt.phase != GamePhase.ROUND_ACTIVE && (sabotageFullRound || activeChipFullRound)) {
            clearSabotage();
            activeChipFullRound = false;
            activeChipTicksRemaining = 0;
            activeChipName = "";
        }
    }

    public void startWheel(SpinWheelPacket pkt) {
        this.wheelActive = true;
        this.wheelStartTimeMs = System.currentTimeMillis();
        this.wheelRoundNumber = pkt.roundNumber;
        this.wheelPlayerCount = pkt.playerCount;
        this.wheelTotalTicks = Math.max(40, pkt.totalSpinTicks);
        this.wheelWinnerIndex = pkt.winnerIndex;
        this.wheelElapsedTicks = 0;
        this.wheelLastDefiCardIdx = -1;
        this.wheelLastMalusCardIdx = -1;
        this.wheelDefiLockedSoundPlayed = false;
        this.wheelMalusLockedSoundPlayed = false;
        this.wheelChallengeReel = new ArrayList<ChallengeDefinition>(pkt.challengeReel);
        this.wheelMalusReel = new ArrayList<MalusDefinition>(pkt.malusReel);
    }

    public void applyMalusPacket(TriggerMalusPacket pkt) {
        if (pkt.clearSabotageOnly) {
            clearSabotage();
            activeChipTicksRemaining = 0;
            activeChipFullRound = false;
            activeChipName = "";
            return;
        }

        // Bannière d'alerte Top-Center (5 secondes d'affichage)
        this.bannerVisible = true;
        this.bannerPositive = false;
        this.bannerKicker = pkt.fullRound
                ? "bingomalus.banner.round_malus"
                : (pkt.sabotageCode != TriggerMalusPacket.SABOTAGE_NONE
                        ? "bingomalus.banner.sabotage"
                        : "bingomalus.banner.triggered");
        this.bannerTitle = pkt.title;
        this.bannerDesc = pkt.detail;
        this.bannerBadge = pkt.fullRound
                ? "bingomalus.hud.badge_round_upper"
                : (pkt.durationSeconds > 0 ? (pkt.durationSeconds + "s") : "bingomalus.banner.badge_active");
        this.bannerIconId = pkt.iconItemId;
        this.bannerTotalTicks = 100;
        this.bannerTicksRemaining = 100;

        // Puce compacte sous le HUD
        if (pkt.fullRound) {
            this.activeChipName = pkt.title;
            this.activeChipFullRound = true;
            this.activeChipTotalTicks = Math.max(20, this.totalRoundTicks);
            this.activeChipTicksRemaining = Math.max(20, this.remainingTicks);
        } else if (pkt.durationSeconds > 0) {
            this.activeChipName = pkt.title;
            this.activeChipFullRound = false;
            this.activeChipTotalTicks = pkt.durationSeconds * 20;
            this.activeChipTicksRemaining = pkt.durationSeconds * 20;
        }

        // Sabotage / contrainte mouvement client
        if (pkt.sabotageCode != TriggerMalusPacket.SABOTAGE_NONE && (pkt.fullRound || pkt.durationSeconds > 0)) {
            this.activeSabotageCode = pkt.sabotageCode;
            this.sabotageFullRound = pkt.fullRound;
            this.sabotageTotalTicks = pkt.fullRound ? Math.max(20, this.totalRoundTicks) : (pkt.durationSeconds * 20);
            this.sabotageTicksRemaining = pkt.fullRound ? Math.max(20, this.remainingTicks) : (pkt.durationSeconds * 20);

            if (pkt.sabotageCode == TriggerMalusPacket.SABOTAGE_WOBBLE) {
                ClientShaderHelper.applyWobble();
            } else if (pkt.sabotageCode == TriggerMalusPacket.SABOTAGE_FLIP) {
                ClientShaderHelper.applyFlip();
            } else {
                ClientShaderHelper.clearShader();
            }
        }
    }

    public void applyFeedbackPacket(RoundFeedbackPacket pkt) {
        this.bannerVisible = true;
        this.bannerPositive = pkt.positive;
        this.bannerKicker = pkt.kicker;
        this.bannerTitle = pkt.title;
        this.bannerDesc = pkt.subtitle;
        this.bannerBadge = pkt.badge;
        this.bannerIconId = pkt.iconItemId;
        this.bannerTotalTicks = 90;
        this.bannerTicksRemaining = 90;
    }

    public void clearSabotage() {
        this.activeSabotageCode = TriggerMalusPacket.SABOTAGE_NONE;
        this.sabotageTicksRemaining = 0;
        this.sabotageTotalTicks = 0;
        this.sabotageFullRound = false;
        ClientShaderHelper.clearShader();
    }

    public boolean isControlsInverted() {
        return activeSabotageCode == TriggerMalusPacket.SABOTAGE_INVERT && hasActiveSabotage();
    }

    public boolean isJumpBlocked() {
        return activeSabotageCode == TriggerMalusPacket.SABOTAGE_NO_JUMP && hasActiveSabotage();
    }

    public boolean isSprintBlocked() {
        return activeSabotageCode == TriggerMalusPacket.SABOTAGE_NO_SPRINT && hasActiveSabotage();
    }

    public boolean isSneakForced() {
        return activeSabotageCode == TriggerMalusPacket.SABOTAGE_FORCE_SNEAK && hasActiveSabotage();
    }

    public boolean hasActiveSabotage() {
        if (activeSabotageCode == TriggerMalusPacket.SABOTAGE_NONE) {
            return false;
        }
        return sabotageFullRound ? (phase == GamePhase.ROUND_ACTIVE) : (sabotageTicksRemaining > 0);
    }

    public boolean hasActiveChip() {
        if (activeChipName == null || activeChipName.isEmpty()) {
            return false;
        }
        return activeChipFullRound ? (phase == GamePhase.ROUND_ACTIVE) : (activeChipTicksRemaining > 0);
    }
}
