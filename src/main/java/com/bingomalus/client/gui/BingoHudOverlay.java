package com.bingomalus.client.gui;

import com.bingomalus.client.ClientBingoState;
import com.bingomalus.model.ChallengeDefinition;
import com.bingomalus.model.GamePhase;
import com.bingomalus.model.MalusDefinition;
import com.bingomalus.model.PlayerStatusSnapshot;
import com.bingomalus.network.TriggerMalusPacket;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;
import java.util.UUID;

/**
 * Rendu du HUD BingoMalus avec textures pixel-art (widgets.png) et animations 60+ FPS :
 *  - Slide-in fluide du HUD au démarrage de partie
 *  - Item cible flottant + pop-scale lors d'un nouveau défi
 *  - Barre de progression sub-tick fluide + défilement continu des rayures critiques < 30s
 *  - Bannière d'alerte Top-Center avec entrée élastique, micro-shake sur Malus et sortie douce
 *  - Vignette multi-couches pulsante lors d'un Sabotage Client
 */
@OnlyIn(Dist.CLIENT)
public class BingoHudOverlay {

    private static final int HUD_X_TARGET = 8;
    private static final int HUD_Y = 8;
    private static final int HUD_W = 170;

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }

        ClientBingoState state = ClientBingoState.get();
        MatrixStack ms = event.getMatrixStack();
        float partial = event.getPartialTicks();
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();

        if (state.hasActiveSabotage()) {
            renderSabotageEffects(ms, mc.font, state, screenW, screenH);
        }

        if (!mc.options.renderDebug && state.phase != GamePhase.IDLE) {
            renderMainHud(ms, mc, state, partial);
        }

        if (state.bannerVisible && state.bannerTicksRemaining > 0) {
            renderAlertBanner(ms, mc.font, state, screenW, partial);
        }

        RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();
    }

    private void renderMainHud(MatrixStack ms, Minecraft mc, ClientBingoState state, float partial) {
        FontRenderer font = mc.font;
        long nowMs = System.currentTimeMillis();

        // Slide-in fluide depuis la gauche sur 380ms
        float appearT = state.hudAppearTimeMs > 0L
                ? Math.min(1.0F, (nowMs - state.hudAppearTimeMs) / 380.0F) : 1.0F;
        float appearEase = 1.0F - (float) Math.pow(1.0 - appearT, 3.0);
        int hudX = Math.round(-HUD_W + (HUD_X_TARGET + HUD_W) * appearEase);

        // Interpolation fluide du timer (60+ FPS) ou mode sans limite (totalRoundTicks == 0)
        boolean isUnlimited = state.totalRoundTicks <= 0;
        float smoothTicks = Math.max(0.0F, state.remainingTicks - partial);
        int remSeconds = isUnlimited
                ? Math.max(0, state.remainingTicks / 20)
                : (int) Math.ceil(state.remainingTicks / 20.0);
        float ratio = isUnlimited
                ? 1.0F
                : (state.totalRoundTicks > 0
                        ? Math.max(0.0F, Math.min(1.0F, smoothTicks / (float) state.totalRoundTicks))
                        : 0.0F);

        boolean isActive = state.phase == GamePhase.ROUND_ACTIVE;
        boolean isCrit = isActive && !isUnlimited && remSeconds <= 30;
        boolean isWarn = isActive && !isUnlimited && !isCrit && ratio <= 0.5F;
        double critPulse = 0.5 + 0.5 * Math.sin(nowMs / 130.0);
        boolean blinkOn = critPulse > 0.45;

        List<PlayerStatusSnapshot> players = state.players;
        int shownPlayers = Math.min(4, players.size());
        UUID selfId = mc.player != null ? mc.player.getUUID() : null;
        PlayerStatusSnapshot selfOutsideTop4 = null;
        if (selfId != null && players.size() > 4) {
            for (int i = 4; i < players.size(); i++) {
                if (selfId.equals(players.get(i).uuid)) {
                    selfOutsideTop4 = players.get(i);
                    break;
                }
            }
        }
        int scoreRows = shownPlayers + (selfOutsideTop4 != null ? 1 : 0);
        int hudH = 117 + (scoreRows > 0 ? 15 + scoreRows * 11 : 14);

        // Halo rouge pulsant externe en état critique < 30s
        if (isCrit) {
            int glowA = (int) (30 + critPulse * 75);
            int glowCol = (glowA << 24) | 0xFF3B3B;
            AbstractGui.fill(ms, hudX - 2, HUD_Y - 2, hudX + HUD_W + 2, HUD_Y + hudH + 2, glowCol);
        }

        int panelTexU = (isCrit && blinkOn) ? HudColors.PANEL_CRIMSON_U : HudColors.PANEL_OBSIDIAN_U;
        HudColors.drawTexturedPanel(ms, hudX, HUD_Y, HUD_W, hudH, panelTexU);

        // Header
        AbstractGui.fill(ms, hudX + 3, HUD_Y + 3, hudX + HUD_W - 3, HUD_Y + 18, HudColors.HEADER_BG);
        AbstractGui.fill(ms, hudX + 3, HUD_Y + 18, hudX + HUD_W - 3, HUD_Y + 19, HudColors.DIVIDER);
        HudColors.drawIcon(ms, HudColors.ICON_STAR, hudX + 6, HUD_Y + 5, 10);
        font.drawShadow(ms, "BINGO MALUS", hudX + 18, HUD_Y + 7, HudColors.GOLD_TEXT);

        String roundTxt = "#" + state.roundNumber + " [B]";
        font.drawShadow(ms, roundTxt, hudX + HUD_W - 7 - font.width(roundTxt), HUD_Y + 7, HudColors.MUTED_TEXT);

        // Slot texturé Item Cible (32x32) avec animation flottante + pop-in sur nouveau défi
        int slotX = hudX + 6;
        int slotY = HUD_Y + 23;
        HudColors.drawSlot32(ms, slotX, slotY, isActive);

        ChallengeDefinition challenge = state.currentChallenge;
        if (challenge != null) {
            ItemStack iconStack = HudColors.resolveIconStack(challenge.iconItemId);
            float popBoost = 0.0F;
            if (state.challengePopTimeMs > 0L) {
                float popT = (nowMs - state.challengePopTimeMs) / 420.0F;
                if (popT >= 0.0F && popT < 1.0F) {
                    popBoost = 0.35F * (float) Math.sin(popT * Math.PI);
                }
            }
            float bobY = isActive ? (float) Math.sin(nowMs / 340.0) * 1.2F : 0.0F;
            float itemScale = 1.5F + popBoost;
            float half = 8.0F * itemScale;
            HudColors.drawScaledItem(iconStack, slotX + 16.0F - half, slotY + 16.0F - half + bobY, itemScale);
        }

        int infoX = slotX + 37;
        int maxTextW = hudX + HUD_W - 7 - infoX;

        if (state.phase == GamePhase.WAITING_ADMIN) {
            font.drawShadow(ms, "EN ATTENTE ADMIN", infoX, slotY + 1, HudColors.AMBER_WARN);
            String waitMsg = state.localPlayerIsOp ? "/bingo spin ou [B]" : "Prochaine roue...";
            font.drawShadow(ms, HudColors.trimToWidth(font, waitMsg, maxTextW), infoX, slotY + 12, HudColors.WHITE_TEXT);
            font.drawShadow(ms, "PAUSE", infoX, slotY + 23, HudColors.MUTED_TEXT);
        } else if (state.phase == GamePhase.SPINNING) {
            font.drawShadow(ms, "TIRAGE EN COURS", infoX, slotY + 1, HudColors.GOLD_TEXT);
            font.drawShadow(ms, "La roue tourne...", infoX, slotY + 12, HudColors.WHITE_TEXT);
            font.drawShadow(ms, "SYNCHRONISE", infoX, slotY + 23, HudColors.CYAN_PILL_TEXT);
        } else if (challenge != null) {
            String typeLabel = challenge.type.getShortLabel();
            int pillW = font.width(typeLabel) + 6;
            AbstractGui.fill(ms, infoX, slotY, infoX + pillW, slotY + 9, HudColors.CYAN_PILL_BG);
            font.drawShadow(ms, typeLabel, infoX + 3, slotY + 1, HudColors.CYAN_PILL_TEXT);

            if (challenge.count > 1 && selfId != null) {
                int myProg = 0;
                for (PlayerStatusSnapshot p : players) {
                    if (selfId.equals(p.uuid)) {
                        myProg = p.progress;
                        break;
                    }
                }
                font.drawShadow(ms, myProg + "/" + challenge.count, infoX + pillW + 5, slotY + 1, HudColors.GOLD_TEXT);
            }

            font.drawShadow(ms, HudColors.trimToWidth(font, challenge.title, maxTextW), infoX, slotY + 12, HudColors.WHITE_TEXT);

            if (isCrit) {
                HudColors.drawIcon(ms, HudColors.ICON_WARNING, infoX, slotY + 22, 9);
                font.drawShadow(ms, blinkOn ? "CRITIQUE < 30s" : "CRITIQUE !", infoX + 11, slotY + 23, HudColors.RED_TEXT);
            } else if (isWarn) {
                font.drawShadow(ms, "DEPECHEZ-VOUS", infoX, slotY + 23, HudColors.AMBER_WARN);
            } else {
                font.drawShadow(ms, "EN COURS", infoX, slotY + 23, HudColors.GREEN_OK);
            }
        }

        // Bandeau "MALUS DE LA MANCHE" intégré
        int malusY = HUD_Y + 59;
        AbstractGui.fill(ms, hudX + 6, malusY, hudX + HUD_W - 6, malusY + 20, HudColors.ROUND_MALUS_BG);
        HudColors.drawBorderOnly(ms, hudX + 6, malusY, HUD_W - 12, 20, HudColors.RED_CRIT_DARK);

        MalusDefinition roundMalus = state.currentMalus;
        if (roundMalus != null) {
            ItemStack mIcon = HudColors.resolveIconStack(roundMalus.iconItemId);
            HudColors.drawScaledItem(mIcon, hudX + 9, malusY + 2, 1.0F);
            String badge = roundMalus.getDurationBadge();
            int bW = font.width(badge);
            int mNameMaxW = HUD_W - 44 - bW;
            font.drawShadow(ms, "MALUS :", hudX + 28, malusY + 2, HudColors.RED_SOFT_TEXT);
            font.drawShadow(ms, HudColors.trimToWidth(font, roundMalus.name, mNameMaxW),
                    hudX + 28, malusY + 11, HudColors.RED_TEXT);
            font.drawShadow(ms, badge, hudX + HUD_W - 10 - bW, malusY + 6, HudColors.GOLD_TEXT);
        } else {
            font.drawShadow(ms, "MALUS : En attente...", hudX + 10, malusY + 6, HudColors.MUTED_TEXT);
        }

        // Chrono + Barre de progression texturée fluide (rayures animées à 60 FPS en critique)
        int timerY = HUD_Y + 83;
        HudColors.drawIcon(ms, HudColors.ICON_CLOCK, hudX + 6, timerY - 1, 9);
        font.drawShadow(ms, "TEMPS", hudX + 17, timerY, HudColors.MUTED_TEXT);
        String timeStr;
        if (!isActive) {
            timeStr = isUnlimited ? "∞" : "--:--";
        } else if (isUnlimited) {
            timeStr = "∞ " + HudColors.formatTime(remSeconds);
        } else {
            timeStr = isCrit ? HudColors.formatTime(remSeconds) + " !" : HudColors.formatTime(remSeconds);
        }
        int timeCol = isUnlimited
                ? HudColors.CYAN_PILL_TEXT
                : (isCrit ? (blinkOn ? HudColors.RED_TEXT : 0xFF992222)
                        : (isWarn ? HudColors.AMBER_WARN : HudColors.GREEN_OK));
        font.drawShadow(ms, timeStr, hudX + HUD_W - 7 - font.width(timeStr), timerY, timeCol);

        boolean stripeFrame = ((nowMs / 120L) % 2L) == 0L;
        HudColors.drawTexturedProgressBar(ms, hudX + 6, timerY + 11, isActive ? ratio : 0.0F, isWarn, isCrit, stripeFrame);

        // Reflet lumineux animé qui balaie doucement la barre verte/ambre
        if (isActive && !isCrit && ratio > 0.05F) {
            int barFillW = Math.round(154.0F * ratio);
            int sweepX = (int) ((nowMs / 18L) % (barFillW + 30)) - 15;
            if (sweepX >= 0 && sweepX < barFillW - 8) {
                AbstractGui.fill(ms, hudX + 8 + sweepX, timerY + 13, hudX + 16 + sweepX, timerY + 15, 0x44FFFFFF);
            }
        }

        // Classement en direct
        int sbY = HUD_Y + 110;
        AbstractGui.fill(ms, hudX + 4, sbY, hudX + HUD_W - 4, sbY + 1, HudColors.DIVIDER);
        font.drawShadow(ms, "CLASSEMENT", hudX + 6, sbY + 4, HudColors.MUTED_TEXT);
        String goalStr = "Obj: " + state.targetScore + " pts";
        font.drawShadow(ms, goalStr, hudX + HUD_W - 7 - font.width(goalStr), sbY + 4, HudColors.GOLD_ACCENT);

        int rowY = sbY + 16;
        for (int i = 0; i < shownPlayers; i++) {
            drawScoreRow(ms, font, hudX, players.get(i), i + 1, selfId, state.targetScore, rowY);
            rowY += 11;
        }
        if (selfOutsideTop4 != null) {
            int rank = players.indexOf(selfOutsideTop4) + 1;
            drawScoreRow(ms, font, hudX, selfOutsideTop4, rank, selfId, state.targetScore, rowY);
        }

        // Puce compacte "Malus actif" texturée sous le HUD
        if (state.hasActiveChip()) {
            int chipY = HUD_Y + hudH + 4;
            int chipH = 22;
            HudColors.drawTexturedPanel(ms, hudX, chipY, HUD_W, chipH, HudColors.PANEL_CRIMSON_U);
            HudColors.drawIcon(ms, HudColors.ICON_SKULL, hudX + 6, chipY + 5, 10);
            String badgeTxt = state.activeChipFullRound
                    ? "MANCHE"
                    : ((int) Math.ceil(state.activeChipTicksRemaining / 20.0) + "s");
            int badgeW = font.width(badgeTxt);
            String chipTxt = HudColors.trimToWidth(font, state.activeChipName, HUD_W - 28 - badgeW);
            font.drawShadow(ms, chipTxt, hudX + 18, chipY + 6, HudColors.RED_SOFT_TEXT);
            font.drawShadow(ms, badgeTxt, hudX + HUD_W - 7 - badgeW, chipY + 6, HudColors.RED_TEXT);

            float chipRatio;
            if (state.activeChipFullRound) {
                chipRatio = isActive ? ratio : 0.0F;
            } else {
                float smoothChip = Math.max(0.0F, state.activeChipTicksRemaining - partial);
                chipRatio = state.activeChipTotalTicks > 0 ? smoothChip / (float) state.activeChipTotalTicks : 0.0F;
            }
            int chipFill = (int) ((HUD_W - 10) * Math.max(0.0F, Math.min(1.0F, chipRatio)));
            AbstractGui.fill(ms, hudX + 5, chipY + chipH - 5, hudX + HUD_W - 5, chipY + chipH - 3, 0xFF2E0910);
            AbstractGui.fill(ms, hudX + 5, chipY + chipH - 5, hudX + 5 + chipFill, chipY + chipH - 3, HudColors.RED_CRIT);
        }
    }

    private void drawScoreRow(MatrixStack ms, FontRenderer font, int hudX, PlayerStatusSnapshot p,
                              int rank, UUID selfId, int targetScore, int y) {
        boolean isMe = selfId != null && selfId.equals(p.uuid);
        if (isMe) {
            AbstractGui.fill(ms, hudX + 5, y - 1, hudX + HUD_W - 5, y + 9, HudColors.SELF_ROW_TINT);
            AbstractGui.fill(ms, hudX + 5, y - 1, hudX + 7, y + 9, HudColors.GOLD_TEXT);
        }

        if (rank == 1) {
            HudColors.drawIcon(ms, HudColors.ICON_CROWN, hudX + 8, y - 1, 9);
        } else {
            int rankCol = rank == 2 ? HudColors.SILVER_TEXT : (rank == 3 ? HudColors.BRONZE_TEXT : HudColors.MUTED_TEXT);
            font.drawShadow(ms, "#" + rank, hudX + 8, y, rankCol);
        }

        String scoreStr = p.score + "/" + targetScore;
        int scoreW = font.width(scoreStr);
        font.drawShadow(ms, scoreStr, hudX + HUD_W - 7 - scoreW, y, HudColors.GREEN_OK);

        int maxPips = Math.min(5, targetScore);
        int pipsTotalW = maxPips * 4 + 3;
        int pipsStartX = hudX + HUD_W - 7 - scoreW - pipsTotalW;
        for (int i = 0; i < maxPips; i++) {
            int filledCount = targetScore <= 5 ? p.score : (int) Math.floor((p.score * 5.0) / targetScore);
            int pipCol = i < filledCount
                    ? (rank == 1 ? HudColors.GOLD_TEXT : HudColors.GREEN_OK)
                    : 0xFF232736;
            AbstractGui.fill(ms, pipsStartX + i * 4, y + 2, pipsStartX + i * 4 + 3, y + 7, pipCol);
        }

        int nameMaxW = Math.max(30, pipsStartX - (hudX + 23) - 4);
        font.drawShadow(ms, HudColors.trimToWidth(font, p.name, nameMaxW), hudX + 23, y, HudColors.WHITE_TEXT);
    }

    private void renderAlertBanner(MatrixStack ms, FontRenderer font, ClientBingoState state, int screenW, float partial) {
        int bw = 252;
        int bh = 46;

        float remSmooth = Math.max(0.0F, state.bannerTicksRemaining - partial);
        float elapsed = state.bannerTotalTicks - remSmooth;

        // Entrée élastique (0..9 ticks) & sortie glissée vers le haut (dernières 8 ticks)
        float slideY;
        if (elapsed < 9.0F) {
            float t = elapsed / 9.0F;
            float c1 = 1.70158F, c3 = c1 + 1.0F, x = t - 1.0F;
            float back = 1.0F + c3 * x * x * x + c1 * x * x;
            slideY = -bh + (12 + bh) * back;
        } else if (remSmooth < 8.0F) {
            float t = remSmooth / 8.0F;
            slideY = -bh + (12 + bh) * (t * t);
        } else {
            slideY = 12.0F;
        }

        // Micro-shake horizontal dramatique lors du déclenchement d'un Malus !
        float shakeX = 0.0F;
        if (!state.bannerPositive && elapsed < 8.0F) {
            float amp = (1.0F - elapsed / 8.0F) * 3.0F;
            shakeX = (float) Math.sin(elapsed * 5.0F) * amp;
        }

        int bx = Math.round((screenW - bw) / 2.0F + shakeX);
        int by = Math.round(slideY);

        HudColors.drawTexturedPanel(ms, bx, by, bw, bh,
                state.bannerPositive ? HudColors.PANEL_EMERALD_U : HudColors.PANEL_CRIMSON_U);

        int iconX = bx + 9;
        int iconY = by + 9;
        HudColors.drawBannerSlot24(ms, iconX, iconY, state.bannerPositive);
        HudColors.drawScaledItem(HudColors.resolveIconStack(state.bannerIconId), iconX + 4, iconY + 4, 1.0F);

        String badge = state.bannerBadge;
        int badgeW = font.width(badge) + 8;
        int badgeX = bx + bw - 9 - badgeW;
        AbstractGui.fill(ms, badgeX, by + 13, badgeX + badgeW, by + 27, 0xAA000000);
        HudColors.drawBorderOnly(ms, badgeX, by + 13, badgeW, 14,
                state.bannerPositive ? HudColors.GREEN_DARK : HudColors.RED_CRIT_DARK);
        font.drawShadow(ms, badge, badgeX + 4, by + 16, state.bannerPositive ? HudColors.GREEN_OK : HudColors.GOLD_TEXT);

        int textX = iconX + 29;
        int textMaxW = Math.max(40, badgeX - textX - 5);
        HudColors.drawIcon(ms, state.bannerPositive ? HudColors.ICON_STAR : HudColors.ICON_WARNING, textX, by + 5, 9);
        String cleanKicker = state.bannerKicker.replace("⚠ ", "").replace("★ ", "");
        font.drawShadow(ms, HudColors.trimToWidth(font, cleanKicker, textMaxW - 12),
                textX + 11, by + 6, state.bannerPositive ? HudColors.GREEN_OK : HudColors.RED_TEXT);
        font.drawShadow(ms, HudColors.trimToWidth(font, state.bannerTitle, textMaxW),
                textX, by + 17, HudColors.WHITE_TEXT);
        font.drawShadow(ms, HudColors.trimToWidth(font, state.bannerDesc, textMaxW),
                textX, by + 28, 0xFFD1D5DB);

        // Barre de décroissance fluide à 60 FPS
        float prog = state.bannerTotalTicks > 0 ? Math.max(0.0F, Math.min(1.0F, remSmooth / (float) state.bannerTotalTicks)) : 0.0F;
        int barW = Math.round((bw - 14) * prog);
        AbstractGui.fill(ms, bx + 7, by + bh - 6, bx + bw - 7, by + bh - 4, 0x99000000);
        AbstractGui.fill(ms, bx + 7, by + bh - 6, bx + 7 + barW, by + bh - 4,
                state.bannerPositive ? HudColors.GREEN_OK : HudColors.RED_CRIT);
    }

    private void renderSabotageEffects(MatrixStack ms, FontRenderer font, ClientBingoState state, int screenW, int screenH) {
        double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 220.0);

        // Vignette multi-couches douce & pulsante sur les 4 bords de l'écran
        int layers = 5;
        int step = 5;
        for (int l = 0; l < layers; l++) {
            float falloff = 1.0F - (float) l / (float) layers;
            int alpha = (int) ((28 + pulse * 42) * falloff * falloff);
            int col = (alpha << 24) | 0xDC2626;
            int inset = l * step;
            AbstractGui.fill(ms, inset, inset, screenW - inset, inset + step, col);
            AbstractGui.fill(ms, inset, screenH - inset - step, screenW - inset, screenH - inset, col);
            AbstractGui.fill(ms, inset, inset + step, inset + step, screenH - inset - step, col);
            AbstractGui.fill(ms, screenW - inset - step, inset + step, screenW - inset, screenH - inset - step, col);
        }

        int remSec = (int) Math.ceil(state.sabotageTicksRemaining / 20.0);
        String msg;
        int icon;
        if (state.activeSabotageCode == TriggerMalusPacket.SABOTAGE_INVERT) {
            msg = "CONTROLES GAUCHE / DROITE INVERSES (" + remSec + "s)";
            icon = HudColors.ICON_INVERT;
        } else if (state.activeSabotageCode == TriggerMalusPacket.SABOTAGE_FLIP) {
            msg = "CAMERA RETOURNEE — SABOTAGE (" + remSec + "s)";
            icon = HudColors.ICON_WARNING;
        } else {
            msg = "VISION TROUBLEE — SABOTAGE (" + remSec + "s)";
            icon = HudColors.ICON_WARNING;
        }

        int tw = font.width(msg) + 26;
        int x = (screenW - tw) / 2;
        int y = screenH - 60 + (int) Math.round(Math.sin(System.currentTimeMillis() / 190.0) * 1.2);
        HudColors.drawTexturedPanel(ms, x, y, tw, 18, HudColors.PANEL_CRIMSON_U);
        HudColors.drawIcon(ms, icon, x + 6, y + 4, 10);
        font.drawShadow(ms, msg, x + 19, y + 5, pulse > 0.35 ? HudColors.RED_TEXT : HudColors.RED_SOFT_TEXT);
    }
}
