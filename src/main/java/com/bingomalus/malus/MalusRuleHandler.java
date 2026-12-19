package com.bingomalus.malus;

import com.bingomalus.network.TriggerMalusPacket;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.attributes.ModifiableAttributeInstance;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.container.WorkbenchContainer;
import net.minecraft.item.Food;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTier;
import net.minecraft.item.Items;
import net.minecraft.item.PickaxeItem;
import net.minecraft.item.SwordItem;
import net.minecraft.item.TieredItem;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Gère les malus de type RULE (contraintes de gameplay actives pendant toute la manche) :
 *  - NO_IRON_PICKAXE   : Interdiction d'utiliser une pioche en fer
 *  - NO_WOOD_TOOLS     : Interdiction d'utiliser des outils/armes en bois
 *  - NO_STONE_TOOLS    : Interdiction d'utiliser des outils/armes en pierre
 *  - NO_IRON_TOOLS     : Interdiction d'utiliser des outils/armes en fer
 *  - NO_PICKAXE        : Interdiction d'utiliser n'importe quelle pioche
 *  - NO_SWORD          : Interdiction d'utiliser une épée (hache/arc/poing uniquement)
 *  - NO_TORCHES        : Interdiction d'utiliser torches et lanternes
 *  - NO_CRAFTING_TABLE : Interdiction d'ouvrir une table de craft (2x2 uniquement)
 *  - HOTBAR_ONLY       : Inventaire limité aux 9 slots de la hotbar (le reste tombe au sol)
 *  - VEGETARIAN        : Interdiction de manger de la viande ou du poisson
 *  - DOUBLE_DAMAGE     : Tous les dégâts reçus sont doublés (×2)
 *  - NO_JUMP           : Interdiction de sauter
 *  - NO_SPRINT         : Interdiction de courir (sprint)
 *  - FORCE_SNEAK       : Obligation de rester accroupi toute la manche
 *  - NO_ARMOR          : Interdiction de porter de l'armure
 *  - LOW_HEALTH        : 3 cœurs maximum (6 PV)
 *  - ONE_HEART         : 1 cœur maximum (2 PV)
 *  - FLOOR_IS_LAVA     : Marcher sur herbe/terre inflige des dégâts de feu
 *  - WATER_DAMAGE      : L'eau et la pluie infligent des dégâts
 *  - CLUMSY_HANDS      : Subir des dégâts fait lâcher l'objet en main
 *  - FORBID_ITEM:<id1>,<id2>... : Interdit n'importe quel item ou outil personnalisé
 */
public final class MalusRuleHandler {
    private static final UUID HEALTH_MODIFIER_UUID = UUID.fromString("b1760a10-5c4d-4f9e-9a1b-8c7d6e5f4a3b");
    private static final Map<UUID, Long> LAST_WARNING_TICK = new HashMap<UUID, Long>();
    private static final Map<String, Set<String>> FORBID_CACHE = new HashMap<String, Set<String>>();

    private MalusRuleHandler() {
    }

    public static void clearWarningCache() {
        LAST_WARNING_TICK.clear();
    }

    public static int getClientSabotageCode(String rawParam) {
        String p = normalizeRule(rawParam);
        if ("NO_JUMP".equals(p)) {
            return TriggerMalusPacket.SABOTAGE_NO_JUMP;
        }
        if ("NO_SPRINT".equals(p)) {
            return TriggerMalusPacket.SABOTAGE_NO_SPRINT;
        }
        if ("FORCE_SNEAK".equals(p)) {
            return TriggerMalusPacket.SABOTAGE_FORCE_SNEAK;
        }
        return TriggerMalusPacket.SABOTAGE_NONE;
    }

    public static String getRuleDetailText(String rawParam) {
        String p = normalizeRule(rawParam);
        if ("NO_IRON_PICKAXE".equals(p)) {
            return "Impossible d'utiliser une pioche en fer pendant toute la manche !";
        }
        if ("NO_WOOD_TOOLS".equals(p)) {
            return "Impossible d'utiliser des outils en bois pendant toute la manche !";
        }
        if ("NO_STONE_TOOLS".equals(p)) {
            return "Impossible d'utiliser des outils en pierre pendant toute la manche !";
        }
        if ("NO_IRON_TOOLS".equals(p)) {
            return "Impossible d'utiliser des outils/armes en fer pendant toute la manche !";
        }
        if ("NO_PICKAXE".equals(p)) {
            return "Aucune pioche utilisable pendant toute la manche !";
        }
        if ("NO_SWORD".equals(p)) {
            return "Épées interdites ! Battez-vous à la hache, à l'arc ou à main nue !";
        }
        if ("NO_TORCHES".equals(p)) {
            return "Impossible de poser des torches ou lanternes pendant toute la manche !";
        }
        if ("NO_CRAFTING_TABLE".equals(p)) {
            return "Table de craft bloquée ! Utilisez uniquement votre inventaire 2×2.";
        }
        if ("HOTBAR_ONLY".equals(p)) {
            return "Seuls les 9 slots de votre hotbar sont utilisables !";
        }
        if ("VEGETARIAN".equals(p)) {
            return "Végétarien strict : impossible de manger de la viande ou du poisson !";
        }
        if ("DOUBLE_DAMAGE".equals(p)) {
            return "Tous les dégâts que vous subissez sont doublés (×2) !";
        }
        if ("NO_JUMP".equals(p)) {
            return "Interdiction de sauter pendant toute la manche !";
        }
        if ("NO_SPRINT".equals(p)) {
            return "Interdiction de courir pendant toute la manche !";
        }
        if ("FORCE_SNEAK".equals(p)) {
            return "Vous êtes forcé de rester accroupi toute la manche !";
        }
        if ("NO_ARMOR".equals(p)) {
            return "Impossible de porter de l'armure pendant toute la manche !";
        }
        if ("LOW_HEALTH".equals(p)) {
            return "Vie maximale réduite à 3 cœurs pendant toute la manche !";
        }
        if ("ONE_HEART".equals(p)) {
            return "Vie maximale réduite à 1 seul cœur pendant toute la manche !";
        }
        if ("FLOOR_IS_LAVA".equals(p)) {
            return "L'herbe et la terre vous brûlent pendant toute la manche !";
        }
        if ("WATER_DAMAGE".equals(p)) {
            return "L'eau et la pluie vous blessent pendant toute la manche !";
        }
        if ("CLUMSY_HANDS".equals(p)) {
            return "Chaque dégât subi vous fait lâcher votre objet en main !";
        }
        if (p.startsWith("FORBID_ITEM:")) {
            return "Item(s) interdit(s) toute la manche : " + rawParam.substring(rawParam.indexOf(':') + 1).trim();
        }
        return "Contrainte active pendant toute la manche !";
    }

    public static void applyStartEffects(ServerPlayerEntity player, String rawParam) {
        String p = normalizeRule(rawParam);
        clearHealthModifier(player);
        if ("LOW_HEALTH".equals(p)) {
            applyMaxHealthCap(player, 6.0D);
        } else if ("ONE_HEART".equals(p)) {
            applyMaxHealthCap(player, 2.0D);
        } else if ("NO_ARMOR".equals(p)) {
            stripArmor(player, 0L);
        } else if ("HOTBAR_ONLY".equals(p)) {
            enforceHotbarOnly(player, 0L);
        } else if ("NO_CRAFTING_TABLE".equals(p)) {
            if (player.containerMenu instanceof WorkbenchContainer) {
                player.closeContainer();
            }
        } else if ("NO_SPRINT".equals(p)) {
            player.setSprinting(false);
        }
    }

    public static void clearPlayerState(ServerPlayerEntity player) {
        clearHealthModifier(player);
    }

    public static void tickPlayer(ServerPlayerEntity player, String rawParam, long serverTick) {
        if (player == null || !player.isAlive() || player.isSpectator() || player.isCreative()) {
            return;
        }
        String p = normalizeRule(rawParam);

        if ("NO_SPRINT".equals(p)) {
            if (player.isSprinting()) {
                player.setSprinting(false);
            }
            return;
        }

        if ("LOW_HEALTH".equals(p) && serverTick % 20 == 0) {
            applyMaxHealthCap(player, 6.0D);
            return;
        }
        if ("ONE_HEART".equals(p) && serverTick % 20 == 0) {
            applyMaxHealthCap(player, 2.0D);
            return;
        }

        if ("NO_ARMOR".equals(p) && serverTick % 10 == 0) {
            stripArmor(player, serverTick);
            return;
        }

        if ("HOTBAR_ONLY".equals(p) && serverTick % 10 == 0) {
            enforceHotbarOnly(player, serverTick);
            return;
        }

        if ("FLOOR_IS_LAVA".equals(p) && serverTick % 20 == 0) {
            if (player.isOnGround()) {
                BlockPos below = new BlockPos(player.getX(), player.getY() - 0.2D, player.getZ());
                if (player.getLevel().isLoaded(below)) {
                    BlockState state = player.getLevel().getBlockState(below);
                    if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)) {
                        player.hurt(DamageSource.ON_FIRE, 1.0F);
                        sendThrottledWarning(player, "L'herbe et la terre sont de la lave !", serverTick);
                    }
                }
            }
            return;
        }

        if ("WATER_DAMAGE".equals(p) && serverTick % 20 == 0) {
            if (player.isInWaterOrRain()) {
                player.hurt(DamageSource.DROWN, 1.0F);
                sendThrottledWarning(player, "Vous êtes allergique à l'eau !", serverTick);
            }
        }
    }

    public static boolean isItemForbidden(ItemStack stack, String rawParam) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        String p = normalizeRule(rawParam);
        Item item = stack.getItem();

        if ("NO_IRON_PICKAXE".equals(p)) {
            return item == Items.IRON_PICKAXE;
        }
        if ("NO_WOOD_TOOLS".equals(p)) {
            return item instanceof TieredItem && ((TieredItem) item).getTier() == ItemTier.WOOD;
        }
        if ("NO_STONE_TOOLS".equals(p)) {
            return item instanceof TieredItem && ((TieredItem) item).getTier() == ItemTier.STONE;
        }
        if ("NO_IRON_TOOLS".equals(p)) {
            return item instanceof TieredItem && ((TieredItem) item).getTier() == ItemTier.IRON;
        }
        if ("NO_PICKAXE".equals(p)) {
            return item instanceof PickaxeItem;
        }
        if ("NO_SWORD".equals(p)) {
            return item instanceof SwordItem;
        }
        if ("NO_TORCHES".equals(p)) {
            return item == Items.TORCH || item == Items.SOUL_TORCH || item == Items.LANTERN || item == Items.SOUL_LANTERN;
        }
        if ("VEGETARIAN".equals(p)) {
            Food food = item.getFoodProperties();
            if (food != null && food.isMeat()) {
                return true;
            }
            return item == Items.COD || item == Items.COOKED_COD
                    || item == Items.SALMON || item == Items.COOKED_SALMON
                    || item == Items.TROPICAL_FISH || item == Items.PUFFERFISH
                    || item == Items.RABBIT_STEW;
        }
        if (p.startsWith("FORBID_ITEM:")) {
            ResourceLocation rl = item.getRegistryName();
            if (rl == null) {
                return false;
            }
            Set<String> forbidden = getCachedForbiddenIds(rawParam);
            return forbidden.contains(rl.toString().toLowerCase());
        }
        return false;
    }

    private static Set<String> getCachedForbiddenIds(String rawParam) {
        Set<String> cached = FORBID_CACHE.get(rawParam);
        if (cached != null) {
            return cached;
        }
        Set<String> set = new HashSet<String>();
        int colon = rawParam.indexOf(':');
        if (colon >= 0) {
            String[] entries = rawParam.substring(colon + 1).split(",");
            for (String entry : entries) {
                String clean = entry.trim().toLowerCase();
                if (clean.isEmpty()) {
                    continue;
                }
                if (!clean.contains(":")) {
                    clean = "minecraft:" + clean;
                }
                set.add(clean);
            }
        }
        if (FORBID_CACHE.size() > 64) {
            FORBID_CACHE.clear();
        }
        FORBID_CACHE.put(rawParam, set);
        return set;
    }

    public static boolean isCraftingTableForbidden(BlockState state, String rawParam) {
        if (state == null) {
            return false;
        }
        return "NO_CRAFTING_TABLE".equals(normalizeRule(rawParam)) && state.is(Blocks.CRAFTING_TABLE);
    }

    public static float getDamageMultiplier(String rawParam) {
        return "DOUBLE_DAMAGE".equals(normalizeRule(rawParam)) ? 2.0F : 1.0F;
    }

    public static void onPlayerHurt(ServerPlayerEntity player, String rawParam, long serverTick) {
        if (player == null || !player.isAlive() || player.isCreative() || player.isSpectator()) {
            return;
        }
        if ("CLUMSY_HANDS".equals(normalizeRule(rawParam))) {
            ItemStack held = player.getMainHandItem();
            if (!held.isEmpty()) {
                ItemStack toDrop = held.copy();
                player.inventory.setItem(player.inventory.selected, ItemStack.EMPTY);
                player.inventory.setChanged();
                player.inventoryMenu.broadcastChanges();
                player.drop(toDrop, true);
                sendThrottledWarning(player, "Mains glissantes ! Vous avez lâché " + toDrop.getHoverName().getString() + " !", serverTick);
            }
        }
    }

    public static void notifyBlockedAction(ServerPlayerEntity player, String reason, long serverTick) {
        sendThrottledWarning(player, reason, serverTick);
    }

    private static void enforceHotbarOnly(ServerPlayerEntity player, long serverTick) {
        boolean droppedAny = false;
        for (int i = 9; i < player.inventory.items.size(); i++) {
            ItemStack stack = player.inventory.items.get(i);
            if (!stack.isEmpty()) {
                ItemStack copy = stack.copy();
                player.inventory.items.set(i, ItemStack.EMPTY);
                // Essaye d'abord de le déplacer dans un slot libre de la hotbar (0..8)
                boolean moved = false;
                for (int h = 0; h < 9; h++) {
                    if (player.inventory.items.get(h).isEmpty()) {
                        player.inventory.items.set(h, copy);
                        moved = true;
                        break;
                    }
                }
                if (!moved) {
                    ItemEntity dropped = player.drop(copy, true);
                    if (dropped != null) {
                        dropped.setPickUpDelay(60);
                    }
                    droppedAny = true;
                }
            }
        }
        if (droppedAny) {
            player.inventory.setChanged();
            player.inventoryMenu.broadcastChanges();
            sendThrottledWarning(player, "Hotbar uniquement (9 slots max) !", serverTick);
        }
    }

    private static void stripArmor(ServerPlayerEntity player, long serverTick) {
        boolean strippedAny = false;
        for (int i = 0; i < player.inventory.armor.size(); i++) {
            ItemStack armor = player.inventory.armor.get(i);
            if (!armor.isEmpty()) {
                ItemStack copy = armor.copy();
                player.inventory.armor.set(i, ItemStack.EMPTY);
                if (!player.inventory.add(copy)) {
                    player.drop(copy, false);
                }
                strippedAny = true;
            }
        }
        if (strippedAny) {
            player.inventory.setChanged();
            player.inventoryMenu.broadcastChanges();
            player.playNotifySound(SoundEvents.ITEM_BREAK, SoundCategory.PLAYERS, 0.7F, 1.2F);
            sendThrottledWarning(player, "Armure interdite pendant toute la manche !", serverTick);
        }
    }

    private static void applyMaxHealthCap(ServerPlayerEntity player, double targetMaxHealth) {
        ModifiableAttributeInstance attr = player.getAttribute(Attributes.MAX_HEALTH);
        if (attr == null) {
            return;
        }
        double delta = targetMaxHealth - 20.0D;
        AttributeModifier existing = attr.getModifier(HEALTH_MODIFIER_UUID);
        if (existing == null || Math.abs(existing.getAmount() - delta) > 0.01D) {
            if (existing != null) {
                attr.removeModifier(HEALTH_MODIFIER_UUID);
            }
            attr.addTransientModifier(new AttributeModifier(
                    HEALTH_MODIFIER_UUID,
                    "bingomalus_health_cap",
                    delta,
                    AttributeModifier.Operation.ADDITION
            ));
        }
        if (player.getHealth() > (float) targetMaxHealth) {
            player.setHealth((float) targetMaxHealth);
        }
    }

    private static void clearHealthModifier(ServerPlayerEntity player) {
        if (player == null) {
            return;
        }
        ModifiableAttributeInstance attr = player.getAttribute(Attributes.MAX_HEALTH);
        if (attr != null) {
            AttributeModifier existing = attr.getModifier(HEALTH_MODIFIER_UUID);
            if (existing != null) {
                double restored = Math.max(0.0D, -existing.getAmount());
                attr.removeModifier(HEALTH_MODIFIER_UUID);
                if (player.isAlive() && restored > 0.0D) {
                    player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + (float) restored));
                }
            }
        }
    }

    public static void notifyBlockedAction(ServerPlayerEntity player, ITextComponent reason, long serverTick) {
        if (player == null) {
            return;
        }
        Long last = LAST_WARNING_TICK.get(player.getUUID());
        if (last != null && serverTick > 0L && (serverTick - last) < 20L) {
            return;
        }
        LAST_WARNING_TICK.put(player.getUUID(), serverTick);
        player.displayClientMessage(
                new StringTextComponent(TextFormatting.RED + "✖ [Malus] ").append(reason.copy().withStyle(TextFormatting.WHITE)),
                true
        );
    }

    private static void sendThrottledWarning(ServerPlayerEntity player, String msg, long serverTick) {
        Long last = LAST_WARNING_TICK.get(player.getUUID());
        if (last != null && serverTick > 0L && (serverTick - last) < 20L) {
            return;
        }
        LAST_WARNING_TICK.put(player.getUUID(), serverTick);
        player.displayClientMessage(
                new StringTextComponent(TextFormatting.RED + "✖ [Malus] " + TextFormatting.WHITE + msg),
                true
        );
    }

    private static String normalizeRule(String rawParam) {
        return rawParam == null ? "" : rawParam.trim().toUpperCase();
    }
}
