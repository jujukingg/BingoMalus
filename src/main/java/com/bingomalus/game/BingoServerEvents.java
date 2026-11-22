package com.bingomalus.game;

import com.bingomalus.command.BingoCommands;
import com.bingomalus.config.BingoConfigManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Util;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.event.server.FMLServerStartingEvent;
import net.minecraftforge.fml.event.server.FMLServerStoppingEvent;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.server.ServerLifecycleHooks;

/**
 * Événements côté serveur uniquement (aucun import net.minecraft.client.*).
 */
public class BingoServerEvents {

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        BingoCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public void onServerStarting(FMLServerStartingEvent event) {
        BingoConfigManager.get().reload();
        BingoGameManager.get().resetOnServerLifecycle(event.getServer());
    }

    @SubscribeEvent
    public void onServerStopping(FMLServerStoppingEvent event) {
        BingoGameManager.get().resetOnServerLifecycle(event.getServer());
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            BingoGameManager.get().tick(server);
        }
    }

    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getPlayer() instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) event.getPlayer();
            if (player.getServer() != null) {
                // Auto-OP DevPlayer1 uniquement en environnement de développement
                if (!FMLEnvironment.production) {
                    MinecraftServer srv = player.getServer();
                    if ("DevPlayer1".equalsIgnoreCase(player.getGameProfile().getName())) {
                        if (!srv.getPlayerList().isOp(player.getGameProfile())) {
                            srv.getPlayerList().op(player.getGameProfile());
                        }
                        srv.getPlayerList().sendPlayerPermissionLevel(player);
                        srv.getCommands().sendCommands(player);
                        player.sendMessage(new StringTextComponent(
                                TextFormatting.GOLD + "[BingoMalus Dev] " + TextFormatting.GREEN
                                        + "Connecté en tant que " + TextFormatting.YELLOW + "DevPlayer1 (ADMIN / OP)"
                        ), Util.NIL_UUID);
                    } else {
                        player.sendMessage(new StringTextComponent(
                                TextFormatting.GOLD + "[BingoMalus Dev] " + TextFormatting.GRAY
                                        + "Connecté en tant que " + TextFormatting.WHITE + player.getScoreboardName() + " (Joueur)"
                        ), Util.NIL_UUID);
                    }
                }
                BingoGameManager.get().onPlayerLogin(player.getServer(), player);
            }
        }
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getPlayer() instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) event.getPlayer();
            if (player.getServer() != null) {
                BingoGameManager.get().onPlayerRespawn(player.getServer(), player);
            }
        }
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        Entity dead = event.getEntity();
        if (dead instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) dead;
            if (player.getServer() != null) {
                BingoGameManager.get().onPlayerDeath(player.getServer(), player);
            }
            return;
        }
        Entity killer = event.getSource() != null ? event.getSource().getEntity() : null;
        if (killer instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) killer;
            if (player.getServer() != null) {
                BingoGameManager.get().onEntityKilled(player.getServer(), player, dead);
            }
        }
    }

    @SubscribeEvent
    public void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (event.getPlayer() instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) event.getPlayer();
            if (BingoGameManager.get().isItemBlockedByActiveRule(player, player.getMainHandItem())) {
                event.setNewSpeed(0.0F);
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) event.getPlayer();
            if (BingoGameManager.get().isItemBlockedByActiveRule(player, player.getMainHandItem())) {
                event.setCanceled(true);
                return;
            }
            if (player.getServer() != null) {
                BingoGameManager.get().onBlockMined(player.getServer(), player, event.getState().getBlock());
            }
        }
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getPlayer() instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) event.getPlayer();
            if (BingoGameManager.get().isBlockInteractBlockedByActiveRule(
                    player, event.getWorld().getBlockState(event.getPos()), event.getItemStack())) {
                event.setCanceled(true);
                player.inventoryMenu.broadcastChanges();
            }
        }
    }

    @SubscribeEvent
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getPlayer() instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) event.getPlayer();
            if (BingoGameManager.get().isItemBlockedByActiveRule(player, event.getItemStack())) {
                event.setCanceled(true);
                player.inventoryMenu.broadcastChanges();
            }
        }
    }

    @SubscribeEvent
    public void onItemUseStart(LivingEntityUseItemEvent.Start event) {
        if (event.getEntityLiving() instanceof ServerPlayerEntity && !event.getItem().isEmpty()) {
            ServerPlayerEntity player = (ServerPlayerEntity) event.getEntityLiving();
            if (BingoGameManager.get().isItemBlockedByActiveRule(player, event.getItem())) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public void onAttackEntity(AttackEntityEvent event) {
        if (event.getPlayer() instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) event.getPlayer();
            if (BingoGameManager.get().isItemBlockedByActiveRule(player, player.getMainHandItem())) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntityLiving() instanceof ServerPlayerEntity && event.getAmount() > 0.0F) {
            ServerPlayerEntity player = (ServerPlayerEntity) event.getEntityLiving();
            float mult = BingoGameManager.get().getActiveRuleDamageMultiplier(player);
            if (mult > 1.0F) {
                event.setAmount(event.getAmount() * mult);
            }
            BingoGameManager.get().onPlayerHurt(player);
        }
    }

    @SubscribeEvent
    public void onItemFinished(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntityLiving() instanceof ServerPlayerEntity && !event.getItem().isEmpty()) {
            ServerPlayerEntity player = (ServerPlayerEntity) event.getEntityLiving();
            if (player.getServer() != null && event.getItem().isEdible()) {
                BingoGameManager.get().onItemEaten(player.getServer(), player, event.getItem().getItem());
            }
        }
    }
}
