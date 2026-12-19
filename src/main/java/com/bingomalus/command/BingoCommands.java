package com.bingomalus.command;

import com.bingomalus.config.BingoConfigManager;
import com.bingomalus.game.BingoGameManager;
import com.bingomalus.game.MalusTestRunner;
import com.bingomalus.model.ChallengeDefinition;
import com.bingomalus.model.ChallengeType;
import com.bingomalus.model.MalusCategory;
import com.bingomalus.model.MalusDefinition;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.block.Block;
import net.minecraft.command.CommandSource;
import net.minecraft.command.Commands;
import net.minecraft.command.ISuggestionProvider;
import net.minecraft.command.arguments.ResourceLocationArgument;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Item;
import net.minecraft.potion.Effect;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Commandes OP (/bingo) avec pré-autocomplétion contextuelle Brigadier & info-bulles françaises :
 *  - /bingo [help]
 *  - /bingo start | spin | skip | stop | reload
 *  - /bingo config <duree_secondes> <score_victoire>
 *  - /bingo defi add <ITEM|KILL|MINE|EAT> <target_id> <count> [titre...]
 *  - /bingo defi list | toggle <id> | remove <id> | survival <on|off>
 *  - /bingo malus add <RULE|POTION|SABOTAGE|DROP|AMBUSH|TRAP|COMMAND> <duree_sec> <nom> <param_ou_commande...>
 *  - /bingo malus list | toggle <id> | remove <id>
 */
public class BingoCommands {

    // ─── Suggestions Défis ───
    private static final SuggestionProvider<CommandSource> SUGGEST_CHALLENGE_TYPES = (ctx, builder) -> {
        suggestWithTooltip(builder, "ITEM", "Avoir un item dans l'inventaire");
        suggestWithTooltip(builder, "KILL", "Tuer un mob spécifique");
        suggestWithTooltip(builder, "MINE", "Miner un type de bloc");
        suggestWithTooltip(builder, "EAT", "Manger un aliment");
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSource> SUGGEST_CHALLENGE_TARGETS = (ctx, builder) -> {
        String rawType = safeGetString(ctx, "type");
        ChallengeType type = ChallengeType.fromString(rawType);
        switch (type) {
            case KILL:
                return ISuggestionProvider.suggestResource(ForgeRegistries.ENTITIES.getKeys(), builder);
            case MINE:
                return ISuggestionProvider.suggestResource(ForgeRegistries.BLOCKS.getKeys(), builder);
            case EAT: {
                List<ResourceLocation> foods = new ArrayList<ResourceLocation>();
                for (Item item : ForgeRegistries.ITEMS.getValues()) {
                    if (item.isEdible() && item.getRegistryName() != null) {
                        foods.add(item.getRegistryName());
                    }
                }
                return ISuggestionProvider.suggestResource(foods, builder);
            }
            case ITEM:
            default:
                return ISuggestionProvider.suggestResource(ForgeRegistries.ITEMS.getKeys(), builder);
        }
    };

    private static final SuggestionProvider<CommandSource> SUGGEST_CHALLENGE_COUNTS = (ctx, builder) -> {
        suggestWithTooltip(builder, "1", "1 unité");
        suggestWithTooltip(builder, "2", "2 unités");
        suggestWithTooltip(builder, "4", "4 unités");
        suggestWithTooltip(builder, "8", "8 unités");
        suggestWithTooltip(builder, "16", "16 unités");
        suggestWithTooltip(builder, "32", "32 unités");
        suggestWithTooltip(builder, "64", "1 stack complet");
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSource> SUGGEST_CHALLENGE_TITLE = (ctx, builder) -> {
        String rawType = safeGetString(ctx, "type");
        ChallengeType type = ChallengeType.fromString(rawType);
        ResourceLocation targetRl = safeGetResourceLocation(ctx, "target_id");
        int count = safeGetInt(ctx, "count", 1);
        String autoTitle = buildAutoChallengeTitle(type, targetRl, count);
        suggestWithTooltip(builder, autoTitle, "Titre généré automatiquement");
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSource> SUGGEST_CHALLENGE_IDS = (ctx, builder) -> {
        for (ChallengeDefinition d : BingoConfigManager.get().getAllChallenges()) {
            String tip = (d.enabled ? "[ON] " : "[OFF] ") + d.title + " (" + d.type.getShortLabel() + ")";
            suggestWithTooltip(builder, d.id, tip);
        }
        return builder.buildFuture();
    };

    // ─── Suggestions Malus ───
    private static final SuggestionProvider<CommandSource> SUGGEST_MALUS_CATEGORIES = (ctx, builder) -> {
        suggestWithTooltip(builder, "RULE", "Contrainte toute la manche (pas de pioche fer, sans saut, 3 cœurs...)");
        suggestWithTooltip(builder, "POTION", "Effet de potion (0 = toute la manche)");
        suggestWithTooltip(builder, "SABOTAGE", "Sabotage client (inversion G/D, écran flou/retourné)");
        suggestWithTooltip(builder, "DROP", "Supprime 1 ou plusieurs stacks aléatoires");
        suggestWithTooltip(builder, "AMBUSH", "Fait apparaître un mob hostile à 3 blocs");
        suggestWithTooltip(builder, "TRAP", "Chute d'enclume ou toiles temporaires");
        suggestWithTooltip(builder, "COMMAND", "Commande serveur libre ({player}, {x}, {y}, {z})");
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSource> SUGGEST_MALUS_DURATIONS = (ctx, builder) -> {
        MalusCategory cat = MalusCategory.fromString(safeGetString(ctx, "categorie"));
        if (cat.isContinuous()) {
            suggestWithTooltip(builder, "0", "Toute la durée de la manche (recommandé)");
            suggestWithTooltip(builder, "30", "30 secondes uniquement");
            suggestWithTooltip(builder, "60", "60 secondes uniquement");
            suggestWithTooltip(builder, "120", "2 minutes uniquement");
        } else if (cat == MalusCategory.TRAP) {
            suggestWithTooltip(builder, "12", "Durée des toiles d'araignée (12s)");
            suggestWithTooltip(builder, "20", "Durée des toiles (20s)");
            suggestWithTooltip(builder, "0", "Instantané (enclume)");
        } else {
            suggestWithTooltip(builder, "0", "Effet instantané");
        }
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSource> SUGGEST_MALUS_NAMES = (ctx, builder) -> {
        MalusCategory cat = MalusCategory.fromString(safeGetString(ctx, "categorie"));
        switch (cat) {
            case RULE:
                suggestWithTooltip(builder, "\"Pas de pioche en fer\"", "Interdit la pioche en fer");
                suggestWithTooltip(builder, "\"Pas d'outils en bois\"", "Interdit les outils en bois");
                suggestWithTooltip(builder, "\"Sans saut\"", "Bloque le saut toute la manche");
                suggestWithTooltip(builder, "\"Sans sprint\"", "Bloque la course toute la manche");
                suggestWithTooltip(builder, "\"3 Coeurs Max\"", "Réduit la vie à 3 cœurs");
                suggestWithTooltip(builder, "\"Sans table de craft\"", "Inventaire 2x2 uniquement");
                suggestWithTooltip(builder, "\"Herbe = Lave\"", "Marcher sur l'herbe brûle");
                break;
            case POTION:
                suggestWithTooltip(builder, "\"Nausee permanente\"", "Effet nausée toute la manche");
                suggestWithTooltip(builder, "\"Lenteur II\"", "Lenteur II toute la manche");
                suggestWithTooltip(builder, "\"Cecite\"", "Cécité toute la manche");
                suggestWithTooltip(builder, "\"Fatigue II\"", "Fatigue de minage II");
                break;
            case SABOTAGE:
                suggestWithTooltip(builder, "\"Inversion G/D\"", "Inverse gauche/droite");
                suggestWithTooltip(builder, "\"Ecran Retourne\"", "Retourne la caméra à 180°");
                suggestWithTooltip(builder, "\"Vision Floue\"", "Shader distorsion");
                break;
            case INVENTORY_LOSS:
                suggestWithTooltip(builder, "\"Perte 1 stack\"", "Supprime 1 stack aléatoire");
                suggestWithTooltip(builder, "\"Perte 2 stacks\"", "Supprime 2 stacks aléatoires");
                break;
            case AMBUSH:
                suggestWithTooltip(builder, "\"Creeper Charge\"", "Spawn Creeper chargé");
                suggestWithTooltip(builder, "\"Sorcieres\"", "Spawn Sorcière");
                suggestWithTooltip(builder, "\"Horde Zombies\"", "Spawn zombies");
                break;
            case TRAP:
                suggestWithTooltip(builder, "\"Pluie d'enclume\"", "Fait tomber une enclume");
                suggestWithTooltip(builder, "\"Prison de toiles\"", "Toiles temporaires");
                break;
            case COMMAND:
            default:
                suggestWithTooltip(builder, "\"Foudre\"", "Frappe d'éclair");
                suggestWithTooltip(builder, "\"Levitation\"", "Effet lévitation custom");
                suggestWithTooltip(builder, "\"Saut geant\"", "Téléporte en l'air");
                break;
        }
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSource> SUGGEST_MALUS_PARAMS = (ctx, builder) -> {
        MalusCategory cat = MalusCategory.fromString(safeGetString(ctx, "categorie"));
        switch (cat) {
            case RULE:
                suggestWithTooltip(builder, "NO_IRON_PICKAXE", "Interdit la pioche en fer toute la manche");
                suggestWithTooltip(builder, "NO_WOOD_TOOLS", "Interdit tous les outils/armes en bois");
                suggestWithTooltip(builder, "NO_STONE_TOOLS", "Interdit tous les outils/armes en pierre");
                suggestWithTooltip(builder, "NO_IRON_TOOLS", "Interdit tous les outils/armes en fer");
                suggestWithTooltip(builder, "NO_PICKAXE", "Interdit toutes les pioches");
                suggestWithTooltip(builder, "NO_SWORD", "Interdit les épées (hache/arc/poing)");
                suggestWithTooltip(builder, "NO_TORCHES", "Interdit les torches et lanternes");
                suggestWithTooltip(builder, "HOTBAR_ONLY", "Limite l'inventaire aux 9 slots de la hotbar");
                suggestWithTooltip(builder, "VEGETARIAN", "Interdit de manger viande et poisson");
                suggestWithTooltip(builder, "DOUBLE_DAMAGE", "Double tous les dégâts reçus (×2)");
                suggestWithTooltip(builder, "NO_CRAFTING_TABLE", "Interdit d'ouvrir une table de craft");
                suggestWithTooltip(builder, "NO_JUMP", "Interdiction de sauter toute la manche");
                suggestWithTooltip(builder, "NO_SPRINT", "Interdiction de courir toute la manche");
                suggestWithTooltip(builder, "FORCE_SNEAK", "Obligé de rester accroupi toute la manche");
                suggestWithTooltip(builder, "NO_ARMOR", "Interdiction de porter de l'armure");
                suggestWithTooltip(builder, "LOW_HEALTH", "3 cœurs maximum (6 PV) toute la manche");
                suggestWithTooltip(builder, "ONE_HEART", "1 cœur maximum (2 PV) — mode extrême");
                suggestWithTooltip(builder, "FLOOR_IS_LAVA", "Marcher sur herbe/terre inflige du feu");
                suggestWithTooltip(builder, "WATER_DAMAGE", "L'eau et la pluie blessent continuellement");
                suggestWithTooltip(builder, "CLUMSY_HANDS", "Subir des dégâts fait lâcher l'objet en main");
                suggestWithTooltip(builder, "FORBID_ITEM:minecraft:iron_pickaxe", "Interdit un ou plusieurs items (séparés par virgule)");
                suggestWithTooltip(builder, "FORBID_ITEM:minecraft:wooden_pickaxe,minecraft:iron_pickaxe", "Interdit pioche en bois ET en fer");
                suggestWithTooltip(builder, "FORBID_ITEM:minecraft:shield", "Interdit le bouclier");
                suggestWithTooltip(builder, "FORBID_ITEM:minecraft:water_bucket", "Interdit le seau d'eau");
                break;
            case POTION:
                suggestWithTooltip(builder, "RANDOM_HEAVY", "Aléatoire (Lenteur II, Nausée, Cécité ou Fatigue II)");
                suggestWithTooltip(builder, "minecraft:jump_boost:3,minecraft:slow_falling:0", "Gravité Lunaire (Saut IV + Chute lente)");
                suggestWithTooltip(builder, "minecraft:speed:9", "Turbo incontrôlable (Vitesse X)");
                suggestWithTooltip(builder, "minecraft:nausea:0", "Nausée I");
                suggestWithTooltip(builder, "minecraft:slowness:1", "Lenteur II");
                suggestWithTooltip(builder, "minecraft:blindness:0", "Cécité I");
                suggestWithTooltip(builder, "minecraft:mining_fatigue:0", "Fatigue de minage I");
                suggestWithTooltip(builder, "minecraft:mining_fatigue:1", "Fatigue de minage II");
                suggestWithTooltip(builder, "minecraft:weakness:1", "Faiblesse II");
                suggestWithTooltip(builder, "minecraft:hunger:1", "Faim constante II");
                suggestWithTooltip(builder, "minecraft:levitation:0", "Lévitation I");
                suggestWithTooltip(builder, "minecraft:poison:0", "Poison I");
                for (Effect eff : ForgeRegistries.POTIONS.getValues()) {
                    if (eff.getRegistryName() != null) {
                        suggestWithTooltip(builder, eff.getRegistryName().toString() + ":0",
                                new TranslationTextComponent(eff.getDescriptionId()).getString() + " (niveau 1)");
                    }
                }
                break;
            case SABOTAGE:
                suggestWithTooltip(builder, "INVERT_CONTROLS", "Inverse les touches gauche/droite");
                suggestWithTooltip(builder, "SHADER_WOBBLE", "Vision floue/ondulée");
                suggestWithTooltip(builder, "SHADER_FLIP", "Caméra retournée à 180°");
                suggestWithTooltip(builder, "RANDOM_SHADER", "Aléatoire entre Flou et Retourné 180°");
                break;
            case INVENTORY_LOSS:
                suggestWithTooltip(builder, "1", "Supprime 1 stack aléatoire");
                suggestWithTooltip(builder, "2", "Supprime 2 stacks aléatoires");
                suggestWithTooltip(builder, "3", "Supprime 3 stacks aléatoires");
                break;
            case AMBUSH:
                suggestWithTooltip(builder, "RANDOM_AMBUSH", "Aléatoire (Creeper chargé, Sorcière ou 2 Squelettes)");
                suggestWithTooltip(builder, "CHARGED_CREEPER", "Fait apparaître un Creeper chargé");
                suggestWithTooltip(builder, "WITCH", "Fait apparaître une Sorcière");
                suggestWithTooltip(builder, "SKELETON_DUO", "Fait apparaître 2 Squelettes");
                suggestWithTooltip(builder, "minecraft:zombie:3", "Fait apparaître 3 Zombies");
                suggestWithTooltip(builder, "minecraft:blaze:2", "Fait apparaître 2 Blazes");
                suggestWithTooltip(builder, "minecraft:phantom:2", "Fait apparaître 2 Phantoms");
                break;
            case TRAP:
                suggestWithTooltip(builder, "RANDOM_TRAP", "Aléatoire (Enclume ou Toiles)");
                suggestWithTooltip(builder, "ANVIL", "Fait tomber une enclume au-dessus du joueur");
                suggestWithTooltip(builder, "COBWEB", "Piège dans des toiles d'araignée temporaires");
                break;
            case COMMAND:
            default:
                suggestWithTooltip(builder, "effect give {player} minecraft:levitation 10 1", "Donne Lévitation II (10s)");
                suggestWithTooltip(builder, "summon minecraft:lightning_bolt {x} {y} {z}", "Foudroie la position du joueur");
                suggestWithTooltip(builder, "clear {player} minecraft:iron_pickaxe", "Retire les pioches en fer");
                suggestWithTooltip(builder, "tp {player} ~ ~12 ~", "Projette le joueur 12 blocs en l'air");
                break;
        }
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSource> SUGGEST_MALUS_IDS = (ctx, builder) -> {
        for (MalusDefinition m : BingoConfigManager.get().getAllMaluses()) {
            String tip = (m.enabled ? "[ON] " : "[OFF] ") + m.name + " [" + m.category.getShortLabel() + " " + m.getDurationBadge() + "]";
            suggestWithTooltip(builder, m.id, tip);
        }
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSource> SUGGEST_CONFIG_DURATIONS = (ctx, builder) -> {
        suggestWithTooltip(builder, "0", "Sans limite de temps (∞ — jusqu'à réussite)");
        suggestWithTooltip(builder, "120", "2 minutes par manche");
        suggestWithTooltip(builder, "180", "3 minutes par manche (défaut)");
        suggestWithTooltip(builder, "300", "5 minutes par manche");
        suggestWithTooltip(builder, "600", "10 minutes par manche");
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSource> SUGGEST_TEST_DELAYS = (ctx, builder) -> {
        suggestWithTooltip(builder, "0", "Mode manuel (avance uniquement quand tu cliques ✔ BON / ✖ BUG)");
        suggestWithTooltip(builder, "15", "15 secondes par malus");
        suggestWithTooltip(builder, "20", "20 secondes par malus (recommandé)");
        suggestWithTooltip(builder, "30", "30 secondes par malus");
        suggestWithTooltip(builder, "45", "45 secondes par malus");
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSource> SUGGEST_CONFIG_SCORES = (ctx, builder) -> {
        suggestWithTooltip(builder, "3", "Partie rapide (3 points)");
        suggestWithTooltip(builder, "5", "Partie standard (5 points)");
        suggestWithTooltip(builder, "10", "Partie longue (10 points)");
        return builder.buildFuture();
    };

    public static void register(CommandDispatcher<CommandSource> dispatcher) {
        dispatcher.register(Commands.literal("bingo")
                .requires(source -> source.hasPermission(2))
                .executes(ctx -> sendHelp(ctx.getSource()))

                .then(Commands.literal("help")
                        .executes(ctx -> sendHelp(ctx.getSource())))

                .then(Commands.literal("start")
                        .executes(ctx -> {
                            BingoGameManager.get().startNewGame(
                                    ctx.getSource().getServer(),
                                    ctx.getSource().getTextName());
                            return 1;
                        }))

                .then(Commands.literal("spin")
                        .executes(ctx -> {
                            BingoGameManager.get().startOrSpinNextRound(
                                    ctx.getSource().getServer(),
                                    ctx.getSource().getTextName());
                            return 1;
                        }))

                .then(Commands.literal("stop")
                        .executes(ctx -> {
                            BingoGameManager.get().stopGame(ctx.getSource().getServer());
                            return 1;
                        }))

                .then(Commands.literal("skip")
                        .executes(ctx -> {
                            BingoGameManager.get().skipRound(ctx.getSource().getServer());
                            return 1;
                        }))

                .then(Commands.literal("config")
                        .then(Commands.argument("duree_secondes", IntegerArgumentType.integer(0, 3600))
                                .suggests(SUGGEST_CONFIG_DURATIONS)
                                .then(Commands.argument("score_victoire", IntegerArgumentType.integer(1, 100))
                                        .suggests(SUGGEST_CONFIG_SCORES)
                                        .executes(ctx -> {
                                            int dur = IntegerArgumentType.getInteger(ctx, "duree_secondes");
                                            int score = IntegerArgumentType.getInteger(ctx, "score_victoire");
                                            BingoGameManager.get().updateConfig(ctx.getSource().getServer(), dur, score);
                                            return 1;
                                        }))))

                .then(Commands.literal("timer")
                        .then(Commands.literal("off")
                                .executes(ctx -> {
                                    int score = BingoConfigManager.get().getSettings().targetScore;
                                    BingoGameManager.get().updateConfig(ctx.getSource().getServer(), 0, score);
                                    return 1;
                                }))
                        .then(Commands.argument("secondes", IntegerArgumentType.integer(0, 3600))
                                .suggests(SUGGEST_CONFIG_DURATIONS)
                                .executes(ctx -> {
                                    int dur = IntegerArgumentType.getInteger(ctx, "secondes");
                                    int score = BingoConfigManager.get().getSettings().targetScore;
                                    BingoGameManager.get().updateConfig(ctx.getSource().getServer(), dur, score);
                                    return 1;
                                })))

                .then(Commands.literal("testmalus")
                        .then(Commands.literal("auto")
                                .executes(ctx -> {
                                    MalusTestRunner.get().startAutoTest(
                                            ctx.getSource().getServer(),
                                            MalusTestRunner.DEFAULT_AUTO_DELAY_SECONDS,
                                            ctx.getSource().getTextName());
                                    return 1;
                                })
                                .then(Commands.argument("delai_sec", IntegerArgumentType.integer(0, 120))
                                        .suggests(SUGGEST_TEST_DELAYS)
                                        .executes(ctx -> {
                                            int delay = IntegerArgumentType.getInteger(ctx, "delai_sec");
                                            MalusTestRunner.get().startAutoTest(
                                                    ctx.getSource().getServer(), delay, ctx.getSource().getTextName());
                                            return 1;
                                        })))
                        .then(Commands.literal("vote")
                                .then(Commands.literal("ok")
                                        .executes(ctx -> {
                                            MalusTestRunner.get().recordVote(ctx.getSource().getServer(), true);
                                            return 1;
                                        }))
                                .then(Commands.literal("fail")
                                        .executes(ctx -> {
                                            MalusTestRunner.get().recordVote(ctx.getSource().getServer(), false);
                                            return 1;
                                        })))
                        .then(Commands.literal("pause")
                                .executes(ctx -> {
                                    MalusTestRunner.get().togglePause(ctx.getSource().getServer());
                                    return 1;
                                }))
                        .then(Commands.literal("next")
                                .executes(ctx -> {
                                    MalusTestRunner.get().skipCurrent(ctx.getSource().getServer());
                                    return 1;
                                }))
                        .then(Commands.literal("stop")
                                .executes(ctx -> {
                                    MalusTestRunner.get().stopTest(ctx.getSource().getServer());
                                    return 1;
                                }))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(SUGGEST_MALUS_IDS)
                                .executes(ctx -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    boolean ok = BingoGameManager.get().testMalusNow(
                                            ctx.getSource().getServer(), id, ctx.getSource().getTextName());
                                    if (!ok) {
                                        ctx.getSource().sendSuccess(new StringTextComponent(
                                                TextFormatting.GOLD + "[BingoMalus] " + TextFormatting.RED
                                                        + "Malus introuvable : " + id
                                        ), false);
                                    }
                                    return ok ? 1 : 0;
                                })))

                .then(Commands.literal("reload")
                        .executes(ctx -> {
                            BingoConfigManager.get().reload();
                            BingoGameManager.get().syncAllPlayers(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(new StringTextComponent(
                                    TextFormatting.GOLD + "[BingoMalus] " + TextFormatting.GREEN
                                            + "Fichiers JSON (defis.json, malus.json, settings.json) rechargés et synchronisés !"
                            ), true);
                            return 1;
                        }))

                // ─── Gestion des Défis (/bingo defi ...) ───
                .then(Commands.literal("defi")
                        .then(Commands.literal("list")
                                .executes(ctx -> {
                                    List<ChallengeDefinition> list = BingoConfigManager.get().getAllChallenges();
                                    StringBuilder sb = new StringBuilder();
                                    sb.append(TextFormatting.GOLD).append("🎯 Défis configurés (").append(list.size()).append(") :\n");
                                    for (ChallengeDefinition d : list) {
                                        sb.append(d.enabled ? TextFormatting.GREEN + " [ON] " : TextFormatting.RED + " [OFF] ")
                                                .append(TextFormatting.YELLOW).append(d.id)
                                                .append(TextFormatting.GRAY).append(" (").append(d.type.name()).append(" ")
                                                .append(d.targetId).append(" x").append(d.count).append(") -> ")
                                                .append(TextFormatting.WHITE).append(d.title).append("\n");
                                    }
                                    ctx.getSource().sendSuccess(new StringTextComponent(sb.toString()), false);
                                    return 1;
                                }))
                        .then(Commands.literal("add")
                                .then(Commands.argument("type", StringArgumentType.word())
                                        .suggests(SUGGEST_CHALLENGE_TYPES)
                                        .then(Commands.argument("target_id", ResourceLocationArgument.id())
                                                .suggests(SUGGEST_CHALLENGE_TARGETS)
                                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                                        .suggests(SUGGEST_CHALLENGE_COUNTS)
                                                        .executes(ctx -> executeAddChallenge(ctx, null))
                                                        .then(Commands.argument("titre", StringArgumentType.greedyString())
                                                                .suggests(SUGGEST_CHALLENGE_TITLE)
                                                                .executes(ctx -> executeAddChallenge(
                                                                        ctx, StringArgumentType.getString(ctx, "titre"))))))))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(SUGGEST_CHALLENGE_IDS)
                                        .executes(ctx -> {
                                            String id = StringArgumentType.getString(ctx, "id");
                                            boolean ok = BingoConfigManager.get().removeChallenge(id);
                                            BingoGameManager.get().syncAllPlayers(ctx.getSource().getServer());
                                            ctx.getSource().sendSuccess(new StringTextComponent(
                                                    TextFormatting.GOLD + "[BingoMalus] " + (ok
                                                            ? TextFormatting.GREEN + "Défi supprimé : " + id
                                                            : TextFormatting.RED + "Défi introuvable : " + id)
                                            ), true);
                                            return ok ? 1 : 0;
                                        })))
                        .then(Commands.literal("toggle")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(SUGGEST_CHALLENGE_IDS)
                                        .executes(ctx -> {
                                            String id = StringArgumentType.getString(ctx, "id");
                                            boolean ok = BingoConfigManager.get().toggleChallenge(id);
                                            BingoGameManager.get().syncAllPlayers(ctx.getSource().getServer());
                                            ctx.getSource().sendSuccess(new StringTextComponent(
                                                    TextFormatting.GOLD + "[BingoMalus] " + (ok
                                                            ? TextFormatting.GREEN + "État inversé pour : " + id
                                                            : TextFormatting.RED + "Impossible de basculer : " + id)
                                            ), true);
                                            return ok ? 1 : 0;
                                        })))
                        .then(Commands.literal("survival")
                                .then(Commands.literal("on").executes(ctx -> {
                                    BingoConfigManager.get().getDefisFile().includeSurvivalRandomPool = true;
                                    BingoConfigManager.get().saveDefis();
                                    BingoGameManager.get().syncAllPlayers(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(new StringTextComponent(
                                            TextFormatting.GOLD + "[BingoMalus] " + TextFormatting.GREEN + "Pool survie aléatoire activé !"
                                    ), true);
                                    return 1;
                                }))
                                .then(Commands.literal("off").executes(ctx -> {
                                    BingoConfigManager.get().getDefisFile().includeSurvivalRandomPool = false;
                                    BingoConfigManager.get().saveDefis();
                                    BingoGameManager.get().syncAllPlayers(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(new StringTextComponent(
                                            TextFormatting.GOLD + "[BingoMalus] " + TextFormatting.YELLOW + "Pool survie aléatoire désactivé (uniquement defis.json)."
                                    ), true);
                                    return 1;
                                }))))

                // ─── Gestion des Malus (/bingo malus ...) ───
                .then(Commands.literal("malus")
                        .then(Commands.literal("list")
                                .executes(ctx -> {
                                    List<MalusDefinition> list = BingoConfigManager.get().getAllMaluses();
                                    StringBuilder sb = new StringBuilder();
                                    sb.append(TextFormatting.RED).append("☠ Malus configurés (").append(list.size()).append(") :\n");
                                    for (MalusDefinition m : list) {
                                        sb.append(m.enabled ? TextFormatting.GREEN + " [ON] " : TextFormatting.RED + " [OFF] ")
                                                .append(TextFormatting.YELLOW).append(m.id)
                                                .append(TextFormatting.GRAY).append(" [").append(m.category.getShortLabel()).append(" ")
                                                .append(m.getDurationBadge()).append("] -> ")
                                                .append(TextFormatting.WHITE).append(m.name).append("\n");
                                    }
                                    ctx.getSource().sendSuccess(new StringTextComponent(sb.toString()), false);
                                    return 1;
                                }))
                        .then(Commands.literal("add")
                                .then(Commands.argument("categorie", StringArgumentType.word())
                                        .suggests(SUGGEST_MALUS_CATEGORIES)
                                        .then(Commands.argument("duree_sec", IntegerArgumentType.integer(0, 600))
                                                .suggests(SUGGEST_MALUS_DURATIONS)
                                                .then(Commands.argument("nom", StringArgumentType.string())
                                                        .suggests(SUGGEST_MALUS_NAMES)
                                                        .then(Commands.argument("param_ou_commande", StringArgumentType.greedyString())
                                                                .suggests(SUGGEST_MALUS_PARAMS)
                                                                .executes(ctx -> {
                                                                    MalusCategory cat = MalusCategory.fromString(StringArgumentType.getString(ctx, "categorie"));
                                                                    int dur = IntegerArgumentType.getInteger(ctx, "duree_sec");
                                                                    String name = StringArgumentType.getString(ctx, "nom");
                                                                    String param = StringArgumentType.getString(ctx, "param_ou_commande");
                                                                    String desc = cat == MalusCategory.RULE
                                                                            ? com.bingomalus.malus.MalusRuleHandler.getRuleDetailText(param)
                                                                            : ("Custom [" + cat.getShortLabel() + "] : " + param);
                                                                    MalusDefinition def = new MalusDefinition(
                                                                            "malus_" + (System.currentTimeMillis() % 100000),
                                                                            name, desc, cat, param, dur, cat.getDefaultIcon(), true, true, 12);
                                                                    BingoConfigManager.get().addMalus(def);
                                                                    BingoGameManager.get().syncAllPlayers(ctx.getSource().getServer());
                                                                    ctx.getSource().sendSuccess(new StringTextComponent(
                                                                            TextFormatting.GOLD + "[BingoMalus] " + TextFormatting.RED
                                                                                    + "Malus ajouté : " + TextFormatting.WHITE + def.name
                                                                                    + TextFormatting.GRAY + " [" + def.category.getShortLabel()
                                                                                    + " " + def.getDurationBadge() + ", id=" + def.id + "]"
                                                                    ), true);
                                                                    return 1;
                                                                }))))))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(SUGGEST_MALUS_IDS)
                                        .executes(ctx -> {
                                            String id = StringArgumentType.getString(ctx, "id");
                                            boolean ok = BingoConfigManager.get().removeMalus(id);
                                            BingoGameManager.get().syncAllPlayers(ctx.getSource().getServer());
                                            ctx.getSource().sendSuccess(new StringTextComponent(
                                                    TextFormatting.GOLD + "[BingoMalus] " + (ok
                                                            ? TextFormatting.GREEN + "Malus supprimé : " + id
                                                            : TextFormatting.RED + "Impossible de supprimer : " + id)
                                            ), true);
                                            return ok ? 1 : 0;
                                        })))
                        .then(Commands.literal("toggle")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests(SUGGEST_MALUS_IDS)
                                        .executes(ctx -> {
                                            String id = StringArgumentType.getString(ctx, "id");
                                            boolean ok = BingoConfigManager.get().toggleMalus(id);
                                            BingoGameManager.get().syncAllPlayers(ctx.getSource().getServer());
                                            ctx.getSource().sendSuccess(new StringTextComponent(
                                                    TextFormatting.GOLD + "[BingoMalus] " + (ok
                                                            ? TextFormatting.GREEN + "État inversé pour : " + id
                                                            : TextFormatting.RED + "Impossible de basculer : " + id)
                                            ), true);
                                            return ok ? 1 : 0;
                                        }))))
        );
    }

    private static int executeAddChallenge(CommandContext<CommandSource> ctx, String explicitTitle) {
        ChallengeType type = ChallengeType.fromString(StringArgumentType.getString(ctx, "type"));
        ResourceLocation targetRl = ResourceLocationArgument.getId(ctx, "target_id");
        int count = IntegerArgumentType.getInteger(ctx, "count");
        String target = targetRl.toString();
        String title = (explicitTitle == null || explicitTitle.trim().isEmpty())
                ? buildAutoChallengeTitle(type, targetRl, count)
                : explicitTitle.trim();
        String icon = (type == ChallengeType.KILL) ? "minecraft:iron_sword" : target;

        ChallengeDefinition def = new ChallengeDefinition(
                "custom_" + (System.currentTimeMillis() % 100000),
                title, type, target, count, icon, true, true, 12);
        BingoConfigManager.get().addChallenge(def);
        BingoGameManager.get().syncAllPlayers(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(new StringTextComponent(
                TextFormatting.GOLD + "[BingoMalus] " + TextFormatting.GREEN
                        + "Défi ajouté : " + TextFormatting.WHITE + def.title
                        + TextFormatting.GRAY + " (id=" + def.id + ")"
        ), true);
        return 1;
    }

    private static int sendHelp(CommandSource source) {
        String msg = TextFormatting.GOLD + "═══════ AIDE BINGOMALUS ═══════\n"
                + TextFormatting.YELLOW + "/bingo start" + TextFormatting.GRAY + " — Démarre une nouvelle partie + 1ère roue\n"
                + TextFormatting.YELLOW + "/bingo spin" + TextFormatting.GRAY + " — Lance la roue de la manche suivante\n"
                + TextFormatting.YELLOW + "/bingo skip" + TextFormatting.GRAY + " | " + TextFormatting.YELLOW + "/bingo stop" + TextFormatting.GRAY + " — Passer ou arrêter\n"
                + TextFormatting.YELLOW + "/bingo config <0=∞|sec> <score>" + TextFormatting.GRAY + " — Durée (0 = sans limite) & points\n"
                + TextFormatting.YELLOW + "/bingo timer <off|sec>" + TextFormatting.GRAY + " — Désactiver ou changer la limite de temps\n"
                + TextFormatting.YELLOW + "/bingo testmalus auto [sec|0=manuel]" + TextFormatting.GRAY + " — Teste tous les malus avec boutons cliquables\n"
                + TextFormatting.YELLOW + "/bingo testmalus <id>" + TextFormatting.GRAY + " — Teste un malus précis immédiatement\n"
                + TextFormatting.YELLOW + "/bingo defi add <ITEM|KILL|MINE|EAT> <id> <qté> [titre]\n"
                + TextFormatting.YELLOW + "/bingo malus add <RULE|POTION|SABOTAGE|...> <0=Manche> \"Nom\" <param>\n"
                + TextFormatting.GRAY + "Astuce : utilisez " + TextFormatting.AQUA + "[TAB]" + TextFormatting.GRAY + " sur chaque argument pour voir toutes les propositions !";
        source.sendSuccess(new StringTextComponent(msg), false);
        return 1;
    }

    private static void suggestWithTooltip(SuggestionsBuilder builder, String value, String tooltip) {
        String rem = builder.getRemaining().toLowerCase(Locale.ROOT);
        if (rem.isEmpty() || value.toLowerCase(Locale.ROOT).contains(rem)) {
            builder.suggest(value, new StringTextComponent(tooltip));
        }
    }

    private static String buildAutoChallengeTitle(ChallengeType type, ResourceLocation targetRl, int count) {
        if (targetRl == null) {
            return "Défi";
        }
        String name = targetRl.getPath().replace('_', ' ');
        if (type == ChallengeType.KILL) {
            EntityType<?> et = ForgeRegistries.ENTITIES.getValue(targetRl);
            if (et != null) name = new TranslationTextComponent(et.getDescriptionId()).getString();
            return "Tuer " + count + "× " + name;
        }
        if (type == ChallengeType.MINE) {
            Block b = ForgeRegistries.BLOCKS.getValue(targetRl);
            if (b != null) name = new TranslationTextComponent(b.getDescriptionId()).getString();
            return "Miner " + count + "× " + name;
        }
        Item item = ForgeRegistries.ITEMS.getValue(targetRl);
        if (item != null) name = new TranslationTextComponent(item.getDescriptionId()).getString();
        if (type == ChallengeType.EAT) {
            return "Manger " + count + "× " + name;
        }
        return count > 1 ? (count + "× " + name) : name;
    }

    private static String safeGetString(CommandContext<CommandSource> ctx, String arg) {
        try {
            return StringArgumentType.getString(ctx, arg);
        } catch (Exception ignored) {
            return "";
        }
    }

    private static int safeGetInt(CommandContext<CommandSource> ctx, String arg, int fallback) {
        try {
            return IntegerArgumentType.getInteger(ctx, arg);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static ResourceLocation safeGetResourceLocation(CommandContext<CommandSource> ctx, String arg) {
        try {
            return ResourceLocationArgument.getId(ctx, arg);
        } catch (Exception ignored) {
            return null;
        }
    }
}
