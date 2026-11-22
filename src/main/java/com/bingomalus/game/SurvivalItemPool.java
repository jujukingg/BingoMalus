package com.bingomalus.game;

import com.bingomalus.model.ChallengeDefinition;
import com.bingomalus.model.ChallengeType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Pool d'items survie équilibré et amusant (Overworld / début-milieu de partie).
 * Exclut les objets créatifs, de l'End, de boss, de biomes ultra-rares ou trop longs à obtenir,
 * pour que chaque manche reste fun, dynamique et réalisable.
 */
public class SurvivalItemPool {

    private static final List<String> FAIR_SURVIVAL_ITEM_IDS = Arrays.asList(
            // Minerais, lingots & ressources de base
            "minecraft:coal",
            "minecraft:charcoal",
            "minecraft:iron_ingot",
            "minecraft:gold_ingot",
            "minecraft:diamond",
            "minecraft:lapis_lazuli",
            "minecraft:redstone",
            "minecraft:flint",
            "minecraft:clay_ball",
            "minecraft:brick",
            "minecraft:obsidian",
            "minecraft:coal_block",
            "minecraft:iron_block",
            "minecraft:gold_block",
            "minecraft:redstone_block",
            "minecraft:lapis_block",

            // Outils, armes & utilitaires
            "minecraft:iron_pickaxe",
            "minecraft:iron_sword",
            "minecraft:iron_axe",
            "minecraft:iron_shovel",
            "minecraft:iron_hoe",
            "minecraft:golden_sword",
            "minecraft:golden_pickaxe",
            "minecraft:bow",
            "minecraft:crossbow",
            "minecraft:arrow",
            "minecraft:shield",
            "minecraft:fishing_rod",
            "minecraft:flint_and_steel",
            "minecraft:shears",
            "minecraft:bucket",
            "minecraft:water_bucket",
            "minecraft:lava_bucket",
            "minecraft:milk_bucket",
            "minecraft:compass",
            "minecraft:clock",
            "minecraft:oak_boat",

            // Armures accessibles
            "minecraft:leather_helmet",
            "minecraft:leather_chestplate",
            "minecraft:leather_boots",
            "minecraft:iron_helmet",
            "minecraft:iron_chestplate",
            "minecraft:iron_leggings",
            "minecraft:iron_boots",
            "minecraft:golden_helmet",
            "minecraft:golden_boots",

            // Blocs craftables & redstone fun
            "minecraft:furnace",
            "minecraft:blast_furnace",
            "minecraft:smoker",
            "minecraft:stonecutter",
            "minecraft:smithing_table",
            "minecraft:fletching_table",
            "minecraft:cartography_table",
            "minecraft:grindstone",
            "minecraft:loom",
            "minecraft:barrel",
            "minecraft:composter",
            "minecraft:campfire",
            "minecraft:lantern",
            "minecraft:torch",
            "minecraft:redstone_torch",
            "minecraft:repeater",
            "minecraft:piston",
            "minecraft:dispenser",
            "minecraft:dropper",
            "minecraft:hopper",
            "minecraft:lever",
            "minecraft:tripwire_hook",
            "minecraft:rail",
            "minecraft:minecart",
            "minecraft:tnt",
            "minecraft:target",
            "minecraft:anvil",
            "minecraft:cauldron",
            "minecraft:bookshelf",
            "minecraft:glass",
            "minecraft:glass_pane",
            "minecraft:flower_pot",
            "minecraft:painting",
            "minecraft:item_frame",
            "minecraft:armor_stand",
            "minecraft:white_bed",
            "minecraft:red_bed",
            "minecraft:yellow_bed",
            "minecraft:ladder",
            "minecraft:hay_block",
            "minecraft:bricks",
            "minecraft:stone_bricks",
            "minecraft:chiseled_stone_bricks",
            "minecraft:polished_granite",
            "minecraft:polished_diorite",
            "minecraft:polished_andesite",

            // Nourriture, loots de mobs communs & divers
            "minecraft:bread",
            "minecraft:apple",
            "minecraft:golden_apple",
            "minecraft:golden_carrot",
            "minecraft:cooked_beef",
            "minecraft:cooked_porkchop",
            "minecraft:cooked_chicken",
            "minecraft:cooked_mutton",
            "minecraft:cooked_cod",
            "minecraft:cooked_salmon",
            "minecraft:baked_potato",
            "minecraft:mushroom_stew",
            "minecraft:cake",
            "minecraft:pumpkin_pie",
            "minecraft:sugar",
            "minecraft:egg",
            "minecraft:wheat",
            "minecraft:leather",
            "minecraft:feather",
            "minecraft:string",
            "minecraft:bone",
            "minecraft:bone_meal",
            "minecraft:bone_block",
            "minecraft:gunpowder",
            "minecraft:spider_eye",
            "minecraft:ink_sac",
            "minecraft:paper",
            "minecraft:book",
            "minecraft:writable_book",
            "minecraft:red_dye",
            "minecraft:yellow_dye",
            "minecraft:white_wool",
            "minecraft:red_wool",
            "minecraft:yellow_wool"
    );

    private static List<Item> cachedPool = null;

    public static List<Item> getPool() {
        if (cachedPool != null) {
            return cachedPool;
        }
        List<Item> pool = new ArrayList<Item>();
        for (String idStr : FAIR_SURVIVAL_ITEM_IDS) {
            ResourceLocation rl = ResourceLocation.tryParse(idStr);
            if (rl != null) {
                Item item = ForgeRegistries.ITEMS.getValue(rl);
                if (item != null && item != Items.AIR) {
                    pool.add(item);
                }
            }
        }
        if (pool.isEmpty()) {
            pool.add(Items.DIAMOND);
            pool.add(Items.IRON_INGOT);
            pool.add(Items.GOLD_INGOT);
        }
        cachedPool = pool;
        return cachedPool;
    }

    public static ChallengeDefinition pickRandomSurvivalChallenge(Random random) {
        List<Item> pool = getPool();
        Item chosen = pool.get(random.nextInt(pool.size()));
        ResourceLocation rl = chosen.getRegistryName();
        String idStr = rl != null ? rl.toString() : "minecraft:diamond";
        String displayName = new ItemStack(chosen).getHoverName().getString();
        return new ChallengeDefinition(
                "surv_" + (rl != null ? rl.getPath() : "item"),
                displayName,
                ChallengeType.ITEM,
                idStr,
                1,
                idStr,
                true,
                false,
                10
        );
    }
}
