package com.bingomalus.client;

import com.bingomalus.client.gui.BingoMenuScreen;
import com.bingomalus.model.GamePhase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SimpleSound;
import net.minecraft.util.MovementInput;
import net.minecraft.util.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

@OnlyIn(Dist.CLIENT)
public class ClientEvents {
    private int clientTickCounter = 0;

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (BingoKeyBindings.OPEN_MENU != null && BingoKeyBindings.OPEN_MENU.consumeClick()) {
            if (mc.screen == null) {
                mc.setScreen(new BingoMenuScreen());
            } else if (mc.screen instanceof BingoMenuScreen) {
                mc.setScreen(null);
            }
        }
    }

    @SubscribeEvent
    public void onMovementInput(InputUpdateEvent event) {
        ClientBingoState state = ClientBingoState.get();
        MovementInput input = event.getMovementInput();
        if (state.isControlsInverted()) {
            input.leftImpulse = -input.leftImpulse;
            boolean prevLeft = input.left;
            input.left = input.right;
            input.right = prevLeft;
        }
        if (state.isJumpBlocked()) {
            input.jumping = false;
        }
        if (state.isSneakForced()) {
            input.shiftKeyDown = true;
            if (!event.getPlayer().isCrouching()) {
                input.forwardImpulse *= 0.3F;
                input.leftImpulse *= 0.3F;
            }
        }
    }

    @SubscribeEvent
    public void onClientLogout(ClientPlayerNetworkEvent.LoggedOutEvent event) {
        ClientBingoState.get().resetAll();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientBingoState state = ClientBingoState.get();

        // Blocage sprint dès START du tick pour éviter tout tremblement de FOV
        if (event.phase == TickEvent.Phase.START) {
            if (mc.player != null && state.isSprintBlocked()) {
                mc.options.keySprint.setDown(false);
                if (mc.player.isSprinting()) {
                    mc.player.setSprinting(false);
                }
            }
            return;
        }

        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        if (mc.level == null || mc.player == null) {
            if (state.hasActiveSabotage()) {
                state.clearSabotage();
            }
            return;
        }

        // Maintien du shader client même si le joueur change de vue (F5) ou respawn (vérifié toutes les 15 ticks)
        clientTickCounter++;
        if (clientTickCounter % 15 == 0 && state.hasActiveSabotage()
                && (state.activeSabotageCode == com.bingomalus.network.TriggerMalusPacket.SABOTAGE_WOBBLE
                || state.activeSabotageCode == com.bingomalus.network.TriggerMalusPacket.SABOTAGE_FLIP)) {
            ClientShaderHelper.ensureShaderActive(state.activeSabotageCode);
        }

        // Progression fluide du chrono de manche entre deux syncs serveur (décompte ou compteur ∞)
        if (state.phase == GamePhase.ROUND_ACTIVE) {
            if (state.totalRoundTicks <= 0) {
                state.remainingTicks++;
            } else if (state.remainingTicks > 0) {
                state.remainingTicks--;
            }
        }

        // Blocage sprint côté client si malus NO_SPRINT actif
        if (state.isSprintBlocked() && mc.player.isSprinting()) {
            mc.player.setSprinting(false);
        }

        // Décrément sabotage client (uniquement pour les sabotages à durée limitée)
        if (!state.sabotageFullRound && state.sabotageTicksRemaining > 0) {
            state.sabotageTicksRemaining--;
            if (state.sabotageTicksRemaining <= 0) {
                state.clearSabotage();
            }
        }

        // Décrément puce compacte Malus actif
        if (!state.activeChipFullRound && state.activeChipTicksRemaining > 0) {
            state.activeChipTicksRemaining--;
            if (state.activeChipTicksRemaining <= 0) {
                state.activeChipName = "";
            }
        }

        // Décrément bannière d'alerte Top-Center
        if (state.bannerVisible && state.bannerTicksRemaining > 0) {
            state.bannerTicksRemaining--;
            if (state.bannerTicksRemaining <= 0) {
                state.bannerVisible = false;
            }
        }

        // Progression et sons de la roue synchronisée
        if (state.wheelActive) {
            state.wheelElapsedTicks++;
            int defiLockTick = (int) (state.wheelTotalTicks * 0.68F);
            int malusLockTick = (int) (state.wheelTotalTicks * 0.84F);

            if (state.wheelElapsedTicks >= defiLockTick && !state.wheelDefiLockedSoundPlayed) {
                state.wheelDefiLockedSoundPlayed = true;
                mc.getSoundManager().play(SimpleSound.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.15F, 0.85F));
            }
            if (state.wheelElapsedTicks >= malusLockTick && !state.wheelMalusLockedSoundPlayed) {
                state.wheelMalusLockedSoundPlayed = true;
                mc.getSoundManager().play(SimpleSound.forUI(SoundEvents.PLAYER_LEVELUP, 1.0F, 0.9F));
            }
            if (state.wheelElapsedTicks >= state.wheelTotalTicks + 14) {
                state.wheelActive = false;
            }
        }
    }
}
