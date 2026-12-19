package com.bingomalus.malus;

import com.bingomalus.model.MalusCategory;
import com.bingomalus.model.MalusDefinition;
import com.bingomalus.network.BingoNetwork;
import com.bingomalus.network.TriggerMalusPacket;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.command.CommandSource;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.item.FallingBlockEntity;
import net.minecraft.entity.monster.CreeperEntity;
import net.minecraft.entity.monster.SkeletonEntity;
import net.minecraft.entity.monster.WitchEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.potion.Effect;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RegistryKey;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Exécute les 5 catégories de malus + la 6e catégorie libre COMMAND côté serveur,
 * gère le nettoyage automatique des toiles temporaires, et synchronise les effets client via SimpleChannel.
 */
public class MalusExecutor {

    public static class EffectSpec {
        public final Effect effect;
        public final int amplifier;

        public EffectSpec(Effect effect, int amplifier) {
            this.effect = effect;
            this.amplifier = amplifier;
        }
    }

    public static class AppliedMalusInfo {
        public final String displayTitle;
        public final String detailText;
        public final int durationSeconds;
        public final boolean fullRound;

        public AppliedMalusInfo(String displayTitle, String detailText, int durationSeconds, boolean fullRound) {
            this.displayTitle = displayTitle;
            this.detailText = detailText;
            this.durationSeconds = durationSeconds;
            this.fullRound = fullRound;
        }
    }

    private static class TemporaryBlock {
        final RegistryKey<World> dimension;
        final BlockPos pos;
        final long expireTick;

        TemporaryBlock(RegistryKey<World> dimension, BlockPos pos, long expireTick) {
            this.dimension = dimension;
            this.pos = pos;
            this.expireTick = expireTick;
        }
    }

    private static final List<TemporaryBlock> TEMP_COBWEBS = new ArrayList<TemporaryBlock>();

    public static void clearTemporaryBlocks(MinecraftServer server) {
        if (server == null) {
            TEMP_COBWEBS.clear();
            return;
        }
        for (TemporaryBlock tb : TEMP_COBWEBS) {
            ServerWorld world = server.getLevel(tb.dimension);
            if (world != null && world.isLoaded(tb.pos) && world.getBlockState(tb.pos).is(Blocks.COBWEB)) {
                world.setBlockAndUpdate(tb.pos, Blocks.AIR.defaultBlockState());
            }
        }
        TEMP_COBWEBS.clear();
    }

    public static void tickTemporaryBlocks(MinecraftServer server, long currentServerTick) {
        if (TEMP_COBWEBS.isEmpty()) {
            return;
        }
        Iterator<TemporaryBlock> it = TEMP_COBWEBS.iterator();
        while (it.hasNext()) {
            TemporaryBlock tb = it.next();
            if (currentServerTick >= tb.expireTick) {
                ServerWorld world = server.getLevel(tb.dimension);
                if (world != null && world.isLoaded(tb.pos) && world.getBlockState(tb.pos).is(Blocks.COBWEB)) {
                    world.setBlockAndUpdate(tb.pos, Blocks.AIR.defaultBlockState());
                }
                it.remove();
            }
        }
    }

    public static List<EffectSpec> resolvePotionEffects(MalusDefinition malus, Random random) {
        List<EffectSpec> list = new ArrayList<EffectSpec>();
        if (malus == null || malus.category != MalusCategory.POTION) {
            return list;
        }
        String trimmed = malus.param == null ? "" : malus.param.trim();
        if (trimmed.isEmpty() || "RANDOM_HEAVY".equalsIgnoreCase(trimmed)) {
            int roll = random.nextInt(4);
            switch (roll) {
                case 0:
                    list.add(new EffectSpec(Effects.MOVEMENT_SLOWDOWN, 1));
                    break;
                case 1:
                    list.add(new EffectSpec(Effects.CONFUSION, 0));
                    break;
                case 2:
                    list.add(new EffectSpec(Effects.BLINDNESS, 0));
                    break;
                default:
                    list.add(new EffectSpec(Effects.DIG_SLOWDOWN, 1));
                    break;
            }
            return list;
        }

        // Support custom effects: "minecraft:nausea:0" ou "minecraft:slowness:1,minecraft:blindness:0"
        String[] parts = trimmed.split(",");
        for (String part : parts) {
            String p = part.trim();
            if (p.isEmpty()) {
                continue;
            }
            String effectId = p;
            int amp = 0;
            int lastColon = p.lastIndexOf(':');
            if (lastColon > 0 && lastColon != p.indexOf(':')) {
                try {
                    amp = Math.max(0, Integer.parseInt(p.substring(lastColon + 1).trim()));
                    effectId = p.substring(0, lastColon).trim();
                } catch (NumberFormatException ignored) {
                }
            }
            ResourceLocation rl = ResourceLocation.tryParse(effectId);
            Effect effect = rl != null ? ForgeRegistries.POTIONS.getValue(rl) : null;
            if (effect != null) {
                list.add(new EffectSpec(effect, amp));
            }
        }
        if (list.isEmpty()) {
            list.add(new EffectSpec(Effects.MOVEMENT_SLOWDOWN, 1));
        }
        return list;
    }

    public static int resolveSabotageCode(MalusDefinition malus, Random random) {
        if (malus == null) {
            return TriggerMalusPacket.SABOTAGE_NONE;
        }
        if (malus.category == MalusCategory.RULE) {
            return MalusRuleHandler.getClientSabotageCode(malus.param);
        }
        if (malus.category != MalusCategory.SABOTAGE) {
            return TriggerMalusPacket.SABOTAGE_NONE;
        }
        String p = malus.param == null ? "" : malus.param.trim().toUpperCase();
        if ("INVERT_CONTROLS".equals(p)) {
            return TriggerMalusPacket.SABOTAGE_INVERT;
        }
        if ("SHADER_WOBBLE".equals(p)) {
            return TriggerMalusPacket.SABOTAGE_WOBBLE;
        }
        if ("SHADER_FLIP".equals(p)) {
            return TriggerMalusPacket.SABOTAGE_FLIP;
        }
        if ("RANDOM_SHADER".equals(p)) {
            return random.nextBoolean() ? TriggerMalusPacket.SABOTAGE_FLIP : TriggerMalusPacket.SABOTAGE_WOBBLE;
        }
        int roll = random.nextInt(3);
        if (roll == 0) {
            return TriggerMalusPacket.SABOTAGE_INVERT;
        }
        return roll == 1 ? TriggerMalusPacket.SABOTAGE_WOBBLE : TriggerMalusPacket.SABOTAGE_FLIP;
    }

    public static void refreshPotionEffects(ServerPlayerEntity player, List<EffectSpec> effects) {
        if (player == null || !player.isAlive() || player.isSpectator() || effects == null || effects.isEmpty()) {
            return;
        }
        for (EffectSpec spec : effects) {
            EffectInstance current = player.getEffect(spec.effect);
            if (current == null || current.getDuration() < 200 || current.getAmplifier() < spec.amplifier) {
                player.addEffect(new EffectInstance(spec.effect, 600, spec.amplifier, false, true));
            }
        }
    }

    public static void clearRoundEffectsFromPlayer(ServerPlayerEntity player, List<EffectSpec> effects) {
        if (player == null) {
            return;
        }
        MalusRuleHandler.clearPlayerState(player);
        if (effects != null) {
            for (EffectSpec spec : effects) {
                player.removeEffect(spec.effect);
            }
        }
    }

    public static AppliedMalusInfo applyToPlayer(MinecraftServer server, ServerPlayerEntity player,
                                                 MalusDefinition malus, Random random, long serverTick) {
        malus.normalize();
        boolean fullRound = malus.category.isContinuous() && malus.durationSeconds == 0;
        List<EffectSpec> effects = resolvePotionEffects(malus, random);
        int sabotageCode = resolveSabotageCode(malus, random);
        return applyResolvedToPlayer(server, player, malus, effects, sabotageCode, fullRound, random, serverTick, true);
    }

    public static AppliedMalusInfo applyResolvedToPlayer(MinecraftServer server, ServerPlayerEntity player,
                                                         MalusDefinition malus,
                                                         List<EffectSpec> resolvedEffects,
                                                         int resolvedSabotageCode,
                                                         boolean fullRound,
                                                         Random random,
                                                         long serverTick,
                                                         boolean playSound) {
        malus.normalize();
        String title = malus.name;
        String detail = malus.description;
        int duration = malus.durationSeconds;
        int sabotageCode = resolvedSabotageCode;

        switch (malus.category) {
            case RULE: {
                MalusRuleHandler.applyStartEffects(player, malus.param);
                detail = MalusRuleHandler.getRuleDetailText(malus.param);
                if (fullRound) {
                    duration = 0;
                }
                break;
            }
            case POTION: {
                if (fullRound) {
                    duration = 0;
                    refreshPotionEffects(player, resolvedEffects);
                    detail = formatEffectList(resolvedEffects) + " pendant toute la manche !";
                } else {
                    int sec = duration > 0 ? duration : 45;
                    duration = sec;
                    int ticks = sec * 20;
                    for (EffectSpec spec : resolvedEffects) {
                        player.addEffect(new EffectInstance(spec.effect, ticks, spec.amplifier));
                    }
                    detail = formatEffectList(resolvedEffects) + " (" + sec + "s)";
                }
                break;
            }
            case SABOTAGE: {
                String suffix = fullRound ? " pendant toute la manche !" : (" pendant " + (duration > 0 ? duration : 20) + "s !");
                if (!fullRound && duration <= 0) {
                    duration = 20;
                }
                if (sabotageCode == TriggerMalusPacket.SABOTAGE_INVERT) {
                    detail = "Contrôles gauche/droite inversés" + suffix;
                } else if (sabotageCode == TriggerMalusPacket.SABOTAGE_FLIP) {
                    detail = "Caméra retournée à 180°" + suffix;
                } else {
                    detail = "Vision floue/ondulée active" + suffix;
                }
                break;
            }
            case INVENTORY_LOSS: {
                detail = applyInventoryLoss(player, malus.param, random);
                break;
            }
            case AMBUSH: {
                detail = applyAmbush(player, malus.param, random);
                break;
            }
            case TRAP: {
                int sec = duration > 0 ? duration : 12;
                detail = applyTrap(player, malus.param, sec, random, serverTick);
                break;
            }
            case COMMAND: {
                detail = applyCustomCommand(server, player, malus.param);
                break;
            }
        }

        if (playSound) {
            player.playNotifySound(SoundEvents.ELDER_GUARDIAN_CURSE, SoundCategory.HOSTILE, 0.75F, 1.1F);
        }

        BingoNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new TriggerMalusPacket(title, detail, malus.iconItemId, duration, sabotageCode, false, fullRound)
        );

        return new AppliedMalusInfo(title, detail, duration, fullRound);
    }

    private static String formatEffectList(List<EffectSpec> effects) {
        if (effects == null || effects.isEmpty()) {
            return "Effet actif";
        }
        StringBuilder sb = new StringBuilder();
        for (EffectSpec spec : effects) {
            if (sb.length() > 0) {
                sb.append(" + ");
            }
            sb.append(new TranslationTextComponent(spec.effect.getDescriptionId()).getString());
            if (spec.amplifier > 0) {
                sb.append(" ").append(spec.amplifier + 1);
            }
        }
        return sb.toString();
    }

    private static String applyInventoryLoss(ServerPlayerEntity player, String param, Random random) {
        int stacksToRemove = 1;
        try {
            if (param != null && !param.trim().isEmpty()) {
                stacksToRemove = Math.max(1, Integer.parseInt(param.replaceAll("[^0-9]", "")));
            }
        } catch (NumberFormatException ignored) {
        }

        List<Integer> nonEmptySlots = new ArrayList<Integer>();
        for (int i = 0; i < player.inventory.items.size(); i++) {
            if (!player.inventory.items.get(i).isEmpty()) {
                nonEmptySlots.add(i);
            }
        }
        if (nonEmptySlots.isEmpty()) {
            return "Inventaire déjà vide — aucun stack perdu !";
        }

        StringBuilder lostDesc = new StringBuilder();
        int removed = 0;
        while (removed < stacksToRemove && !nonEmptySlots.isEmpty()) {
            int pickIdx = random.nextInt(nonEmptySlots.size());
            int slot = nonEmptySlots.remove(pickIdx);
            ItemStack stack = player.inventory.items.get(slot);
            if (!stack.isEmpty()) {
                if (lostDesc.length() > 0) {
                    lostDesc.append(", ");
                }
                lostDesc.append(stack.getCount()).append("× ").append(stack.getHoverName().getString());
                player.inventory.items.set(slot, ItemStack.EMPTY);
                removed++;
            }
        }
        player.inventory.setChanged();
        player.inventoryMenu.broadcastChanges();
        player.playNotifySound(SoundEvents.ITEM_BREAK, SoundCategory.PLAYERS, 1.0F, 0.85F);
        return "Stack supprimé : " + lostDesc.toString();
    }

    private static String applyAmbush(ServerPlayerEntity player, String param, Random random) {
        ServerWorld world = player.getLevel();
        String p = param == null ? "" : param.trim();
        BlockPos spawnPos = findSafeSpawnPos(world, player.blockPosition(), 3, random);

        if (p.isEmpty() || "RANDOM_AMBUSH".equalsIgnoreCase(p)) {
            int roll = random.nextInt(3);
            if (roll == 0) {
                spawnChargedCreeper(world, spawnPos);
                return "Un Creeper chargé est apparu à 3 blocs !";
            } else if (roll == 1) {
                spawnWitch(world, spawnPos);
                return "Une Sorcière hostile est apparue à 3 blocs !";
            } else {
                spawnSkeletonDuo(world, player.blockPosition(), random);
                return "Un duo de Squelettes est apparu à 3 blocs !";
            }
        } else if ("CHARGED_CREEPER".equalsIgnoreCase(p)) {
            spawnChargedCreeper(world, spawnPos);
            return "Un Creeper chargé est apparu à 3 blocs !";
        } else if ("WITCH".equalsIgnoreCase(p)) {
            spawnWitch(world, spawnPos);
            return "Une Sorcière hostile est apparue à 3 blocs !";
        } else if ("SKELETON_DUO".equalsIgnoreCase(p)) {
            spawnSkeletonDuo(world, player.blockPosition(), random);
            return "Un duo de Squelettes est apparu à 3 blocs !";
        } else {
            // Custom mob: "minecraft:zombie:3" ou "minecraft:blaze"
            String entityIdStr = p;
            int count = 1;
            int lastColon = p.lastIndexOf(':');
            if (lastColon > 0 && lastColon != p.indexOf(':')) {
                try {
                    count = Math.max(1, Math.min(8, Integer.parseInt(p.substring(lastColon + 1).trim())));
                    entityIdStr = p.substring(0, lastColon).trim();
                } catch (NumberFormatException ignored) {
                }
            }
            ResourceLocation rl = ResourceLocation.tryParse(entityIdStr);
            EntityType<?> type = rl != null ? ForgeRegistries.ENTITIES.getValue(rl) : null;
            if (type != null) {
                for (int i = 0; i < count; i++) {
                    BlockPos sp = findSafeSpawnPos(world, player.blockPosition(), 3, random);
                    Entity entity = type.create(world);
                    if (entity != null) {
                        entity.moveTo(sp.getX() + 0.5, sp.getY(), sp.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
                        world.addFreshEntity(entity);
                    }
                }
                return count + "× " + new TranslationTextComponent(type.getDescriptionId()).getString() + " apparu(s) à 3 blocs !";
            }
            spawnChargedCreeper(world, spawnPos);
            return "Embuscade : Creeper chargé à 3 blocs !";
        }
    }

    private static void spawnChargedCreeper(ServerWorld world, BlockPos pos) {
        CreeperEntity creeper = EntityType.CREEPER.create(world);
        if (creeper != null) {
            CompoundNBT nbt = new CompoundNBT();
            nbt.putBoolean("powered", true);
            creeper.readAdditionalSaveData(nbt);
            creeper.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
            world.addFreshEntity(creeper);
        }
    }

    private static void spawnWitch(ServerWorld world, BlockPos pos) {
        WitchEntity witch = EntityType.WITCH.create(world);
        if (witch != null) {
            witch.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
            world.addFreshEntity(witch);
        }
    }

    private static void spawnSkeletonDuo(ServerWorld world, BlockPos center, Random random) {
        for (int i = 0; i < 2; i++) {
            BlockPos pos = findSafeSpawnPos(world, center, 3, random);
            SkeletonEntity skeleton = EntityType.SKELETON.create(world);
            if (skeleton != null) {
                skeleton.setItemSlot(EquipmentSlotType.MAINHAND, new ItemStack(Items.BOW));
                skeleton.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
                world.addFreshEntity(skeleton);
            }
        }
    }

    private static BlockPos findSafeSpawnPos(ServerWorld world, BlockPos center, int radius, Random random) {
        for (int attempt = 0; attempt < 16; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            int dx = (int) Math.round(Math.cos(angle) * radius);
            int dz = (int) Math.round(Math.sin(angle) * radius);
            for (int dy = 1; dy >= -2; dy--) {
                BlockPos candidate = center.offset(dx, dy, dz);
                if (world.isEmptyBlock(candidate) && world.isEmptyBlock(candidate.above())) {
                    return candidate;
                }
            }
        }
        return center.offset(radius, 0, 0);
    }

    private static String applyTrap(ServerPlayerEntity player, String param, int cobwebSec, Random random, long serverTick) {
        ServerWorld world = player.getLevel();
        String p = param == null ? "" : param.trim().toUpperCase();
        boolean useAnvil;
        if ("ANVIL".equals(p)) {
            useAnvil = true;
        } else if ("COBWEB".equals(p)) {
            useAnvil = false;
        } else {
            useAnvil = random.nextBoolean();
        }

        BlockPos base = player.blockPosition();
        if (useAnvil) {
            int dropHeight = 8;
            for (int h = 2; h <= 8; h++) {
                if (!world.isEmptyBlock(base.above(h))) {
                    dropHeight = Math.max(2, h - 1);
                    break;
                }
            }
            double x = base.getX() + 0.5;
            double y = base.getY() + dropHeight + 0.2;
            double z = base.getZ() + 0.5;
            FallingBlockEntity anvil = new FallingBlockEntity(world, x, y, z, Blocks.ANVIL.defaultBlockState());
            anvil.setHurtsEntities(true);
            anvil.time = 1;
            world.addFreshEntity(anvil);
            world.playSound(null, base, SoundEvents.ANVIL_PLACE, SoundCategory.BLOCKS, 1.0F, 0.6F);
            return "Chute d'enclume juste au-dessus de votre tête !";
        } else {
            long expireTick = serverTick + (cobwebSec * 20L);
            int placed = 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dy = 0; dy <= 1; dy++) {
                        BlockPos pos = base.offset(dx, dy, dz);
                        BlockState existing = world.getBlockState(pos);
                        if (existing.isAir(world, pos) || existing.getMaterial().isReplaceable()) {
                            world.setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState());
                            TEMP_COBWEBS.add(new TemporaryBlock(world.dimension(), pos.immutable(), expireTick));
                            placed++;
                        }
                    }
                }
            }
            return "Piégé dans " + placed + " toiles d'araignée (" + cobwebSec + "s) !";
        }
    }

    private static String applyCustomCommand(MinecraftServer server, ServerPlayerEntity player, String rawCmds) {
        if (rawCmds == null || rawCmds.trim().isEmpty()) {
            return "Commande personnalisée exécutée !";
        }
        String[] commands = rawCmds.split(";");
        CommandSource source = server.createCommandSourceStack()
                .withSuppressedOutput()
                .withPermission(4)
                .withPosition(player.position())
                .withLevel(player.getLevel());

        for (String raw : commands) {
            String cmd = raw.trim();
            if (cmd.startsWith("/")) {
                cmd = cmd.substring(1);
            }
            if (cmd.isEmpty()) {
                continue;
            }
            cmd = cmd.replace("{player}", player.getScoreboardName())
                    .replace("{x}", String.valueOf((int) Math.floor(player.getX())))
                    .replace("{y}", String.valueOf((int) Math.floor(player.getY())))
                    .replace("{z}", String.valueOf((int) Math.floor(player.getZ())));
            server.getCommands().performCommand(source, cmd);
        }
        return "Effet personnalisé exécuté sur " + player.getScoreboardName() + " !";
    }
}
