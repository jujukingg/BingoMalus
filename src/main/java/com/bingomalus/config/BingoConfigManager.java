package com.bingomalus.config;

import com.bingomalus.model.ChallengeDefinition;
import com.bingomalus.model.ChallengeType;
import com.bingomalus.model.MalusCategory;
import com.bingomalus.model.MalusDefinition;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraftforge.fml.loading.FMLPaths;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Gère les fichiers JSON extensibles dans config/bingomalus/ :
 *  - defis.json    : défis personnalisables + activation du pool survie automatique
 *  - malus.json    : malus personnalisables (5 catégories intégrées + COMMAND libre)
 *  - settings.json : durée des manches, objectif de victoire, options de malus
 */
public class BingoConfigManager {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static final BingoConfigManager INSTANCE = new BingoConfigManager();

    public static class DefisFile {
        public int configVersion = 0;
        public boolean includeSurvivalRandomPool = true;
        public int survivalPoolChancePercent = 55;
        public List<ChallengeDefinition> challenges = new ArrayList<ChallengeDefinition>();
    }

    public static class MalusFile {
        public int configVersion = 0;
        public List<MalusDefinition> maluses = new ArrayList<MalusDefinition>();
    }

    public static class SettingsFile {
        public int roundDurationSeconds = 180;
        public int targetScore = 5;
        public boolean applyMalusOnRoundStart = true;
        public boolean malusOnDeath = true;
        public boolean malusOnTimeout = true;
    }

    private DefisFile defisFile = new DefisFile();
    private MalusFile malusFile = new MalusFile();
    private SettingsFile settingsFile = new SettingsFile();
    private boolean loaded = false;

    public static BingoConfigManager get() {
        if (!INSTANCE.loaded) {
            INSTANCE.reload();
        }
        return INSTANCE;
    }

    private Path getConfigDir() {
        return FMLPaths.CONFIGDIR.get().resolve("bingomalus");
    }

    public synchronized void reload() {
        Path dir = getConfigDir();
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            LOGGER.error("Impossible de créer le dossier config/bingomalus", e);
        }

        loadOrCreateDefis(dir.resolve("defis.json"));
        loadOrCreateMalus(dir.resolve("malus.json"));
        loadOrCreateSettings(dir.resolve("settings.json"));
        loaded = true;
    }

    private void loadOrCreateDefis(Path path) {
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                DefisFile parsed = GSON.fromJson(reader, DefisFile.class);
                if (parsed != null && parsed.challenges != null) {
                    for (ChallengeDefinition c : parsed.challenges) {
                        c.normalize();
                    }
                    if (parsed.configVersion < 2) {
                        DefisFile upgraded = createDefaultDefis();
                        upgraded.includeSurvivalRandomPool = parsed.includeSurvivalRandomPool;
                        for (ChallengeDefinition old : parsed.challenges) {
                            if (old.custom) {
                                upgraded.challenges.add(old);
                            }
                        }
                        this.defisFile = upgraded;
                        saveDefis();
                        LOGGER.info("[BingoMalus] Migration automatique de defis.json vers v2 (défis équilibrés + pool survie filtré).");
                        return;
                    }
                    this.defisFile = parsed;
                    return;
                }
            } catch (Exception e) {
                LOGGER.error("Erreur lors de la lecture de defis.json, réinitialisation par défaut", e);
            }
        }
        this.defisFile = createDefaultDefis();
        saveDefis();
    }

    private void loadOrCreateMalus(Path path) {
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                MalusFile parsed = GSON.fromJson(reader, MalusFile.class);
                if (parsed != null && parsed.maluses != null && !parsed.maluses.isEmpty()) {
                    for (MalusDefinition m : parsed.maluses) {
                        m.normalize();
                    }
                    // Migration vers v3 : malus "Toute la manche" + nouvelles contraintes fun YouTube (en gardant les custom)
                    if (parsed.configVersion < 3) {
                        MalusFile upgraded = createDefaultMalus();
                        for (MalusDefinition old : parsed.maluses) {
                            if (old.custom) {
                                upgraded.maluses.add(old);
                            }
                        }
                        this.malusFile = upgraded;
                        saveMalus();
                        LOGGER.info("[BingoMalus] Migration automatique de malus.json vers v3 (malus toute la manche + contraintes fun).");
                        return;
                    }
                    this.malusFile = parsed;
                    return;
                }
            } catch (Exception e) {
                LOGGER.error("Erreur lors de la lecture de malus.json, réinitialisation par défaut", e);
            }
        }
        this.malusFile = createDefaultMalus();
        saveMalus();
    }

    private void loadOrCreateSettings(Path path) {
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                SettingsFile parsed = GSON.fromJson(reader, SettingsFile.class);
                if (parsed != null) {
                    parsed.roundDurationSeconds = parsed.roundDurationSeconds <= 0
                            ? 0
                            : Math.max(15, parsed.roundDurationSeconds);
                    parsed.targetScore = Math.max(1, parsed.targetScore);
                    this.settingsFile = parsed;
                    return;
                }
            } catch (Exception e) {
                LOGGER.error("Erreur lors de la lecture de settings.json, réinitialisation par défaut", e);
            }
        }
        this.settingsFile = new SettingsFile();
        saveSettings();
    }

    public synchronized void saveDefis() {
        writeJson(getConfigDir().resolve("defis.json"), defisFile);
    }

    public synchronized void saveMalus() {
        writeJson(getConfigDir().resolve("malus.json"), malusFile);
    }

    public synchronized void saveSettings() {
        writeJson(getConfigDir().resolve("settings.json"), settingsFile);
    }

    private void writeJson(Path path, Object data) {
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(data, writer);
            }
        } catch (IOException e) {
            LOGGER.error("Erreur lors de l'écriture de " + path, e);
        }
    }

    private DefisFile createDefaultDefis() {
        DefisFile df = new DefisFile();
        df.configVersion = 2;
        df.includeSurvivalRandomPool = true;
        df.survivalPoolChancePercent = 55;
        df.challenges.add(new ChallengeDefinition("diamond", "Diamant", ChallengeType.ITEM, "minecraft:diamond", 1, "minecraft:diamond", true, false, 10));
        df.challenges.add(new ChallengeDefinition("golden_apple", "Pomme dorée", ChallengeType.ITEM, "minecraft:golden_apple", 1, "minecraft:golden_apple", true, false, 10));
        df.challenges.add(new ChallengeDefinition("compass", "Boussole", ChallengeType.ITEM, "minecraft:compass", 1, "minecraft:compass", true, false, 11));
        df.challenges.add(new ChallengeDefinition("shield", "Bouclier", ChallengeType.ITEM, "minecraft:shield", 1, "minecraft:shield", true, false, 12));
        df.challenges.add(new ChallengeDefinition("piston", "Piston", ChallengeType.ITEM, "minecraft:piston", 1, "minecraft:piston", true, false, 11));
        df.challenges.add(new ChallengeDefinition("campfire", "Feu de camp", ChallengeType.ITEM, "minecraft:campfire", 1, "minecraft:campfire", true, false, 12));
        df.challenges.add(new ChallengeDefinition("lantern", "Lanterne", ChallengeType.ITEM, "minecraft:lantern", 1, "minecraft:lantern", true, false, 12));
        df.challenges.add(new ChallengeDefinition("bookshelf", "Bibliothèque", ChallengeType.ITEM, "minecraft:bookshelf", 1, "minecraft:bookshelf", true, false, 10));
        df.challenges.add(new ChallengeDefinition("cake", "Gâteau", ChallengeType.ITEM, "minecraft:cake", 1, "minecraft:cake", true, false, 9));
        df.challenges.add(new ChallengeDefinition("target_block", "Cible", ChallengeType.ITEM, "minecraft:target", 1, "minecraft:target", true, false, 10));
        df.challenges.add(new ChallengeDefinition("mine_iron_5", "Miner 5× Minerai de fer", ChallengeType.MINE, "minecraft:iron_ore", 5, "minecraft:iron_ore", true, false, 12));
        df.challenges.add(new ChallengeDefinition("mine_coal_8", "Miner 8× Charbon", ChallengeType.MINE, "minecraft:coal_ore", 8, "minecraft:coal_ore", true, false, 12));
        df.challenges.add(new ChallengeDefinition("mine_gold_2", "Miner 2× Minerai d'or", ChallengeType.MINE, "minecraft:gold_ore", 2, "minecraft:gold_ore", true, false, 9));
        df.challenges.add(new ChallengeDefinition("kill_zombie_2", "Tuer 2× Zombies", ChallengeType.KILL, "minecraft:zombie", 2, "minecraft:rotten_flesh", true, false, 11));
        df.challenges.add(new ChallengeDefinition("kill_skeleton_2", "Tuer 2× Squelettes", ChallengeType.KILL, "minecraft:skeleton", 2, "minecraft:bone", true, false, 10));
        df.challenges.add(new ChallengeDefinition("kill_creeper", "Tuer 1× Creeper", ChallengeType.KILL, "minecraft:creeper", 1, "minecraft:gunpowder", true, false, 10));
        df.challenges.add(new ChallengeDefinition("kill_spider_2", "Tuer 2× Araignées", ChallengeType.KILL, "minecraft:spider", 2, "minecraft:string", true, false, 11));
        df.challenges.add(new ChallengeDefinition("eat_bread", "Manger 1× Pain", ChallengeType.EAT, "minecraft:bread", 1, "minecraft:bread", true, false, 12));
        df.challenges.add(new ChallengeDefinition("eat_steak", "Manger 1× Steak cuit", ChallengeType.EAT, "minecraft:cooked_beef", 1, "minecraft:cooked_beef", true, false, 11));
        df.challenges.add(new ChallengeDefinition("eat_golden_apple", "Manger 1× Pomme dorée", ChallengeType.EAT, "minecraft:golden_apple", 1, "minecraft:golden_apple", true, false, 8));
        return df;
    }

    private MalusFile createDefaultMalus() {
        MalusFile mf = new MalusFile();
        mf.configVersion = 3;

        // ─── Contraintes de gameplay fun style YouTube (TOUTE LA MANCHE : durationSeconds = 0) ───
        mf.maluses.add(new MalusDefinition(
                "no_iron_pickaxe", "Pas de pioche en fer",
                "Impossible d'utiliser une pioche en fer pendant la manche",
                MalusCategory.RULE, "NO_IRON_PICKAXE", 0,
                "minecraft:iron_pickaxe", true, false, 13));
        mf.maluses.add(new MalusDefinition(
                "no_wood_tools", "Pas d'outils en bois",
                "Impossible d'utiliser des outils/armes en bois",
                MalusCategory.RULE, "NO_WOOD_TOOLS", 0,
                "minecraft:wooden_pickaxe", true, false, 12));
        mf.maluses.add(new MalusDefinition(
                "no_sword", "Sans épée",
                "Épées interdites : combat à la hache, à l'arc ou au poing",
                MalusCategory.RULE, "NO_SWORD", 0,
                "minecraft:iron_sword", true, false, 12));
        mf.maluses.add(new MalusDefinition(
                "no_torches", "Dans le noir (Sans torches)",
                "Impossible de poser des torches ou lanternes",
                MalusCategory.RULE, "NO_TORCHES", 0,
                "minecraft:torch", true, false, 12));
        mf.maluses.add(new MalusDefinition(
                "hotbar_only", "Hotbar uniquement",
                "Inventaire bloqué aux 9 slots de la hotbar",
                MalusCategory.RULE, "HOTBAR_ONLY", 0,
                "minecraft:chest", true, false, 13));
        mf.maluses.add(new MalusDefinition(
                "no_jump", "Interdiction de sauter",
                "Saut désactivé pendant toute la manche",
                MalusCategory.RULE, "NO_JUMP", 0,
                "minecraft:rabbit_foot", true, false, 13));
        mf.maluses.add(new MalusDefinition(
                "no_sprint", "Interdiction de courir",
                "Impossible de sprinter pendant toute la manche",
                MalusCategory.RULE, "NO_SPRINT", 0,
                "minecraft:leather_boots", true, false, 12));
        mf.maluses.add(new MalusDefinition(
                "no_crafting_table", "Sans table de craft",
                "Table de craft bloquée (inventaire 2×2 uniquement)",
                MalusCategory.RULE, "NO_CRAFTING_TABLE", 0,
                "minecraft:crafting_table", true, false, 11));
        mf.maluses.add(new MalusDefinition(
                "force_sneak", "Accroupi permanent",
                "Obligé de rester en sneak pendant toute la manche",
                MalusCategory.RULE, "FORCE_SNEAK", 0,
                "minecraft:soul_sand", true, false, 10));
        mf.maluses.add(new MalusDefinition(
                "low_health", "3 cœurs maximum",
                "Vie bloquée à 3 cœurs pendant toute la manche",
                MalusCategory.RULE, "LOW_HEALTH", 0,
                "minecraft:red_dye", true, false, 11));
        mf.maluses.add(new MalusDefinition(
                "double_damage", "Dégâts ×2",
                "Tous les dégâts subis sont doublés toute la manche",
                MalusCategory.RULE, "DOUBLE_DAMAGE", 0,
                "minecraft:skeleton_skull", true, false, 11));
        mf.maluses.add(new MalusDefinition(
                "vegetarian", "Végétarien strict",
                "Interdiction de manger de la viande ou du poisson",
                MalusCategory.RULE, "VEGETARIAN", 0,
                "minecraft:carrot", true, false, 11));
        mf.maluses.add(new MalusDefinition(
                "floor_is_lava", "Herbe & Terre = Lave",
                "Marcher sur herbe ou terre inflige des dégâts de feu",
                MalusCategory.RULE, "FLOOR_IS_LAVA", 0,
                "minecraft:magma_block", true, false, 11));
        mf.maluses.add(new MalusDefinition(
                "water_damage", "Allergique à l'eau",
                "L'eau et la pluie infligent des dégâts continus",
                MalusCategory.RULE, "WATER_DAMAGE", 0,
                "minecraft:water_bucket", true, false, 10));
        mf.maluses.add(new MalusDefinition(
                "clumsy_hands", "Mains glissantes",
                "Chaque dégât subi fait tomber l'objet tenu en main",
                MalusCategory.RULE, "CLUMSY_HANDS", 0,
                "minecraft:slime_ball", true, false, 12));

        // ─── Effets continus fun pendant TOUTE la manche (durationSeconds = 0) ───
        mf.maluses.add(new MalusDefinition(
                "moon_gravity", "Gravité Lunaire",
                "Saut géant IV + Chute lente toute la manche",
                MalusCategory.POTION, "minecraft:jump_boost:3,minecraft:slow_falling:0", 0,
                "minecraft:feather", true, false, 12));
        mf.maluses.add(new MalusDefinition(
                "hyper_speed", "Turbo incontrôlable",
                "Vitesse III permanente toute la manche",
                MalusCategory.POTION, "minecraft:speed:2", 0,
                "minecraft:sugar", true, false, 11));
        mf.maluses.add(new MalusDefinition(
                "tiny_stomach", "Faim constante",
                "Effet Faim II maintenu pendant toute la manche",
                MalusCategory.POTION, "minecraft:hunger:1", 0,
                "minecraft:rotten_flesh", true, false, 10));
        mf.maluses.add(new MalusDefinition(
                "potion_nausea", "Nausée permanente",
                "Effet Nausée maintenu pendant toute la manche",
                MalusCategory.POTION, "minecraft:nausea:0", 0,
                "minecraft:pufferfish", true, false, 8));
        mf.maluses.add(new MalusDefinition(
                "potion_slowness", "Lenteur II permanente",
                "Effet Lenteur II maintenu pendant toute la manche",
                MalusCategory.POTION, "minecraft:slowness:1", 0,
                "minecraft:splash_potion", true, false, 9));
        mf.maluses.add(new MalusDefinition(
                "potion_mining_fatigue", "Fatigue de minage",
                "Minage ralenti pendant toute la manche",
                MalusCategory.POTION, "minecraft:mining_fatigue:0", 0,
                "minecraft:prismarine_shard", true, false, 9));

        // ─── Sabotages client pendant TOUTE la manche (durationSeconds = 0) ───
        mf.maluses.add(new MalusDefinition(
                "sabotage_invert", "Inversion G/D",
                "Contrôles gauche/droite inversés toute la manche",
                MalusCategory.SABOTAGE, "INVERT_CONTROLS", 0,
                "minecraft:ender_eye", true, false, 10));
        mf.maluses.add(new MalusDefinition(
                "sabotage_shader", "Écran Flou / Retourné",
                "Shader distorsion ou caméra 180° toute la manche",
                MalusCategory.SABOTAGE, "RANDOM_SHADER", 0,
                "minecraft:fermented_spider_eye", true, false, 7));

        // ─── Événements ponctuels fun de début de manche ───
        mf.maluses.add(new MalusDefinition(
                "ambush_hostile", "Embuscade Hostile",
                "Creeper chargé, Sorcière ou 2× Squelettes à 3 blocs",
                MalusCategory.AMBUSH, "RANDOM_AMBUSH", 0,
                "minecraft:creeper_head", true, false, 7));
        mf.maluses.add(new MalusDefinition(
                "env_trap", "Piège Enclume / Toiles",
                "Chute d'enclume au-dessus ou toiles temporaires",
                MalusCategory.TRAP, "RANDOM_TRAP", 12,
                "minecraft:anvil", true, false, 7));
        return mf;
    }

    public DefisFile getDefisFile() {
        return defisFile;
    }

    public MalusFile getMalusFile() {
        return malusFile;
    }

    public SettingsFile getSettings() {
        return settingsFile;
    }

    public List<ChallengeDefinition> getAllChallenges() {
        return defisFile.challenges;
    }

    public List<ChallengeDefinition> getEnabledChallenges() {
        List<ChallengeDefinition> out = new ArrayList<ChallengeDefinition>();
        for (ChallengeDefinition c : defisFile.challenges) {
            if (c.enabled) {
                out.add(c);
            }
        }
        return out;
    }

    public List<MalusDefinition> getAllMaluses() {
        return malusFile.maluses;
    }

    public List<MalusDefinition> getEnabledMaluses() {
        List<MalusDefinition> out = new ArrayList<MalusDefinition>();
        for (MalusDefinition m : malusFile.maluses) {
            if (m.enabled) {
                out.add(m);
            }
        }
        return out;
    }

    public synchronized void addChallenge(ChallengeDefinition def) {
        def.normalize();
        // Ensure unique ID
        String baseId = def.id;
        int suffix = 1;
        while (findChallengeById(def.id) != null) {
            def.id = baseId + "_" + suffix++;
        }
        defisFile.challenges.add(0, def);
        saveDefis();
    }

    public synchronized boolean removeChallenge(String id) {
        for (int i = 0; i < defisFile.challenges.size(); i++) {
            if (defisFile.challenges.get(i).id.equalsIgnoreCase(id)) {
                defisFile.challenges.remove(i);
                saveDefis();
                return true;
            }
        }
        return false;
    }

    public synchronized boolean toggleChallenge(String id) {
        ChallengeDefinition def = findChallengeById(id);
        if (def == null) {
            return false;
        }
        if (def.enabled && getEnabledChallenges().size() <= 1 && !defisFile.includeSurvivalRandomPool) {
            return false;
        }
        def.enabled = !def.enabled;
        saveDefis();
        return true;
    }

    public ChallengeDefinition findChallengeById(String id) {
        for (ChallengeDefinition c : defisFile.challenges) {
            if (c.id.equalsIgnoreCase(id)) {
                return c;
            }
        }
        return null;
    }

    public synchronized void addMalus(MalusDefinition def) {
        def.normalize();
        String baseId = def.id;
        int suffix = 1;
        while (findMalusById(def.id) != null) {
            def.id = baseId + "_" + suffix++;
        }
        malusFile.maluses.add(0, def);
        saveMalus();
    }

    public synchronized boolean removeMalus(String id) {
        if (malusFile.maluses.size() <= 1) {
            return false;
        }
        for (int i = 0; i < malusFile.maluses.size(); i++) {
            if (malusFile.maluses.get(i).id.equalsIgnoreCase(id)) {
                malusFile.maluses.remove(i);
                if (getEnabledMaluses().isEmpty() && !malusFile.maluses.isEmpty()) {
                    malusFile.maluses.get(0).enabled = true;
                }
                saveMalus();
                return true;
            }
        }
        return false;
    }

    public synchronized boolean toggleMalus(String id) {
        MalusDefinition def = findMalusById(id);
        if (def == null) {
            return false;
        }
        if (def.enabled && getEnabledMaluses().size() <= 1) {
            return false;
        }
        def.enabled = !def.enabled;
        saveMalus();
        return true;
    }

    public MalusDefinition findMalusById(String id) {
        for (MalusDefinition m : malusFile.maluses) {
            if (m.id.equalsIgnoreCase(id)) {
                return m;
            }
        }
        return null;
    }
}
