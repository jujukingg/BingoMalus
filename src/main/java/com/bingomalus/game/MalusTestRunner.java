package com.bingomalus.game;

import com.bingomalus.config.BingoConfigManager;
import com.bingomalus.model.MalusCategory;
import com.bingomalus.model.MalusDefinition;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Util;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.IFormattableTextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.util.text.event.HoverEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * Orchestrateur de test automatique et interactif de tous les malus (/bingo testmalus auto [delai_sec]).
 *  - Prête automatiquement les items nécessaires pour tester chaque malus (tag NBT "bingomalus_test_item")
 *  - Nettoie automatiquement ces items prêtés au passage au malus suivant ou à l'arrêt
 *  - Affiche des boutons cliquables dans le chat : [✔ BON] [✖ BUG] [⏸ PAUSE] [⏭ SUIVANT] [⏹ STOP]
 *  - Génère un bilan récapitulatif complet à la fin
 */
public class MalusTestRunner {
    private static final MalusTestRunner INSTANCE = new MalusTestRunner();
    private static final String TEST_ITEM_TAG = "bingomalus_test_item";

    public static final int DEFAULT_AUTO_DELAY_SECONDS = 20;

    private boolean active = false;
    private boolean paused = false;
    private int delayTicks = DEFAULT_AUTO_DELAY_SECONDS * 20;
    private int ticksUntilNext = 0;
    private int currentIndex = -1;

    private final List<MalusDefinition> queue = new ArrayList<MalusDefinition>();
    private final List<MalusDefinition> passedList = new ArrayList<MalusDefinition>();
    private final List<MalusDefinition> failedList = new ArrayList<MalusDefinition>();
    private final List<MalusDefinition> skippedList = new ArrayList<MalusDefinition>();

    public static MalusTestRunner get() {
        return INSTANCE;
    }

    public synchronized boolean isActive() {
        return active;
    }

    public synchronized void reset(MinecraftServer server) {
        if (server != null) {
            clearAllTestItems(server);
        }
        active = false;
        paused = false;
        ticksUntilNext = 0;
        currentIndex = -1;
        queue.clear();
        passedList.clear();
        failedList.clear();
        skippedList.clear();
    }

    public synchronized void startAutoTest(MinecraftServer server, int delaySeconds, String initiator) {
        List<MalusDefinition> all = BingoConfigManager.get().getAllMaluses();
        if (all.isEmpty()) {
            broadcast(server, new StringTextComponent(
                    TextFormatting.RED + "[BingoMalus Test] Aucun malus configuré à tester !"
            ));
            return;
        }

        clearAllTestItems(server);
        queue.clear();
        queue.addAll(all);
        passedList.clear();
        failedList.clear();
        skippedList.clear();

        this.active = true;
        this.paused = false;
        this.delayTicks = delaySeconds <= 0 ? 0 : Math.max(3, delaySeconds) * 20;
        this.currentIndex = -1;

        String modeText = delayTicks == 0
                ? "Mode MANUEL (cliquez sur ✔ BON / ✖ BUG pour avancer)"
                : ("Passage auto toutes les " + (delayTicks / 20) + "s (ou cliquez pour valider immédiatement)");
        broadcast(server, new StringTextComponent(
                TextFormatting.GOLD + "══════════════════════════════════════\n"
                        + TextFormatting.YELLOW + "🧪 SUITE DE TEST AUTO : " + queue.size() + " MALUS\n"
                        + TextFormatting.GRAY + modeText + "\n"
                        + TextFormatting.AQUA + "🎒 Les items de test sont prêtés et retirés automatiquement.\n"
                        + TextFormatting.GOLD + "══════════════════════════════════════"
        ));

        advanceToNext(server);
    }

    public synchronized void tick(MinecraftServer server) {
        if (!active || paused || delayTicks <= 0) {
            return;
        }
        ticksUntilNext--;
        if (ticksUntilNext == 100 && delayTicks >= 200) {
            broadcast(server, new StringTextComponent(
                    TextFormatting.DARK_GRAY + "⏳ Passage au malus suivant dans 5s... (cliquez sur [⏸ PAUSE] si besoin)"
            ));
        }
        if (ticksUntilNext <= 0) {
            if (currentIndex >= 0 && currentIndex < queue.size()) {
                skippedList.add(queue.get(currentIndex));
            }
            advanceToNext(server);
        }
    }

    public synchronized void recordVote(MinecraftServer server, boolean ok) {
        if (!active || currentIndex < 0 || currentIndex >= queue.size()) {
            broadcast(server, new StringTextComponent(
                    TextFormatting.GRAY + "[BingoMalus Test] Aucun test auto en cours. Lancez /bingo testmalus auto"
            ));
            return;
        }
        MalusDefinition current = queue.get(currentIndex);
        if (ok) {
            passedList.add(current);
            broadcast(server, new StringTextComponent(
                    TextFormatting.GREEN + "✔ Validé : " + TextFormatting.WHITE + current.name
                            + TextFormatting.DARK_GRAY + " (" + current.id + ")"
            ));
        } else {
            failedList.add(current);
            broadcast(server, new StringTextComponent(
                    TextFormatting.RED + "✖ Signalé BUG : " + TextFormatting.WHITE + current.name
                            + TextFormatting.DARK_GRAY + " (" + current.id + ")"
            ));
        }
        advanceToNext(server);
    }

    public synchronized void skipCurrent(MinecraftServer server) {
        if (!active || currentIndex < 0 || currentIndex >= queue.size()) {
            broadcast(server, new StringTextComponent(
                    TextFormatting.GRAY + "[BingoMalus Test] Aucun test auto en cours."
            ));
            return;
        }
        MalusDefinition current = queue.get(currentIndex);
        skippedList.add(current);
        broadcast(server, new StringTextComponent(
                TextFormatting.YELLOW + "⏭ Passé : " + TextFormatting.WHITE + current.name
        ));
        advanceToNext(server);
    }

    public synchronized void togglePause(MinecraftServer server) {
        if (!active) {
            broadcast(server, new StringTextComponent(
                    TextFormatting.GRAY + "[BingoMalus Test] Aucun test auto en cours."
            ));
            return;
        }
        paused = !paused;
        if (!paused && delayTicks > 0 && ticksUntilNext < 100) {
            ticksUntilNext = delayTicks;
        }
        IFormattableTextComponent msg = new StringTextComponent(
                paused
                        ? TextFormatting.GOLD + "⏸ [Test Auto] Minuteur EN PAUSE — prenez le temps de tester ! "
                        : TextFormatting.GREEN + "▶ [Test Auto] Minuteur REPRIS ! "
        );
        msg.append(makeClickableControls());
        broadcast(server, msg);
    }

    public synchronized void stopTest(MinecraftServer server) {
        clearAllTestItems(server);
        if (!active) {
            BingoGameManager.get().stopTestQuietly(server);
            broadcast(server, new StringTextComponent(
                    TextFormatting.YELLOW + "[BingoMalus Test] Effets et items de test nettoyés."
            ));
            return;
        }
        finishAndPrintReport(server, true);
    }

    /**
     * Prête temporairement les items adaptés au malus testé (appelé aussi par /bingo testmalus <id>).
     */
    public synchronized String giveTestKitForMalus(MinecraftServer server, MalusDefinition malus) {
        clearAllTestItems(server);
        if (server == null || server.getPlayerList() == null || malus == null) {
            return "";
        }

        List<ItemStack> kit = buildKitForMalus(malus);
        if (kit.isEmpty()) {
            return "";
        }

        for (ServerPlayerEntity player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive() || player.isSpectator()) {
                continue;
            }
            for (ItemStack template : kit) {
                ItemStack copy = template.copy();
                // Place en priorité dans la hotbar (0..8) si possible pour que le joueur le voie tout de suite
                boolean placed = false;
                if (malus.category == MalusCategory.RULE && "HOTBAR_ONLY".equalsIgnoreCase(malus.param.trim())) {
                    // Pour HOTBAR_ONLY, met directement un objet en slot 9+ pour tester l'expulsion
                    if (player.inventory.items.get(9).isEmpty()) {
                        player.inventory.items.set(9, copy);
                        placed = true;
                    }
                } else {
                    for (int h = 0; h < 9; h++) {
                        if (player.inventory.items.get(h).isEmpty()) {
                            player.inventory.items.set(h, copy);
                            placed = true;
                            break;
                        }
                    }
                }
                if (!placed) {
                    player.inventory.add(copy);
                }
            }
            player.inventory.setChanged();
            player.inventoryMenu.broadcastChanges();
        }

        StringBuilder names = new StringBuilder();
        for (int i = 0; i < kit.size(); i++) {
            ItemStack st = kit.get(i);
            if (i > 0) {
                names.append(", ");
            }
            if (st.getCount() > 1) {
                names.append(st.getCount()).append("× ");
            }
            names.append(new TranslationTextComponent(st.getItem().getDescriptionId()).getString());
        }
        return names.toString();
    }

    /**
     * Retire proprement tous les items taggés "bingomalus_test_item" de tous les joueurs et du sol autour d'eux.
     */
    public synchronized void clearAllTestItems(MinecraftServer server) {
        if (server == null || server.getPlayerList() == null) {
            return;
        }
        for (ServerPlayerEntity player : server.getPlayerList().getPlayers()) {
            boolean changed = false;
            for (int i = 0; i < player.inventory.items.size(); i++) {
                if (isTestItem(player.inventory.items.get(i))) {
                    player.inventory.items.set(i, ItemStack.EMPTY);
                    changed = true;
                }
            }
            for (int i = 0; i < player.inventory.offhand.size(); i++) {
                if (isTestItem(player.inventory.offhand.get(i))) {
                    player.inventory.offhand.set(i, ItemStack.EMPTY);
                    changed = true;
                }
            }
            for (int i = 0; i < player.inventory.armor.size(); i++) {
                if (isTestItem(player.inventory.armor.get(i))) {
                    player.inventory.armor.set(i, ItemStack.EMPTY);
                    changed = true;
                }
            }
            if (isTestItem(player.inventory.getCarried())) {
                player.inventory.setCarried(ItemStack.EMPTY);
                changed = true;
            }
            if (changed) {
                player.inventory.setChanged();
                player.inventoryMenu.broadcastChanges();
            }

            // Nettoie aussi les items de test droppés au sol autour du joueur (ex: CLUMSY_HANDS / HOTBAR_ONLY)
            AxisAlignedBB box = player.getBoundingBox().inflate(14.0D);
            List<ItemEntity> dropped = player.getLevel().getEntitiesOfClass(ItemEntity.class, box);
            for (ItemEntity ent : dropped) {
                if (isTestItem(ent.getItem())) {
                    ent.remove();
                }
            }
        }
    }

    private List<ItemStack> buildKitForMalus(MalusDefinition malus) {
        List<ItemStack> kit = new ArrayList<ItemStack>();
        String p = malus.param == null ? "" : malus.param.trim().toUpperCase();

        if (malus.category == MalusCategory.RULE) {
            if ("NO_IRON_PICKAXE".equals(p)) {
                kit.add(makeTestStack(Items.IRON_PICKAXE, 1));
            } else if ("NO_WOOD_TOOLS".equals(p)) {
                kit.add(makeTestStack(Items.WOODEN_PICKAXE, 1));
                kit.add(makeTestStack(Items.WOODEN_SWORD, 1));
            } else if ("NO_STONE_TOOLS".equals(p)) {
                kit.add(makeTestStack(Items.STONE_PICKAXE, 1));
                kit.add(makeTestStack(Items.STONE_SWORD, 1));
            } else if ("NO_IRON_TOOLS".equals(p)) {
                kit.add(makeTestStack(Items.IRON_PICKAXE, 1));
                kit.add(makeTestStack(Items.IRON_SWORD, 1));
            } else if ("NO_PICKAXE".equals(p)) {
                kit.add(makeTestStack(Items.IRON_PICKAXE, 1));
                kit.add(makeTestStack(Items.STONE_PICKAXE, 1));
            } else if ("NO_SWORD".equals(p)) {
                kit.add(makeTestStack(Items.IRON_SWORD, 1));
            } else if ("NO_TORCHES".equals(p)) {
                kit.add(makeTestStack(Items.TORCH, 4));
                kit.add(makeTestStack(Items.LANTERN, 1));
            } else if ("NO_CRAFTING_TABLE".equals(p)) {
                kit.add(makeTestStack(Items.CRAFTING_TABLE, 1));
            } else if ("VEGETARIAN".equals(p)) {
                kit.add(makeTestStack(Items.COOKED_BEEF, 2));
                kit.add(makeTestStack(Items.COOKED_SALMON, 2));
                kit.add(makeTestStack(Items.BREAD, 2));
            } else if ("NO_ARMOR".equals(p)) {
                kit.add(makeTestStack(Items.IRON_HELMET, 1));
                kit.add(makeTestStack(Items.IRON_CHESTPLATE, 1));
            } else if ("CLUMSY_HANDS".equals(p)) {
                kit.add(makeTestStack(Items.DIAMOND_SWORD, 1));
            } else if ("WATER_DAMAGE".equals(p)) {
                kit.add(makeTestStack(Items.WATER_BUCKET, 1));
            } else if ("HOTBAR_ONLY".equals(p)) {
                kit.add(makeTestStack(Items.COBBLESTONE, 4));
            } else if (p.startsWith("FORBID_ITEM:")) {
                String listPart = malus.param.substring(malus.param.indexOf(':') + 1);
                String[] entries = listPart.split(",");
                for (String entry : entries) {
                    String clean = entry.trim().toLowerCase();
                    if (clean.isEmpty()) continue;
                    if (!clean.contains(":")) clean = "minecraft:" + clean;
                    ResourceLocation rl = ResourceLocation.tryParse(clean);
                    Item item = rl != null ? ForgeRegistries.ITEMS.getValue(rl) : null;
                    if (item != null && item != Items.AIR) {
                        kit.add(makeTestStack(item, 1));
                    }
                }
            }
        } else if (malus.category == MalusCategory.POTION) {
            if (p.contains("MINING_FATIGUE")) {
                kit.add(makeTestStack(Items.IRON_PICKAXE, 1));
            }
        } else if (malus.category == MalusCategory.INVENTORY_LOSS) {
            kit.add(makeTestStack(Items.DIRT, 4));
            kit.add(makeTestStack(Items.COBBLESTONE, 4));
        }
        return kit;
    }

    private static ItemStack makeTestStack(Item item, int count) {
        ItemStack stack = new ItemStack(item, count);
        CompoundNBT tag = stack.getOrCreateTag();
        tag.putBoolean(TEST_ITEM_TAG, true);
        stack.setHoverName(new StringTextComponent(TextFormatting.AQUA + "[TEST] ")
                .append(new TranslationTextComponent(item.getDescriptionId()).withStyle(TextFormatting.WHITE)));
        return stack;
    }

    public static boolean isTestItemStack(ItemStack stack) {
        return isTestItem(stack);
    }

    private static boolean isTestItem(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.hasTag()
                && stack.getTag() != null && stack.getTag().getBoolean(TEST_ITEM_TAG);
    }

    private void advanceToNext(MinecraftServer server) {
        clearAllTestItems(server);
        currentIndex++;
        if (currentIndex >= queue.size()) {
            finishAndPrintReport(server, false);
            return;
        }

        MalusDefinition malus = queue.get(currentIndex);
        this.ticksUntilNext = this.delayTicks;

        // Pour INVENTORY_LOSS, on donne les items de test AVANT d'appliquer le malus pour voir la suppression
        String givenKit = "";
        if (malus.category == MalusCategory.INVENTORY_LOSS) {
            givenKit = giveTestKitForMalus(server, malus);
            BingoGameManager.get().applySpecificMalusForTest(server, malus);
        } else {
            BingoGameManager.get().applySpecificMalusForTest(server, malus);
            givenKit = giveTestKitForMalus(server, malus);
        }

        String delayHint = (delayTicks <= 0 || paused)
                ? "Mode manuel (en attente de votre clic)"
                : ("Auto dans " + (delayTicks / 20) + "s — ou cliquez :");

        String kitLine = givenKit.isEmpty()
                ? ""
                : (TextFormatting.AQUA + "🎒 Prêté pour tester : " + TextFormatting.WHITE + givenKit
                        + TextFormatting.DARK_GRAY + " (retiré au suivant)\n");

        IFormattableTextComponent header = new StringTextComponent(
                TextFormatting.GOLD + "─── TEST MALUS [" + (currentIndex + 1) + "/" + queue.size() + "] ───\n"
                        + TextFormatting.RED + "☠ " + TextFormatting.WHITE + malus.name
                        + TextFormatting.GRAY + " [" + malus.category.getShortLabel() + " | " + malus.getDurationBadge() + "]"
                        + TextFormatting.DARK_GRAY + " (" + malus.id + ")\n"
                        + TextFormatting.GRAY + "ℹ " + (malus.description.isEmpty() ? malus.param : malus.description) + "\n"
                        + kitLine
                        + TextFormatting.DARK_GRAY + delayHint + "\n"
        );
        header.append(makeClickableControls());
        broadcast(server, header);
    }

    private IFormattableTextComponent makeClickableControls() {
        IFormattableTextComponent bar = new StringTextComponent("");
        bar.append(makeButton("[✔ BON]", TextFormatting.GREEN, "/bingo testmalus vote ok",
                "Cliquer pour valider ce malus et passer au suivant"));
        bar.append(new StringTextComponent("  "));
        bar.append(makeButton("[✖ BUG]", TextFormatting.RED, "/bingo testmalus vote fail",
                "Cliquer pour signaler un problème sur ce malus et passer au suivant"));
        bar.append(new StringTextComponent("  "));
        bar.append(makeButton(paused ? "[▶ REPRENDRE]" : "[⏸ PAUSE]", TextFormatting.GOLD, "/bingo testmalus pause",
                "Mettre en pause ou reprendre le passage automatique"));
        bar.append(new StringTextComponent("  "));
        bar.append(makeButton("[⏭ SUIVANT]", TextFormatting.YELLOW, "/bingo testmalus next",
                "Passer directement au malus suivant sans noter"));
        bar.append(new StringTextComponent("  "));
        bar.append(makeButton("[⏹ STOP]", TextFormatting.DARK_RED, "/bingo testmalus stop",
                "Arrêter la session de test et afficher le bilan"));
        return bar;
    }

    private IFormattableTextComponent makeButton(String label, TextFormatting color, String command, String hoverText) {
        Style style = Style.EMPTY
                .withColor(color)
                .withBold(Boolean.TRUE)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new StringTextComponent(hoverText)));
        return new StringTextComponent(label).setStyle(style);
    }

    private void finishAndPrintReport(MinecraftServer server, boolean stoppedEarly) {
        active = false;
        paused = false;
        ticksUntilNext = 0;

        clearAllTestItems(server);
        BingoGameManager.get().stopTestQuietly(server);

        StringBuilder sb = new StringBuilder();
        sb.append(TextFormatting.GOLD).append("══════════════════════════════════════\n");
        sb.append(TextFormatting.YELLOW)
                .append(stoppedEarly ? "⏹ FIN DU TEST AUTO (ARRÊTÉ)\n" : "★ BILAN COMPLET DES MALUS TESTÉS ★\n");
        sb.append(TextFormatting.GREEN).append("  ✔ Validés (BON) : ").append(passedList.size()).append("\n");
        sb.append(TextFormatting.RED).append("  ✖ Signalés (BUG) : ").append(failedList.size()).append("\n");
        sb.append(TextFormatting.GRAY).append("  • Non notés / passés : ").append(skippedList.size()).append("\n");

        if (!failedList.isEmpty()) {
            sb.append(TextFormatting.RED).append("\nListe des malus à corriger :\n");
            for (MalusDefinition m : failedList) {
                sb.append(TextFormatting.RED).append("  - ").append(TextFormatting.WHITE).append(m.name)
                        .append(TextFormatting.DARK_GRAY).append(" (id=").append(m.id).append(", ")
                        .append(m.category.getShortLabel()).append(")\n");
            }
        } else if (!passedList.isEmpty()) {
            sb.append(TextFormatting.GREEN).append("\nAucun bug signalé sur les malus validés !\n");
        }
        sb.append(TextFormatting.GOLD).append("══════════════════════════════════════");

        broadcast(server, new StringTextComponent(sb.toString()));
    }

    private void broadcast(MinecraftServer server, IFormattableTextComponent msg) {
        if (server != null && server.getPlayerList() != null) {
            server.getPlayerList().broadcastMessage(msg, ChatType.SYSTEM, Util.NIL_UUID);
        }
    }
}
