package com.bingomalus.game;

import com.bingomalus.config.BingoConfigManager;
import com.bingomalus.malus.MalusExecutor;
import com.bingomalus.malus.MalusRuleHandler;
import com.bingomalus.model.ChallengeDefinition;
import com.bingomalus.model.ChallengeType;
import com.bingomalus.model.GamePhase;
import com.bingomalus.model.MalusCategory;
import com.bingomalus.model.MalusDefinition;
import com.bingomalus.model.PlayerStatusSnapshot;
import com.bingomalus.model.RoundHistoryEntry;
import com.bingomalus.network.BingoNetwork;
import com.bingomalus.network.RoundFeedbackPacket;
import com.bingomalus.network.SpinWheelPacket;
import com.bingomalus.network.SyncGameStatePacket;
import com.bingomalus.network.TriggerMalusPacket;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.fml.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Moteur de jeu serveur multijoueur BingoMalus :
 *  - L'admin lance la roue (/bingo start ou /bingo spin ou bouton GUI [B])
 *  - La roue tourne simultanément chez tous les joueurs et révèle 1 Défi commun + 1 Malus commun
 *  - Le Malus s'applique immédiatement à tous pendant le Défi
 *  - À la fin de chaque manche (victoire ou expiration), le jeu attend que l'admin relance la roue
 */
public class BingoGameManager {
    private static final BingoGameManager INSTANCE = new BingoGameManager();

    public static final int WHEEL_SPIN_TICKS = 100; // 5.0s (4.2s spin + 0.8s verrouillage)
    public static final int WHEEL_REEL_SIZE = 36;
    public static final int WHEEL_WINNER_INDEX = 28;

    private final Random random = new Random();

    private GamePhase phase = GamePhase.IDLE;
    private int roundNumber = 0;
    private long serverTicks = 0L;
    private int spinTicksRemaining = 0;
    private int roundRemainingTicks = 0;
    private int roundTotalTicks = 180 * 20;

    private ChallengeDefinition currentChallenge = null;
    private MalusDefinition currentMalus = null;
    private List<MalusExecutor.EffectSpec> activeRoundPotionEffects = new ArrayList<MalusExecutor.EffectSpec>();
    private int activeRoundSabotageCode = TriggerMalusPacket.SABOTAGE_NONE;
    private boolean activeRoundMalusFullRound = false;

    private final Map<UUID, Integer> scores = new HashMap<UUID, Integer>();
    private final Map<UUID, String> knownPlayerNames = new HashMap<UUID, String>();
    private final Map<UUID, Integer> roundProgress = new HashMap<UUID, Integer>();
    private final Map<UUID, ActivePlayerMalus> playerMalusTrackers = new HashMap<UUID, ActivePlayerMalus>();
    private final Set<UUID> deadThisRound = new HashSet<UUID>();
    private final Set<UUID> pendingDeathMalus = new HashSet<UUID>();
    private final LinkedList<RoundHistoryEntry> history = new LinkedList<RoundHistoryEntry>();

    private static class ActivePlayerMalus {
        final String label;
        final long expireTick;

        ActivePlayerMalus(String label, long expireTick) {
            this.label = label;
            this.expireTick = expireTick;
        }
    }

    public static BingoGameManager get() {
        return INSTANCE;
    }

    public synchronized void resetOnServerLifecycle(MinecraftServer server) {
        MalusTestRunner.get().reset(server);
        clearActiveRoundMalusForAll(server);
        MalusExecutor.clearTemporaryBlocks(server);
        MalusRuleHandler.clearWarningCache();
        phase = GamePhase.IDLE;
        roundNumber = 0;
        serverTicks = 0L;
        spinTicksRemaining = 0;
        roundRemainingTicks = 0;
        currentChallenge = null;
        currentMalus = null;
        scores.clear();
        knownPlayerNames.clear();
        roundProgress.clear();
        playerMalusTrackers.clear();
        deadThisRound.clear();
        pendingDeathMalus.clear();
        history.clear();
    }

    public GamePhase getPhase() {
        return phase;
    }

    public synchronized void startNewGame(MinecraftServer server, String initiatorName) {
        MalusTestRunner.get().reset(server);
        BingoConfigManager.get(); // S'assure que les JSON sont chargés
        clearActiveRoundMalusForAll(server);
        MalusExecutor.clearTemporaryBlocks(server);
        MalusRuleHandler.clearWarningCache();

        scores.clear();
        knownPlayerNames.clear();
        roundProgress.clear();
        playerMalusTrackers.clear();
        deadThisRound.clear();
        pendingDeathMalus.clear();
        history.clear();
        roundNumber = 0;

        for (ServerPlayerEntity p : server.getPlayerList().getPlayers()) {
            scores.put(p.getUUID(), 0);
            knownPlayerNames.put(p.getUUID(), p.getScoreboardName());
        }

        int cfgDur = BingoConfigManager.get().getSettings().roundDurationSeconds;
        String durLabel = cfgDur <= 0 ? "∞ sans limite" : (cfgDur + "s/manche");
        broadcastChat(server, new StringTextComponent(
                TextFormatting.GOLD + "★ [BingoMalus] " + TextFormatting.YELLOW
                        + "Nouvelle partie lancée par " + TextFormatting.WHITE + initiatorName
                        + TextFormatting.GRAY + " (Objectif : "
                        + BingoConfigManager.get().getSettings().targetScore + " pts, "
                        + durLabel + ")"
        ));

        spinNextRound(server, initiatorName);
    }

    public synchronized void startOrSpinNextRound(MinecraftServer server, String initiatorName) {
        if (phase == GamePhase.IDLE) {
            startNewGame(server, initiatorName);
            return;
        }
        if (phase == GamePhase.SPINNING) {
            return;
        }
        spinNextRound(server, initiatorName);
    }

    public synchronized void spinNextRound(MinecraftServer server, String initiatorName) {
        BingoConfigManager cfg = BingoConfigManager.get();

        // Si une manche était en cours et que l'admin force un relancer, on marque la précédente expirée
        if (phase == GamePhase.ROUND_ACTIVE && !history.isEmpty() && history.getLast().status == RoundHistoryEntry.STATUS_ACTIVE) {
            history.getLast().status = RoundHistoryEntry.STATUS_FAILED;
            history.getLast().elapsedSeconds = computeElapsedSeconds();
        }

        clearActiveRoundMalusForAll(server);
        playerMalusTrackers.clear();
        roundProgress.clear();
        deadThisRound.clear();
        pendingDeathMalus.clear();

        ChallengeDefinition chosenChallenge = pickWeightedChallenge(cfg);
        MalusDefinition chosenMalus = pickWeightedMalus(cfg);

        roundNumber++;
        currentChallenge = chosenChallenge;
        currentMalus = chosenMalus;
        phase = GamePhase.SPINNING;
        spinTicksRemaining = WHEEL_SPIN_TICKS;
        roundTotalTicks = cfg.getSettings().roundDurationSeconds <= 0 ? 0 : (cfg.getSettings().roundDurationSeconds * 20);
        roundRemainingTicks = roundTotalTicks;

        // Construit les deux bandes de 36 cartes identiques pour tous les clients
        List<ChallengeDefinition> challengeReel = buildChallengeReel(cfg, chosenChallenge);
        List<MalusDefinition> malusReel = buildMalusReel(cfg, chosenMalus);

        int onlineCount = Math.max(1, server.getPlayerList().getPlayers().size());
        BingoNetwork.CHANNEL.send(
                PacketDistributor.ALL.noArg(),
                new SpinWheelPacket(roundNumber, WHEEL_SPIN_TICKS, WHEEL_WINNER_INDEX, onlineCount, challengeReel, malusReel)
        );

        broadcastChat(server, new TranslationTextComponent("bingomalus.msg.spin_started",
                new StringTextComponent(initiatorName).withStyle(TextFormatting.AQUA),
                roundNumber).withStyle(TextFormatting.GOLD));

        syncAllPlayers(server);
    }

    private void beginActiveRoundAfterSpin(MinecraftServer server) {
        if (currentChallenge == null || currentMalus == null) {
            phase = GamePhase.WAITING_ADMIN;
            syncAllPlayers(server);
            return;
        }

        phase = GamePhase.ROUND_ACTIVE;
        int durSec = BingoConfigManager.get().getSettings().roundDurationSeconds;
        roundTotalTicks = durSec <= 0 ? 0 : (durSec * 20);
        roundRemainingTicks = roundTotalTicks; // Si 0 (illimité), compte le temps écoulé en montant
        roundProgress.clear();
        deadThisRound.clear();
        pendingDeathMalus.clear();

        if (history.size() >= 10) {
            history.removeFirst();
        }
        history.addLast(new RoundHistoryEntry(
                roundNumber,
                currentChallenge.title,
                currentChallenge.iconItemId,
                currentMalus.name,
                RoundHistoryEntry.STATUS_ACTIVE,
                "",
                0
        ));

        ITextComponent chalComp = (!currentChallenge.custom && currentChallenge.id != null && !currentChallenge.id.startsWith("surv_"))
                ? new TranslationTextComponent("bingomalus.challenge." + currentChallenge.id).withStyle(TextFormatting.WHITE)
                : new StringTextComponent(currentChallenge.title).withStyle(TextFormatting.WHITE);
        ITextComponent malusComp = (!currentMalus.custom && currentMalus.id != null)
                ? new TranslationTextComponent("bingomalus.malus." + currentMalus.id + ".name").withStyle(TextFormatting.WHITE)
                : new StringTextComponent(currentMalus.name).withStyle(TextFormatting.WHITE);

        broadcastChat(server, new TranslationTextComponent("bingomalus.msg.round_header", roundNumber).withStyle(TextFormatting.GOLD));
        broadcastChat(server, new TranslationTextComponent("bingomalus.msg.round_challenge",
                chalComp, currentChallenge.type.getShortLabel()).withStyle(TextFormatting.GREEN));
        broadcastChat(server, new TranslationTextComponent("bingomalus.msg.round_malus",
                malusComp, currentMalus.getDurationBadge()).withStyle(TextFormatting.RED));

        // Résout le malus de la manche UNE fois pour tout le serveur (même effet/contrainte pour tous)
        currentMalus.normalize();
        activeRoundMalusFullRound = currentMalus.category.isContinuous() && currentMalus.durationSeconds == 0;
        activeRoundPotionEffects = MalusExecutor.resolvePotionEffects(currentMalus, random);
        activeRoundSabotageCode = MalusExecutor.resolveSabotageCode(currentMalus, random);

        // Synchronise d'abord la phase ROUND_ACTIVE chez tous les clients AVANT d'envoyer TriggerMalusPacket
        syncAllPlayers(server);

        // Applique immédiatement le Malus commun à TOUS les joueurs en même temps que le Défi !
        if (BingoConfigManager.get().getSettings().applyMalusOnRoundStart) {
            for (ServerPlayerEntity player : server.getPlayerList().getPlayers()) {
                scores.putIfAbsent(player.getUUID(), 0);
                knownPlayerNames.put(player.getUUID(), player.getScoreboardName());
                if (player.isAlive() && !player.isSpectator()) {
                    applyRoundMalusToPlayer(server, player, true);
                }
            }
        }

        syncAllPlayers(server);
    }

    /**
     * Applique directement un MalusDefinition pour la suite de test interactive (MalusTestRunner).
     */
    public synchronized void applySpecificMalusForTest(MinecraftServer server, MalusDefinition malus) {
        clearActiveRoundMalusForAll(server);
        MalusExecutor.clearTemporaryBlocks(server);
        playerMalusTrackers.clear();
        deadThisRound.clear();
        pendingDeathMalus.clear();

        if (phase != GamePhase.ROUND_ACTIVE) {
            roundNumber++;
            if (currentChallenge == null) {
                currentChallenge = pickWeightedChallenge(BingoConfigManager.get());
            }
            phase = GamePhase.ROUND_ACTIVE;
            roundTotalTicks = 0; // Sans limite pendant la session de test
            roundRemainingTicks = 0;
            roundProgress.clear();
        }

        currentMalus = malus;
        currentMalus.normalize();
        activeRoundMalusFullRound = currentMalus.category.isContinuous() && currentMalus.durationSeconds == 0;
        activeRoundPotionEffects = MalusExecutor.resolvePotionEffects(currentMalus, random);
        activeRoundSabotageCode = MalusExecutor.resolveSabotageCode(currentMalus, random);

        syncAllPlayers(server);

        for (ServerPlayerEntity player : server.getPlayerList().getPlayers()) {
            scores.putIfAbsent(player.getUUID(), 0);
            knownPlayerNames.put(player.getUUID(), player.getScoreboardName());
            if (player.isAlive() && !player.isSpectator()) {
                applyRoundMalusToPlayer(server, player, true);
            }
        }
        syncAllPlayers(server);
    }

    /**
     * Nettoie proprement tous les effets de test et repasse en IDLE sans afficher le podium.
     */
    public synchronized void stopTestQuietly(MinecraftServer server) {
        clearActiveRoundMalusForAll(server);
        MalusExecutor.clearTemporaryBlocks(server);
        MalusRuleHandler.clearWarningCache();
        playerMalusTrackers.clear();
        pendingDeathMalus.clear();
        deadThisRound.clear();
        currentMalus = null;
        phase = GamePhase.IDLE;
        syncAllPlayers(server);
    }

    /**
     * Applique immédiatement un malus précis par son ID pour test rapide OP (/bingo testmalus <id>).
     */
    public synchronized boolean testMalusNow(MinecraftServer server, String malusId, String initiatorName) {
        MalusTestRunner.get().reset(server);
        BingoConfigManager cfg = BingoConfigManager.get();
        MalusDefinition found = null;
        for (MalusDefinition m : cfg.getAllMaluses()) {
            if (m.id != null && m.id.equalsIgnoreCase(malusId)) {
                found = m;
                break;
            }
        }
        if (found == null) {
            return false;
        }
        String givenKit;
        if (found.category == MalusCategory.INVENTORY_LOSS) {
            givenKit = MalusTestRunner.get().giveTestKitForMalus(server, found);
            applySpecificMalusForTest(server, found);
        } else {
            applySpecificMalusForTest(server, found);
            givenKit = MalusTestRunner.get().giveTestKitForMalus(server, found);
        }
        String kitSuffix = givenKit.isEmpty() ? "" : ("\n" + TextFormatting.AQUA + "🎒 Item(s) de test prêtés : " + TextFormatting.WHITE + givenKit + TextFormatting.GRAY + " (/bingo testmalus stop pour nettoyer)");
        broadcastChat(server, new StringTextComponent(
                TextFormatting.GOLD + "🧪 [BingoMalus Test] " + TextFormatting.WHITE + initiatorName
                        + TextFormatting.GRAY + " a activé le malus : " + TextFormatting.RED + currentMalus.name
                        + TextFormatting.GRAY + " [" + currentMalus.category.getShortLabel() + " " + currentMalus.getDurationBadge() + "]"
                        + kitSuffix
        ));
        return true;
    }

    private void applyRoundMalusToPlayer(MinecraftServer server, ServerPlayerEntity player, boolean playSound) {
        if (currentMalus == null) {
            return;
        }
        MalusExecutor.AppliedMalusInfo info = MalusExecutor.applyResolvedToPlayer(
                server, player, currentMalus, activeRoundPotionEffects,
                activeRoundSabotageCode, activeRoundMalusFullRound, random, serverTicks, playSound);
        if (info.fullRound) {
            playerMalusTrackers.put(player.getUUID(), new ActivePlayerMalus(info.displayTitle, Long.MAX_VALUE));
        } else if (info.durationSeconds > 0) {
            playerMalusTrackers.put(player.getUUID(),
                    new ActivePlayerMalus(info.displayTitle, serverTicks + info.durationSeconds * 20L));
        } else {
            playerMalusTrackers.put(player.getUUID(),
                    new ActivePlayerMalus(info.displayTitle, serverTicks + 100L));
        }
    }

    public synchronized void tick(MinecraftServer server) {
        serverTicks++;
        MalusExecutor.tickTemporaryBlocks(server, serverTicks);
        MalusTestRunner.get().tick(server);

        if (phase == GamePhase.SPINNING) {
            spinTicksRemaining--;
            if (spinTicksRemaining <= 0) {
                beginActiveRoundAfterSpin(server);
            }
            return;
        }

        if (phase != GamePhase.ROUND_ACTIVE) {
            return;
        }

        if (roundTotalTicks > 0) {
            roundRemainingTicks--;
        } else {
            roundRemainingTicks++; // Mode sans limite : compteur de temps écoulé
        }

        // Maintien continu du Malus pendant TOUTE la durée de la manche (Potions + Règles/Contraintes)
        if (currentMalus != null && BingoConfigManager.get().getSettings().applyMalusOnRoundStart) {
            boolean isRule = currentMalus.category == MalusCategory.RULE;
            boolean doPotionRefresh = activeRoundMalusFullRound
                    && currentMalus.category == MalusCategory.POTION
                    && (serverTicks % 40 == 0);
            if (isRule || doPotionRefresh) {
                for (ServerPlayerEntity player : server.getPlayerList().getPlayers()) {
                    if (!player.isAlive() || player.isSpectator()) {
                        continue;
                    }
                    if (isRule) {
                        MalusRuleHandler.tickPlayer(player, currentMalus.param, serverTicks);
                    } else if (doPotionRefresh) {
                        MalusExecutor.refreshPotionEffects(player, activeRoundPotionEffects);
                    }
                }
            }
        }

        // Scan des inventaires toutes les 10 ticks (0.5s) pour les défis de type ITEM (ignoré pendant une suite de test malus)
        if (!MalusTestRunner.get().isActive() && currentChallenge != null && currentChallenge.type == ChallengeType.ITEM && serverTicks % 10 == 0) {
            checkItemChallengeProgress(server);
            if (phase != GamePhase.ROUND_ACTIVE) {
                return;
            }
        }

        // Expiration du chrono de la manche (uniquement si limite de temps activée)
        if (roundTotalTicks > 0 && roundRemainingTicks <= 0) {
            handleRoundTimeout(server);
            return;
        }

        // Synchronisation légère (timer + scores uniquement, sans les pools) toutes les 5 secondes (100 ticks)
        if (serverTicks % 100 == 0) {
            syncTickLightweight(server);
        }
    }

    private void checkItemChallengeProgress(MinecraftServer server) {
        ResourceLocation targetRl = ResourceLocation.tryParse(currentChallenge.targetId);
        if (targetRl == null) {
            return;
        }
        boolean anyProgressChanged = false;
        for (ServerPlayerEntity player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive() || player.isSpectator()) {
                continue;
            }
            int found = countMatchingItems(player, targetRl);
            Integer prev = roundProgress.put(player.getUUID(), found);
            if (prev == null || prev.intValue() != found) {
                anyProgressChanged = true;
            }
            if (found >= currentChallenge.count) {
                completeRoundWithWinner(server, player);
                return;
            }
        }
        if (anyProgressChanged && currentChallenge.count > 1) {
            syncTickLightweight(server);
        }
    }

    private int countMatchingItems(ServerPlayerEntity player, ResourceLocation targetRl) {
        int total = 0;
        for (ItemStack stack : player.inventory.items) {
            if (!stack.isEmpty() && !MalusTestRunner.isTestItemStack(stack) && targetRl.equals(stack.getItem().getRegistryName())) {
                total += stack.getCount();
            }
        }
        for (ItemStack stack : player.inventory.offhand) {
            if (!stack.isEmpty() && !MalusTestRunner.isTestItemStack(stack) && targetRl.equals(stack.getItem().getRegistryName())) {
                total += stack.getCount();
            }
        }
        return total;
    }

    public synchronized void onEntityKilled(MinecraftServer server, ServerPlayerEntity killer, Entity victim) {
        if (phase != GamePhase.ROUND_ACTIVE || currentChallenge == null || currentChallenge.type != ChallengeType.KILL) {
            return;
        }
        ResourceLocation victimId = victim.getType().getRegistryName();
        ResourceLocation targetId = ResourceLocation.tryParse(currentChallenge.targetId);
        if (victimId != null && victimId.equals(targetId)) {
            int next = roundProgress.getOrDefault(killer.getUUID(), 0) + 1;
            roundProgress.put(killer.getUUID(), next);
            if (next >= currentChallenge.count) {
                completeRoundWithWinner(server, killer);
            } else {
                syncTickLightweight(server);
            }
        }
    }

    public synchronized void onBlockMined(MinecraftServer server, ServerPlayerEntity miner, Block block) {
        if (phase != GamePhase.ROUND_ACTIVE || currentChallenge == null || currentChallenge.type != ChallengeType.MINE) {
            return;
        }
        ResourceLocation blockId = block.getRegistryName();
        ResourceLocation targetId = ResourceLocation.tryParse(currentChallenge.targetId);
        if (blockId != null && blockId.equals(targetId)) {
            int next = roundProgress.getOrDefault(miner.getUUID(), 0) + 1;
            roundProgress.put(miner.getUUID(), next);
            if (next >= currentChallenge.count) {
                completeRoundWithWinner(server, miner);
            } else {
                syncTickLightweight(server);
            }
        }
    }

    public synchronized void onItemEaten(MinecraftServer server, ServerPlayerEntity eater, Item item) {
        if (phase != GamePhase.ROUND_ACTIVE || currentChallenge == null || currentChallenge.type != ChallengeType.EAT) {
            return;
        }
        ResourceLocation itemId = item.getRegistryName();
        ResourceLocation targetId = ResourceLocation.tryParse(currentChallenge.targetId);
        if (itemId != null && itemId.equals(targetId)) {
            int next = roundProgress.getOrDefault(eater.getUUID(), 0) + 1;
            roundProgress.put(eater.getUUID(), next);
            if (next >= currentChallenge.count) {
                completeRoundWithWinner(server, eater);
            } else {
                syncTickLightweight(server);
            }
        }
    }

    public synchronized void onPlayerDeath(MinecraftServer server, ServerPlayerEntity player) {
        if (phase != GamePhase.ROUND_ACTIVE) {
            return;
        }
        deadThisRound.add(player.getUUID());
        if (BingoConfigManager.get().getSettings().malusOnDeath) {
            pendingDeathMalus.add(player.getUUID());
        }
        syncAllPlayers(server);
    }

    public synchronized boolean isItemBlockedByActiveRule(ServerPlayerEntity player, ItemStack stack) {
        if (phase != GamePhase.ROUND_ACTIVE || currentMalus == null || currentMalus.category != MalusCategory.RULE) {
            return false;
        }
        if (player == null || player.isCreative() || player.isSpectator()) {
            return false;
        }
        if (MalusRuleHandler.isItemForbidden(stack, currentMalus.param)) {
            ITextComponent malusLabel = (!currentMalus.custom && currentMalus.id != null)
                    ? new TranslationTextComponent("bingomalus.malus." + currentMalus.id + ".name")
                    : new StringTextComponent(currentMalus.name);
            MalusRuleHandler.notifyBlockedAction(player,
                    new TranslationTextComponent("bingomalus.msg.item_blocked", malusLabel), serverTicks);
            return true;
        }
        return false;
    }

    public synchronized boolean isBlockInteractBlockedByActiveRule(ServerPlayerEntity player, BlockState state, ItemStack heldItem) {
        if (phase != GamePhase.ROUND_ACTIVE || currentMalus == null || currentMalus.category != MalusCategory.RULE) {
            return false;
        }
        if (player == null || player.isCreative() || player.isSpectator()) {
            return false;
        }
        if (MalusRuleHandler.isCraftingTableForbidden(state, currentMalus.param)) {
            MalusRuleHandler.notifyBlockedAction(player,
                    new TranslationTextComponent("bingomalus.msg.crafting_table_blocked"), serverTicks);
            return true;
        }
        return isItemBlockedByActiveRule(player, heldItem);
    }

    public synchronized float getActiveRuleDamageMultiplier(ServerPlayerEntity player) {
        if (phase != GamePhase.ROUND_ACTIVE || currentMalus == null || currentMalus.category != MalusCategory.RULE) {
            return 1.0F;
        }
        if (player == null || player.isCreative() || player.isSpectator()) {
            return 1.0F;
        }
        return MalusRuleHandler.getDamageMultiplier(currentMalus.param);
    }

    public synchronized void onPlayerHurt(ServerPlayerEntity player) {
        if (phase != GamePhase.ROUND_ACTIVE || currentMalus == null || currentMalus.category != MalusCategory.RULE) {
            return;
        }
        MalusRuleHandler.onPlayerHurt(player, currentMalus.param, serverTicks);
    }

    public synchronized void onPlayerRespawn(MinecraftServer server, ServerPlayerEntity player) {
        boolean died = pendingDeathMalus.remove(player.getUUID());
        if (phase == GamePhase.ROUND_ACTIVE && currentMalus != null) {
            if (activeRoundMalusFullRound || died) {
                applyRoundMalusToPlayer(server, player, died);
                if (died) {
                    ITextComponent malusComp = (!currentMalus.custom && currentMalus.id != null)
                            ? new TranslationTextComponent("bingomalus.malus." + currentMalus.id + ".name").withStyle(TextFormatting.RED)
                            : new StringTextComponent(currentMalus.name).withStyle(TextFormatting.RED);
                    broadcastChat(server, new TranslationTextComponent("bingomalus.msg.death_malus",
                            new StringTextComponent(player.getScoreboardName()).withStyle(TextFormatting.WHITE),
                            malusComp).withStyle(TextFormatting.GRAY));
                }
            }
        } else {
            MalusRuleHandler.clearPlayerState(player);
        }
        syncPlayer(server, player);
    }

    public synchronized void onPlayerLogin(MinecraftServer server, ServerPlayerEntity player) {
        knownPlayerNames.put(player.getUUID(), player.getScoreboardName());
        if (phase != GamePhase.IDLE) {
            scores.putIfAbsent(player.getUUID(), 0);
        }
        if (phase == GamePhase.ROUND_ACTIVE && currentMalus != null && activeRoundMalusFullRound
                && player.isAlive() && !player.isSpectator()) {
            applyRoundMalusToPlayer(server, player, false);
        } else {
            MalusRuleHandler.clearPlayerState(player);
        }
        syncAllPlayers(server);
    }

    private void completeRoundWithWinner(MinecraftServer server, ServerPlayerEntity winner) {
        UUID winId = winner.getUUID();
        knownPlayerNames.put(winId, winner.getScoreboardName());
        int newScore = scores.getOrDefault(winId, 0) + 1;
        scores.put(winId, newScore);

        int elapsedSec = computeElapsedSeconds();
        if (!history.isEmpty() && history.getLast().status == RoundHistoryEntry.STATUS_ACTIVE) {
            RoundHistoryEntry entry = history.getLast();
            entry.status = RoundHistoryEntry.STATUS_FOUND;
            entry.winnerName = winner.getScoreboardName();
            entry.elapsedSeconds = elapsedSec;
        }

        // Particules + Son de victoire autour du gagnant et sur tout le serveur
        ServerWorld world = winner.getLevel();
        world.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                winner.getX(), winner.getY() + 1.2, winner.getZ(),
                45, 0.7, 0.9, 0.7, 0.25);
        world.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                winner.getX(), winner.getY() + 1.0, winner.getZ(),
                25, 0.8, 0.8, 0.8, 0.05);

        for (ServerPlayerEntity p : server.getPlayerList().getPlayers()) {
            p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.MASTER, 0.9F, 1.05F);
        }

        clearActiveRoundMalusForAll(server);
        playerMalusTrackers.clear();

        int targetScore = BingoConfigManager.get().getSettings().targetScore;
        String challengeTitle = currentChallenge != null ? currentChallenge.title : "Défi";
        String challengeIcon = currentChallenge != null ? currentChallenge.iconItemId : "minecraft:diamond";

        BingoNetwork.CHANNEL.send(
                PacketDistributor.ALL.noArg(),
                new RoundFeedbackPacket(
                        true,
                        "bingomalus.banner.challenge_complete",
                        winner.getScoreboardName() + " : " + challengeTitle,
                        newScore >= targetScore
                                ? "bingomalus.banner.final_victory"
                                : "bingomalus.banner.waiting_admin",
                        newScore + "/" + targetScore,
                        challengeIcon
                )
        );

        ITextComponent chalComp = (currentChallenge != null && !currentChallenge.custom && currentChallenge.id != null && !currentChallenge.id.startsWith("surv_"))
                ? new TranslationTextComponent("bingomalus.challenge." + currentChallenge.id).withStyle(TextFormatting.YELLOW)
                : new StringTextComponent(challengeTitle).withStyle(TextFormatting.YELLOW);
        broadcastChat(server, new TranslationTextComponent("bingomalus.msg.round_won",
                new StringTextComponent(winner.getScoreboardName()).withStyle(TextFormatting.GOLD),
                chalComp,
                newScore, targetScore).withStyle(TextFormatting.GREEN));

        if (newScore >= targetScore) {
            broadcastPodium(server, new TranslationTextComponent("bingomalus.msg.podium_victory",
                    winner.getScoreboardName().toUpperCase()));
            phase = GamePhase.IDLE;
        } else {
            phase = GamePhase.WAITING_ADMIN;
            broadcastChat(server, new TranslationTextComponent("bingomalus.msg.waiting_admin").withStyle(TextFormatting.GRAY));
        }

        syncAllPlayers(server);
    }

    private void handleRoundTimeout(MinecraftServer server) {
        if (!history.isEmpty() && history.getLast().status == RoundHistoryEntry.STATUS_ACTIVE) {
            RoundHistoryEntry entry = history.getLast();
            entry.status = RoundHistoryEntry.STATUS_FAILED;
            entry.elapsedSeconds = roundTotalTicks / 20;
        }

        clearActiveRoundMalusForAll(server);
        playerMalusTrackers.clear();

        broadcastChat(server, new TranslationTextComponent("bingomalus.msg.timeout",
                new StringTextComponent(currentChallenge != null ? currentChallenge.title : "Challenge").withStyle(TextFormatting.WHITE))
                .withStyle(TextFormatting.RED));

        phase = GamePhase.WAITING_ADMIN;
        broadcastChat(server, new TranslationTextComponent("bingomalus.msg.waiting_admin").withStyle(TextFormatting.GRAY));
        syncAllPlayers(server);
    }

    public synchronized void skipRound(MinecraftServer server) {
        if (phase != GamePhase.ROUND_ACTIVE && phase != GamePhase.SPINNING) {
            return;
        }
        if (!history.isEmpty() && history.getLast().status == RoundHistoryEntry.STATUS_ACTIVE) {
            history.getLast().status = RoundHistoryEntry.STATUS_FAILED;
            history.getLast().winnerName = "Skipped";
            history.getLast().elapsedSeconds = computeElapsedSeconds();
        }
        clearActiveRoundMalusForAll(server);
        playerMalusTrackers.clear();
        phase = GamePhase.WAITING_ADMIN;

        broadcastChat(server, new TranslationTextComponent("bingomalus.msg.round_skipped", roundNumber)
                .withStyle(TextFormatting.YELLOW));
        syncAllPlayers(server);
    }

    public synchronized void stopGame(MinecraftServer server) {
        MalusTestRunner.get().reset(server);
        clearActiveRoundMalusForAll(server);
        MalusExecutor.clearTemporaryBlocks(server);
        MalusRuleHandler.clearWarningCache();
        playerMalusTrackers.clear();
        pendingDeathMalus.clear();
        deadThisRound.clear();
        phase = GamePhase.IDLE;

        broadcastPodium(server, new TranslationTextComponent("bingomalus.msg.podium_game_over"));
        syncAllPlayers(server);
    }

    private int computeElapsedSeconds() {
        if (roundTotalTicks <= 0) {
            return Math.max(0, roundRemainingTicks / 20);
        }
        return Math.max(0, (roundTotalTicks - roundRemainingTicks) / 20);
    }

    public synchronized void toggleUnlimitedTime(MinecraftServer server) {
        BingoConfigManager cfg = BingoConfigManager.get();
        int nextDur = cfg.getSettings().roundDurationSeconds <= 0 ? 180 : 0;
        updateConfig(server, nextDur, cfg.getSettings().targetScore);
    }

    public synchronized void updateConfig(MinecraftServer server, int durationSeconds, int targetScore) {
        BingoConfigManager cfg = BingoConfigManager.get();
        cfg.getSettings().roundDurationSeconds = durationSeconds <= 0 ? 0 : Math.max(15, durationSeconds);
        cfg.getSettings().targetScore = Math.max(1, targetScore);
        cfg.saveSettings();

        int prevTotal = roundTotalTicks;
        roundTotalTicks = cfg.getSettings().roundDurationSeconds <= 0 ? 0 : (cfg.getSettings().roundDurationSeconds * 20);
        if (phase == GamePhase.ROUND_ACTIVE) {
            if (roundTotalTicks == 0 && prevTotal > 0) {
                roundRemainingTicks = Math.max(0, prevTotal - roundRemainingTicks);
            } else if (roundTotalTicks > 0 && prevTotal == 0) {
                roundRemainingTicks = Math.max(20, roundTotalTicks - roundRemainingTicks);
            } else if (roundTotalTicks > 0 && roundRemainingTicks > roundTotalTicks) {
                roundRemainingTicks = roundTotalTicks;
            }
        }

        ITextComponent durLabel = cfg.getSettings().roundDurationSeconds <= 0
                ? new TranslationTextComponent("bingomalus.msg.config_unlimited").withStyle(TextFormatting.YELLOW)
                : new TranslationTextComponent("bingomalus.msg.config_seconds", cfg.getSettings().roundDurationSeconds).withStyle(TextFormatting.YELLOW);
        broadcastChat(server, new TranslationTextComponent("bingomalus.msg.config_updated",
                durLabel,
                new StringTextComponent(String.valueOf(cfg.getSettings().targetScore)).withStyle(TextFormatting.GREEN))
                .withStyle(TextFormatting.GOLD));
        syncAllPlayers(server);
    }

    private void broadcastPodium(MinecraftServer server, ITextComponent header) {
        List<Map.Entry<UUID, Integer>> ranked = new ArrayList<Map.Entry<UUID, Integer>>(scores.entrySet());
        Collections.sort(ranked, new Comparator<Map.Entry<UUID, Integer>>() {
            @Override
            public int compare(Map.Entry<UUID, Integer> a, Map.Entry<UUID, Integer> b) {
                return Integer.compare(b.getValue(), a.getValue());
            }
        });

        broadcastChat(server, new StringTextComponent(TextFormatting.GOLD + "════════════════════════════════"));
        broadcastChat(server, header.copy().withStyle(TextFormatting.YELLOW));
        if (ranked.isEmpty()) {
            broadcastChat(server, new TranslationTextComponent("bingomalus.msg.podium_empty").withStyle(TextFormatting.GRAY));
        } else {
            for (int i = 0; i < ranked.size(); i++) {
                Map.Entry<UUID, Integer> e = ranked.get(i);
                String name = knownPlayerNames.getOrDefault(e.getKey(), "Player");
                TextFormatting color = i == 0 ? TextFormatting.GOLD : (i == 1 ? TextFormatting.GRAY : (i == 2 ? TextFormatting.DARK_RED : TextFormatting.WHITE));
                String medal = i == 0 ? "★ #1 " : ("  #" + (i + 1) + " ");
                broadcastChat(server, new StringTextComponent(
                        color + medal + name + TextFormatting.DARK_GRAY + " — "
                                + TextFormatting.GREEN + e.getValue() + " pt(s)"
                ));
            }
        }
        broadcastChat(server, new StringTextComponent(TextFormatting.GOLD + "════════════════════════════════"));
    }

    private void clearActiveRoundMalusForAll(MinecraftServer server) {
        if (server != null && server.getPlayerList() != null) {
            for (ServerPlayerEntity player : server.getPlayerList().getPlayers()) {
                MalusExecutor.clearRoundEffectsFromPlayer(player, activeRoundPotionEffects);
            }
        }
        activeRoundPotionEffects.clear();
        activeRoundSabotageCode = TriggerMalusPacket.SABOTAGE_NONE;
        activeRoundMalusFullRound = false;
        if (server != null) {
            BingoNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), TriggerMalusPacket.clearPacket());
        }
    }

    /**
     * Synchronisation légère envoyée périodiquement (~100 octets au lieu de ~7 Ko) :
     * ne renvoie pas les pools de défis/malus ni l'historique afin d'éviter toute congestion Netty avec les chunks.
     */
    private void syncTickLightweight(MinecraftServer server) {
        if (server == null || server.getPlayerList() == null) {
            return;
        }
        List<PlayerStatusSnapshot> snapshots = buildPlayerSnapshots(server);
        BingoConfigManager cfg = BingoConfigManager.get();
        int target = cfg.getSettings().targetScore;
        boolean survPool = cfg.getDefisFile().includeSurvivalRandomPool;

        for (ServerPlayerEntity player : server.getPlayerList().getPlayers()) {
            BingoNetwork.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> player),
                    SyncGameStatePacket.lightweightTick(
                            phase, roundNumber, roundRemainingTicks, roundTotalTicks,
                            target, survPool, player.hasPermissions(2), snapshots
                    )
            );
        }
    }

    public synchronized void syncAllPlayers(MinecraftServer server) {
        if (server == null) {
            return;
        }
        List<PlayerStatusSnapshot> snapshots = buildPlayerSnapshots(server);
        List<RoundHistoryEntry> histCopy = new ArrayList<RoundHistoryEntry>(history);
        BingoConfigManager cfg = BingoConfigManager.get();
        List<ChallengeDefinition> cPool = new ArrayList<ChallengeDefinition>(cfg.getAllChallenges());
        List<MalusDefinition> mPool = new ArrayList<MalusDefinition>(cfg.getAllMaluses());

        for (ServerPlayerEntity player : server.getPlayerList().getPlayers()) {
            boolean isOp = player.hasPermissions(2);
            BingoNetwork.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> player),
                    new SyncGameStatePacket(
                            phase, roundNumber, roundRemainingTicks, roundTotalTicks,
                            cfg.getSettings().targetScore, cfg.getDefisFile().includeSurvivalRandomPool, isOp,
                            currentChallenge, currentMalus,
                            snapshots, histCopy, cPool, mPool
                    )
            );
        }
    }

    public synchronized void syncPlayer(MinecraftServer server, ServerPlayerEntity player) {
        List<PlayerStatusSnapshot> snapshots = buildPlayerSnapshots(server);
        List<RoundHistoryEntry> histCopy = new ArrayList<RoundHistoryEntry>(history);
        BingoConfigManager cfg = BingoConfigManager.get();
        BingoNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new SyncGameStatePacket(
                        phase, roundNumber, roundRemainingTicks, roundTotalTicks,
                        cfg.getSettings().targetScore, cfg.getDefisFile().includeSurvivalRandomPool, player.hasPermissions(2),
                        currentChallenge, currentMalus,
                        snapshots, histCopy,
                        new ArrayList<ChallengeDefinition>(cfg.getAllChallenges()),
                        new ArrayList<MalusDefinition>(cfg.getAllMaluses())
                )
        );
    }

    private List<PlayerStatusSnapshot> buildPlayerSnapshots(MinecraftServer server) {
        Map<UUID, ServerPlayerEntity> onlineMap = new HashMap<UUID, ServerPlayerEntity>();
        for (ServerPlayerEntity p : server.getPlayerList().getPlayers()) {
            onlineMap.put(p.getUUID(), p);
            knownPlayerNames.put(p.getUUID(), p.getScoreboardName());
            scores.putIfAbsent(p.getUUID(), 0);
        }

        List<PlayerStatusSnapshot> list = new ArrayList<PlayerStatusSnapshot>();
        for (Map.Entry<UUID, Integer> entry : scores.entrySet()) {
            UUID id = entry.getKey();
            String name = knownPlayerNames.getOrDefault(id, "Joueur");
            int sc = entry.getValue();
            int prog = roundProgress.getOrDefault(id, 0);

            int stCode = PlayerStatusSnapshot.STATUS_SEARCHING;
            String stText = phase == GamePhase.WAITING_ADMIN ? "bingomalus.status.waiting_admin"
                    : (phase == GamePhase.IDLE ? "bingomalus.status.ready" : "bingomalus.status.searching");

            if (deadThisRound.contains(id) && phase == GamePhase.ROUND_ACTIVE) {
                stCode = PlayerStatusSnapshot.STATUS_DEAD;
                stText = "bingomalus.status.dead";
            } else {
                ActivePlayerMalus am = playerMalusTrackers.get(id);
                if (am != null && (am.expireTick == Long.MAX_VALUE || serverTicks < am.expireTick)) {
                    stCode = PlayerStatusSnapshot.STATUS_MALUS;
                    if (am.expireTick == Long.MAX_VALUE) {
                        stText = am.label;
                    } else {
                        int remSec = (int) Math.ceil((am.expireTick - serverTicks) / 20.0);
                        stText = am.label + " (" + remSec + "s)";
                    }
                }
            }
            if (!onlineMap.containsKey(id)) {
                stText = "bingomalus.status.offline";
            }

            list.add(new PlayerStatusSnapshot(id, name, sc, prog, stCode, stText));
        }

        Collections.sort(list, new Comparator<PlayerStatusSnapshot>() {
            @Override
            public int compare(PlayerStatusSnapshot a, PlayerStatusSnapshot b) {
                int cmp = Integer.compare(b.score, a.score);
                return cmp != 0 ? cmp : a.name.compareToIgnoreCase(b.name);
            }
        });
        return list;
    }

    private ChallengeDefinition pickWeightedChallenge(BingoConfigManager cfg) {
        List<ChallengeDefinition> enabled = cfg.getEnabledChallenges();
        boolean useSurvival = cfg.getDefisFile().includeSurvivalRandomPool;

        if (enabled.isEmpty() || (useSurvival && random.nextInt(100) < cfg.getDefisFile().survivalPoolChancePercent)) {
            return SurvivalItemPool.pickRandomSurvivalChallenge(random);
        }

        int totalWeight = 0;
        for (ChallengeDefinition c : enabled) {
            totalWeight += Math.max(1, c.weight);
        }
        int roll = random.nextInt(Math.max(1, totalWeight));
        int acc = 0;
        for (ChallengeDefinition c : enabled) {
            acc += Math.max(1, c.weight);
            if (roll < acc) {
                return c;
            }
        }
        return enabled.get(0);
    }

    private MalusDefinition pickWeightedMalus(BingoConfigManager cfg) {
        List<MalusDefinition> enabled = cfg.getEnabledMaluses();
        if (enabled.isEmpty()) {
            return new MalusDefinition();
        }
        int totalWeight = 0;
        for (MalusDefinition m : enabled) {
            totalWeight += Math.max(1, m.weight);
        }
        int roll = random.nextInt(Math.max(1, totalWeight));
        int acc = 0;
        for (MalusDefinition m : enabled) {
            acc += Math.max(1, m.weight);
            if (roll < acc) {
                return m;
            }
        }
        return enabled.get(0);
    }

    private List<ChallengeDefinition> buildChallengeReel(BingoConfigManager cfg, ChallengeDefinition winner) {
        List<ChallengeDefinition> enabled = cfg.getEnabledChallenges();
        List<ChallengeDefinition> reel = new ArrayList<ChallengeDefinition>(WHEEL_REEL_SIZE);
        for (int i = 0; i < WHEEL_REEL_SIZE; i++) {
            if (i == WHEEL_WINNER_INDEX) {
                reel.add(winner);
            } else if (!enabled.isEmpty() && (!cfg.getDefisFile().includeSurvivalRandomPool || random.nextInt(100) >= 35)) {
                reel.add(enabled.get(random.nextInt(enabled.size())));
            } else {
                reel.add(SurvivalItemPool.pickRandomSurvivalChallenge(random));
            }
        }
        return reel;
    }

    private List<MalusDefinition> buildMalusReel(BingoConfigManager cfg, MalusDefinition winner) {
        List<MalusDefinition> enabled = cfg.getEnabledMaluses();
        List<MalusDefinition> reel = new ArrayList<MalusDefinition>(WHEEL_REEL_SIZE);
        for (int i = 0; i < WHEEL_REEL_SIZE; i++) {
            if (i == WHEEL_WINNER_INDEX || enabled.isEmpty()) {
                reel.add(winner);
            } else {
                reel.add(enabled.get(random.nextInt(enabled.size())));
            }
        }
        return reel;
    }

    private void broadcastChat(MinecraftServer server, ITextComponent message) {
        server.getPlayerList().broadcastMessage(message, ChatType.SYSTEM, Util.NIL_UUID);
    }
}
