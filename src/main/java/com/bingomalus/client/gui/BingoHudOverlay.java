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
import net.minecraft.potion.EffectInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;
import java.util.UUID;

/**
 * Rendu du HUD BingoMalus compact, adaptatif (plein écran / échelle GUI) et placé en HAUT À DROITE
 * pour ne jamais masquer le chat ni encombrer l'écran :
 *  - Échelle adaptative automatique selon la hauteur de l'écran (compact en plein écran)
 *  - Décalage automatique sous les icônes de potions vanilla actives
 *  - Suppression du doublon de bandeau malus
 *  - Bannière d'alerte Top-Center avec entrée élastique + micro-shake
 *  - Vignette multi-couches pulsante lors d'un Sabotage Client
 */
@OnlyIn(Dist.CLIENT)
public class BingoHudOverlay {

    private static final int HUD_MARGIN_RIGHT = 6;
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

        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        if (state.hasActiveSabotage()) {
            renderSabotageEffects(ms, mc.font, state, screenW, screenH);
        }

        if (!state.wheelActive && !mc.options.renderDebug && state.phase != GamePhase.IDLE) {
            renderMainHud(ms, mc, state, screenW, screenH, partial);
        }

        if (!state.wheelActive && state.bannerVisible && state.bannerTicksRemaining > 0) {
            renderAlertBanner(ms, mc.font, state, screenW, partial);
        }

        RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
    }

    private float computeHudScale(int screenW, int screenH) {
        if (screenH <= 290 || screenW <= 500) {
            return 0.66F;
        }
        if (screenH <= 370 || screenW <= 660) {
            return 0.74F;
        }
        return 0.82F;
    }

    private int computeTopRightBaseY(Minecraft mc) {
        int baseY = 6;
        if (mc.player != null && !mc.player.getActiveEffects().isEmpty()) {
            boolean hasBeneficial = false;
            boolean hasHarmful = false;
            for (EffectInstance eff : mc.player.getActiveEffects()) {
                if (eff.showIcon()) {
                    if (eff.getEffect().isBeneficial()) {
                        hasBeneficial = true;
                    } else {
                        hasHarmful = true;
                    }
                }
            }
            if (hasHarmful) {
                baseY = 54;
            } else if (hasBeneficial) {
                baseY = 28;
            }
        }
        return baseY;
    }

    private void renderMainHud(MatrixStack ms, Minecraft mc, ClientBingoState state,
                               int screenW, int screenH, float partial) {
        FontRenderer font = mc.font;
        long nowMs = System.currentTimeMillis();
        float hudScale = computeHudScale(screenW, screenH);

        // Slide-in fluide depuis la droite sur 360ms
        float appearT = state.hudAppearTimeMs > 0L
                ? Math.min(1.0F, (nowMs - state.hudAppearTimeMs) / 360.0F) : 1.0F;
        float appearEase = 1.0F - (float) Math.pow(1.0 - appearT, 3.0);

        float scaledW = HUD_W * hudScale;
        float targetX = screenW - scaledW - HUD_MARGIN_RIGHT;
        float originX = screenW + (targetX - screenW) * appearEase;
        float originY = computeTopRightBaseY(mc);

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
        int shownPlayers = Math.min(3, players.size());
        UUID selfId = mc.player != null ? mc.player.getUUID() : null;
        PlayerStatusSnapshot selfOutsideTop = null;
        if (selfId != null && players.size() > 3) {
            for (int i = 3; i < players.size(); i++) {
                if (selfId.equals(players.get(i).uuid)) {
                    selfOutsideTop = players.get(i);
                    break;
                }
            }
        }
        int scoreRows = shownPlayers + (selfOutsideTop != null ? 1 : 0);
        int hudH = 104 + (scoreRows > 0 ? 11 + scoreRows * 10 : 8);

        ms.pushPose();
        ms.translate(originX, originY, 0.0D);
        ms.scale(hudScale, hudScale, 1.0F);

        // Halo rouge pulsant externe en état critique < 30s
        if (isCrit) {
            int glowA = (int) (30 + critPulse * 75);
            int glowCol = (glowA << 24) | 0xFF3B3B;
            AbstractGui.fill(ms, -2, -2, HUD_W + 2, hudH + 2, glowCol);
        }

        int panelTexU = (isCrit && blinkOn) ? HudColors.PANEL_CRIMSON_U : HudColors.PANEL_OBSIDIAN_U;
        HudColors.drawTexturedPanel(ms, 0, 0, HUD_W, hudH, panelTexU);

        // Header compact (0..16)
        AbstractGui.fill(ms, 3, 3, HUD_W - 3, 15, HudColors.HEADER_BG);
        AbstractGui.fill(ms, 3, 15, HUD_W - 3, 16, HudColors.DIVIDER);
        HudColors.drawIcon(ms, HudColors.ICON_STAR, 6, 4, 9);
        font.drawShadow(ms, "BINGO MALUS", 17, 5, HudColors.GOLD_TEXT);

        String roundTxt = "#" + state.roundNumber + " [B]";
        font.drawShadow(ms, roundTxt, HUD_W - 6 - font.width(roundTxt), 5, HudColors.MUTED_TEXT);

        // Slot texturé Item Cible compact (28x28)
        int slotX = 6;
        int slotY = 19;
        HudColors.drawSlot28(ms, slotX, slotY, isActive);

        ChallengeDefinition challenge = state.currentChallenge;
        if (challenge != null) {
            ItemStack iconStack = HudColors.resolveIconStack(challenge.iconItemId);
            float popBoost = 0.0F;
            if (state.challengePopTimeMs > 0L) {
                float popT = (nowMs - state.challengePopTimeMs) / 420.0F;
                if (popT >= 0.0F && popT < 1.0F) {
                    popBoost = 0.28F * (float) Math.sin(popT * Math.PI);
                }
            }
            float bobY = isActive ? (float) Math.sin(nowMs / 340.0) * 0.9F : 0.0F;
            float itemScale = 1.25F + popBoost;
            float half = 8.0F * itemScale;
            float sx = originX + (slotX + 14.0F - half) * hudScale;
            float sy = originY + (slotY + 14.0F - half + bobY) * hudScale;
            HudColors.drawScaledItem(iconStack, sx, sy, itemScale * hudScale);
        }

        int infoX = slotX + 33;
        int maxTextW = HUD_W - 6 - infoX;

        if (state.phase == GamePhase.WAITING_ADMIN) {
            font.drawShadow(ms, BingoLang.t("bingomalus.hud.waiting_admin"), infoX, slotY, HudColors.AMBER_WARN);
            String waitMsg = state.localPlayerIsOp
                    ? BingoLang.t("bingomalus.hud.waiting_admin_op")
                    : BingoLang.t("bingomalus.hud.waiting_admin_player");
            font.drawShadow(ms, HudColors.trimToWidth(font, waitMsg, maxTextW), infoX, slotY + 10, HudColors.WHITE_TEXT);
            font.drawShadow(ms, BingoLang.t("bingomalus.hud.paused"), infoX, slotY + 20, HudColors.MUTED_TEXT);
        } else if (state.phase == GamePhase.SPINNING) {
            font.drawShadow(ms, BingoLang.t("bingomalus.hud.spinning_title"), infoX, slotY, HudColors.GOLD_TEXT);
            font.drawShadow(ms, BingoLang.t("bingomalus.hud.spinning_sub"), infoX, slotY + 10, HudColors.WHITE_TEXT);
            font.drawShadow(ms, BingoLang.t("bingomalus.hud.spinning_sync"), infoX, slotY + 20, HudColors.CYAN_PILL_TEXT);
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

            font.drawShadow(ms, HudColors.trimToWidth(font, BingoLang.challengeTitle(challenge), maxTextW), infoX, slotY + 10, HudColors.WHITE_TEXT);

            if (isCrit) {
                HudColors.drawIcon(ms, HudColors.ICON_WARNING, infoX, slotY + 19, 9);
                font.drawShadow(ms, blinkOn ? BingoLang.t("bingomalus.hud.critical_30s") : BingoLang.t("bingomalus.hud.critical_now"), infoX + 11, slotY + 20, HudColors.RED_TEXT);
            } else if (isWarn) {
                font.drawShadow(ms, BingoLang.t("bingomalus.hud.hurry_up"), infoX, slotY + 20, HudColors.AMBER_WARN);
            } else {
                font.drawShadow(ms, BingoLang.t("bingomalus.hud.in_progress"), infoX, slotY + 20, HudColors.GREEN_OK);
            }
        }

        // Bandeau "MALUS DE LA MANCHE" intégré et compact (50..69)
        int malusY = 50;
        AbstractGui.fill(ms, 6, malusY, HUD_W - 6, malusY + 19, HudColors.ROUND_MALUS_BG);
        HudColors.drawBorderOnly(ms, 6, malusY, HUD_W - 12, 19, HudColors.RED_CRIT_DARK);

        MalusDefinition roundMalus = state.currentMalus;
        if (roundMalus != null) {
            ItemStack mIcon = HudColors.resolveIconStack(roundMalus.iconItemId);
            HudColors.drawScaledItem(mIcon, originX + 8.0F * hudScale, originY + (malusY + 2.0F) * hudScale, 0.92F * hudScale);
            String badge = BingoLang.durationBadge(roundMalus);
            int bW = font.width(badge);
            int mNameMaxW = HUD_W - 42 - bW;
            font.drawShadow(ms, BingoLang.t("bingomalus.hud.malus_label"), 26, malusY + 1, HudColors.RED_SOFT_TEXT);
            font.drawShadow(ms, HudColors.trimToWidth(font, BingoLang.malusName(roundMalus), mNameMaxW),
                    26, malusY + 10, HudColors.RED_TEXT);
            font.drawShadow(ms, badge, HUD_W - 9 - bW, malusY + 6, HudColors.GOLD_TEXT);
        } else {
            font.drawShadow(ms, BingoLang.t("bingomalus.hud.malus_waiting"), 10, malusY + 6, HudColors.MUTED_TEXT);
        }

        // Chrono + Barre de progression texturée fluide (73..93)
        int timerY = 73;
        HudColors.drawIcon(ms, HudColors.ICON_CLOCK, 6, timerY - 1, 9);
        font.drawShadow(ms, BingoLang.t("bingomalus.hud.time_label"), 17, timerY, HudColors.MUTED_TEXT);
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
        font.drawShadow(ms, timeStr, HUD_W - 6 - font.width(timeStr), timerY, timeCol);

        boolean stripeFrame = ((nowMs / 120L) % 2L) == 0L;
        HudColors.drawTexturedProgressBar(ms, 6, timerY + 10, isActive ? ratio : 0.0F, isWarn, isCrit, stripeFrame);

        if (isActive && !isCrit && ratio > 0.05F) {
            int barFillW = Math.round(154.0F * ratio);
            int sweepX = (int) ((nowMs / 18L) % (barFillW + 30)) - 15;
            if (sweepX >= 0 && sweepX < barFillW - 8) {
                AbstractGui.fill(ms, 8 + sweepX, timerY + 12, 16 + sweepX, timerY + 14, 0x44FFFFFF);
            }
        }

        // Classement compact (97+)
        int sbY = 97;
        AbstractGui.fill(ms, 4, sbY, HUD_W - 4, sbY + 1, HudColors.DIVIDER);
        font.drawShadow(ms, BingoLang.t("bingomalus.hud.leaderboard"), 6, sbY + 3, HudColors.MUTED_TEXT);
        String goalStr = BingoLang.t("bingomalus.hud.goal", state.targetScore);
        font.drawShadow(ms, goalStr, HUD_W - 6 - font.width(goalStr), sbY + 3, HudColors.GOLD_ACCENT);

        int rowY = sbY + 14;
        for (int i = 0; i < shownPlayers; i++) {
            drawScoreRow(ms, font, players.get(i), i + 1, selfId, state.targetScore, rowY);
            rowY += 10;
        }
        if (selfOutsideTop != null) {
            int rank = players.indexOf(selfOutsideTop) + 1;
            drawScoreRow(ms, font, selfOutsideTop, rank, selfId, state.targetScore, rowY);
        }

        // Puce supplémentaire UNIQUEMENT si un malus temporaire distinct du malus de manche est actif (ex: malus de mort)
        boolean sameAsRoundMalus = roundMalus != null && roundMalus.name != null
                && roundMalus.name.equalsIgnoreCase(state.activeChipName);
        if (state.hasActiveChip() && !sameAsRoundMalus) {
            int chipY = hudH + 3;
            int chipH = 20;
            HudColors.drawTexturedPanel(ms, 0, chipY, HUD_W, chipH, HudColors.PANEL_CRIMSON_U);
            HudColors.drawIcon(ms, HudColors.ICON_SKULL, 6, chipY + 4, 9);
            String badgeTxt = state.activeChipFullRound
                    ? BingoLang.t("bingomalus.hud.badge_round_upper")
                    : ((int) Math.ceil(state.activeChipTicksRemaining / 20.0) + "s");
            int badgeW = font.width(badgeTxt);
            String chipTxt = HudColors.trimToWidth(font, state.activeChipName, HUD_W - 26 - badgeW);
            font.drawShadow(ms, chipTxt, 17, chipY + 5, HudColors.RED_SOFT_TEXT);
            font.drawShadow(ms, badgeTxt, HUD_W - 6 - badgeW, chipY + 5, HudColors.RED_TEXT);

            float chipRatio;
            if (state.activeChipFullRound) {
                chipRatio = isActive ? ratio : 0.0F;
            } else {
                float smoothChip = Math.max(0.0F, state.activeChipTicksRemaining - partial);
                chipRatio = state.activeChipTotalTicks > 0 ? smoothChip / (float) state.activeChipTotalTicks : 0.0F;
            }
            int chipFill = (int) ((HUD_W - 10) * Math.max(0.0F, Math.min(1.0F, chipRatio)));
            AbstractGui.fill(ms, 5, chipY + chipH - 4, HUD_W - 5, chipY + chipH - 2, 0xFF2E0910);
            AbstractGui.fill(ms, 5, chipY + chipH - 4, 5 + chipFill, chipY + chipH - 2, HudColors.RED_CRIT);
        }

        ms.popPose();
    }

    private void drawScoreRow(MatrixStack ms, FontRenderer font, PlayerStatusSnapshot p,
                              int rank, UUID selfId, int targetScore, int y) {
        boolean isMe = selfId != null && selfId.equals(p.uuid);
        if (isMe) {
            AbstractGui.fill(ms, 5, y - 1, HUD_W - 5, y + 8, HudColors.SELF_ROW_TINT);
            AbstractGui.fill(ms, 5, y - 1, 7, y + 8, HudColors.GOLD_TEXT);
        }

        if (rank == 1) {
            HudColors.drawIcon(ms, HudColors.ICON_CROWN, 8, y - 1, 8);
        } else {
            int rankCol = rank == 2 ? HudColors.SILVER_TEXT : (rank == 3 ? HudColors.BRONZE_TEXT : HudColors.MUTED_TEXT);
            font.drawShadow(ms, "#" + rank, 8, y, rankCol);
        }

        String scoreStr = p.score + "/" + targetScore;
        int scoreW = font.width(scoreStr);
        font.drawShadow(ms, scoreStr, HUD_W - 6 - scoreW, y, HudColors.GREEN_OK);

        int maxPips = Math.min(5, targetScore);
        int pipsTotalW = maxPips * 4 + 3;
        int pipsStartX = HUD_W - 6 - scoreW - pipsTotalW;
        for (int i = 0; i < maxPips; i++) {
            int filledCount = targetScore <= 5 ? p.score : (int) Math.floor((p.score * 5.0) / targetScore);
            int pipCol = i < filledCount
                    ? (rank == 1 ? HudColors.GOLD_TEXT : HudColors.GREEN_OK)
                    : 0xFF232736;
            AbstractGui.fill(ms, pipsStartX + i * 4, y + 2, pipsStartX + i * 4 + 3, y + 6, pipCol);
        }

        int nameMaxW = Math.max(30, pipsStartX - 22 - 4);
        font.drawShadow(ms, HudColors.trimToWidth(font, p.name, nameMaxW), 22, y, HudColors.WHITE_TEXT);
    }

    private void renderAlertBanner(MatrixStack ms, FontRenderer font, ClientBingoState state, int screenW, float partial) {
        int bw = 240;
        int bh = 42;
        float bannerScale = screenW < 520 ? 0.78F : 0.88F;

        float remSmooth = Math.max(0.0F, state.bannerTicksRemaining - partial);
        float elapsed = state.bannerTotalTicks - remSmooth;

        float slideY;
        if (elapsed < 9.0F) {
            float t = elapsed / 9.0F;
            float c1 = 1.70158F, c3 = c1 + 1.0F, x = t - 1.0F;
            float back = 1.0F + c3 * x * x * x + c1 * x * x;
            slideY = -bh + (8 + bh) * back;
        } else if (remSmooth < 8.0F) {
            float t = remSmooth / 8.0F;
            slideY = -bh + (8 + bh) * (t * t);
        } else {
            slideY = 8.0F;
        }

        float shakeX = 0.0F;
        if (!state.bannerPositive && elapsed < 8.0F) {
            float amp = (1.0F - elapsed / 8.0F) * 2.5F;
            shakeX = (float) Math.sin(elapsed * 5.0F) * amp;
        }

        float bx = (screenW - bw * bannerScale) / 2.0F + shakeX;
        float by = slideY * bannerScale;

        ms.pushPose();
        ms.translate(bx, by, 0.0D);
        ms.scale(bannerScale, bannerScale, 1.0F);

        HudColors.drawTexturedPanel(ms, 0, 0, bw, bh,
                state.bannerPositive ? HudColors.PANEL_EMERALD_U : HudColors.PANEL_CRIMSON_U);

        int iconX = 8;
        int iconY = 8;
        HudColors.drawBannerSlot24(ms, iconX, iconY, state.bannerPositive);
        HudColors.drawScaledItem(HudColors.resolveIconStack(state.bannerIconId),
                bx + (iconX + 4.0F) * bannerScale, by + (iconY + 4.0F) * bannerScale, bannerScale);

        String badge = BingoLang.resolve(state.bannerBadge);
        int badgeW = font.width(badge) + 8;
        int badgeX = bw - 8 - badgeW;
        AbstractGui.fill(ms, badgeX, 12, badgeX + badgeW, 25, 0xAA000000);
        HudColors.drawBorderOnly(ms, badgeX, 12, badgeW, 13,
                state.bannerPositive ? HudColors.GREEN_DARK : HudColors.RED_CRIT_DARK);
        font.drawShadow(ms, badge, badgeX + 4, 15, state.bannerPositive ? HudColors.GREEN_OK : HudColors.GOLD_TEXT);

        int textX = iconX + 28;
        int textMaxW = Math.max(40, badgeX - textX - 5);
        HudColors.drawIcon(ms, state.bannerPositive ? HudColors.ICON_STAR : HudColors.ICON_WARNING, textX, 5, 9);
        String cleanKicker = BingoLang.resolve(state.bannerKicker).replace("⚠ ", "").replace("★ ", "");
        font.drawShadow(ms, HudColors.trimToWidth(font, cleanKicker, textMaxW - 12),
                textX + 11, 5, state.bannerPositive ? HudColors.GREEN_OK : HudColors.RED_TEXT);
        font.drawShadow(ms, HudColors.trimToWidth(font, BingoLang.resolve(state.bannerTitle), textMaxW),
                textX, 16, HudColors.WHITE_TEXT);
        font.drawShadow(ms, HudColors.trimToWidth(font, BingoLang.resolve(state.bannerDesc), textMaxW),
                textX, 26, 0xFFD1D5DB);

        float prog = state.bannerTotalTicks > 0 ? Math.max(0.0F, Math.min(1.0F, remSmooth / (float) state.bannerTotalTicks)) : 0.0F;
        int barW = Math.round((bw - 14) * prog);
        AbstractGui.fill(ms, 7, bh - 5, bw - 7, bh - 3, 0x99000000);
        AbstractGui.fill(ms, 7, bh - 5, 7 + barW, bh - 3,
                state.bannerPositive ? HudColors.GREEN_OK : HudColors.RED_CRIT);

        ms.popPose();
    }

    private void renderSabotageEffects(MatrixStack ms, FontRenderer font, ClientBingoState state, int screenW, int screenH) {
        double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 220.0);

        boolean isHardSabotage = state.activeSabotageCode == TriggerMalusPacket.SABOTAGE_INVERT
                || state.activeSabotageCode == TriggerMalusPacket.SABOTAGE_FLIP
                || state.activeSabotageCode == TriggerMalusPacket.SABOTAGE_WOBBLE;

        if (isHardSabotage) {
            int layers = 5;
            int step = 4;
            for (int l = 0; l < layers; l++) {
                float falloff = 1.0F - (float) l / (float) layers;
                int alpha = (int) ((26 + pulse * 38) * falloff * falloff);
                int col = (alpha << 24) | 0xDC2626;
                int inset = l * step;
                AbstractGui.fill(ms, inset, inset, screenW - inset, inset + step, col);
                AbstractGui.fill(ms, inset, screenH - inset - step, screenW - inset, screenH - inset, col);
                AbstractGui.fill(ms, inset, inset + step, inset + step, screenH - inset - step, col);
                AbstractGui.fill(ms, screenW - inset - step, inset + step, screenW - inset, screenH - inset - step, col);
            }
        }

        String durSuffix = state.sabotageFullRound
                ? BingoLang.t("bingomalus.sabotage.suffix_round")
                : BingoLang.t("bingomalus.sabotage.suffix_sec", (int) Math.ceil(state.sabotageTicksRemaining / 20.0));
        String msg;
        int icon;
        switch (state.activeSabotageCode) {
            case TriggerMalusPacket.SABOTAGE_INVERT:
                msg = BingoLang.t("bingomalus.sabotage.invert", durSuffix);
                icon = HudColors.ICON_INVERT;
                break;
            case TriggerMalusPacket.SABOTAGE_FLIP:
                msg = BingoLang.t("bingomalus.sabotage.flip", durSuffix);
                icon = HudColors.ICON_WARNING;
                break;
            case TriggerMalusPacket.SABOTAGE_WOBBLE:
                msg = BingoLang.t("bingomalus.sabotage.wobble", durSuffix);
                icon = HudColors.ICON_WARNING;
                break;
            case TriggerMalusPacket.SABOTAGE_NO_JUMP:
                msg = BingoLang.t("bingomalus.sabotage.no_jump", durSuffix);
                icon = HudColors.ICON_WARNING;
                break;
            case TriggerMalusPacket.SABOTAGE_NO_SPRINT:
                msg = BingoLang.t("bingomalus.sabotage.no_sprint", durSuffix);
                icon = HudColors.ICON_WARNING;
                break;
            case TriggerMalusPacket.SABOTAGE_FORCE_SNEAK:
                msg = BingoLang.t("bingomalus.sabotage.force_sneak", durSuffix);
                icon = HudColors.ICON_WARNING;
                break;
            default:
                return;
        }

        float barScale = screenW < 520 ? 0.78F : 0.88F;
        int tw = font.width(msg) + 24;
        float x = (screenW - tw * barScale) / 2.0F;
        float y = screenH - 56 + (float) Math.sin(System.currentTimeMillis() / 190.0) * 1.0F;

        ms.pushPose();
        ms.translate(x, y, 0.0D);
        ms.scale(barScale, barScale, 1.0F);
        HudColors.drawTexturedPanel(ms, 0, 0, tw, 17, HudColors.PANEL_CRIMSON_U);
        HudColors.drawIcon(ms, icon, 6, 4, 9);
        font.drawShadow(ms, msg, 18, 5, pulse > 0.35 ? HudColors.RED_TEXT : HudColors.RED_SOFT_TEXT);
        ms.popPose();
    }
}
