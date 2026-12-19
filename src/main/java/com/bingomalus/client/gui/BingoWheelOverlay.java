package com.bingomalus.client.gui;

import com.bingomalus.client.ClientBingoState;
import com.bingomalus.model.ChallengeDefinition;
import com.bingomalus.model.MalusDefinition;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SimpleSound;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Overlay de la Roue Multijoueur Synchronisée — animations 60+ FPS :
 *  - Apparition élastique (easeOutBack) + sortie fluide
 *  - Double tambour easeOutQuart + dégradés latéraux sombres (fade-left / fade-right)
 *  - Rebond des flèches dorées à chaque carte + clics sonores NoteBlock
 *  - Verrouillage dramatique : flash doré/cramoisi, micro-shake sur le Malus, halo pulsant & étincelles
 */
@OnlyIn(Dist.CLIENT)
public class BingoWheelOverlay {

    private static final int MODAL_W = 344;
    private static final int MODAL_H = 172;
    private static final int VIEW_W = 316;
    private static final int VIEW_H = 44;
    private static final int CARD_W = 56;
    private static final int CARD_GAP = 4;
    private static final int CARD_STEP = CARD_W + CARD_GAP;

    @SubscribeEvent
    public void onRenderWheel(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        ClientBingoState state = ClientBingoState.get();
        if (!state.wheelActive || state.wheelChallengeReel.isEmpty() || state.wheelMalusReel.isEmpty()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }

        MatrixStack ms = event.getMatrixStack();
        FontRenderer font = mc.font;
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();

        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        float partial = event.getPartialTicks();
        float elapsed = state.wheelElapsedTicks + partial;
        float totalAnimTicks = state.wheelTotalTicks + 14.0F;

        // Entrée élastique (0..8 ticks) & sortie fluide (dernières 7 ticks)
        float enterT = Math.min(1.0F, elapsed / 8.0F);
        float exitT = elapsed > (totalAnimTicks - 7.0F)
                ? Math.max(0.0F, (totalAnimTicks - elapsed) / 7.0F)
                : 1.0F;
        float visibility = Math.min(enterT, exitT);

        // Fond assombri progressif
        int dimAlpha = (int) (0x92 * visibility);
        AbstractGui.fill(ms, 0, 0, screenW, screenH, (dimAlpha << 24) | 0x080A0F);

        float defiDuration = state.wheelTotalTicks * 0.68F;
        float malusDuration = state.wheelTotalTicks * 0.84F;

        float defiProg = easeOutQuart(Math.min(1.0F, elapsed / defiDuration));
        float malusProg = easeOutQuart(Math.min(1.0F, elapsed / malusDuration));
        boolean defiLocked = elapsed >= defiDuration;
        boolean malusLocked = elapsed >= malusDuration;

        // Micro-shake du modal quand le Malus se verrouille !
        float shakeX = 0.0F;
        float shakeY = 0.0F;
        if (malusLocked) {
            float sinceMalusLock = elapsed - malusDuration;
            if (sinceMalusLock < 7.0F) {
                float amp = (1.0F - sinceMalusLock / 7.0F) * 2.5F;
                shakeX = (float) Math.sin(sinceMalusLock * 5.2F) * amp;
                shakeY = (float) Math.cos(sinceMalusLock * 6.5F) * (amp * 0.5F);
            }
        }

        // Glissement vertical entrée/sortie (légèrement relevé pour ne pas toucher le chat/hotbar)
        float slideY = (1.0F - easeOutBack(enterT)) * -26.0F + (1.0F - exitT) * -22.0F;
        int mx = Math.round((screenW - MODAL_W) / 2.0F + shakeX);
        int my = Math.max(8, Math.round((screenH - MODAL_H) / 2.0F - 10.0F + slideY + shakeY));

        // Cadre principal 9-slice obsidienne & or (flash cramoisi au verrouillage du malus)
        boolean malusFlashFrame = malusLocked && (elapsed - malusDuration) < 6.0F;
        HudColors.drawTexturedPanel(ms, mx, my, MODAL_W, MODAL_H,
                malusFlashFrame ? HudColors.PANEL_CRIMSON_U : HudColors.PANEL_OBSIDIAN_U);
        AbstractGui.fill(ms, mx + 3, my + 3, mx + MODAL_W - 3, my + 21, 0xBB0A0B0F);
        AbstractGui.fill(ms, mx + 3, my + 21, mx + MODAL_W - 3, my + 22, HudColors.DIVIDER);

        // Icône roue animée (petit pulse pendant rotation)
        int wheelBob = (!malusLocked && ((System.currentTimeMillis() / 120L) % 2L == 0L)) ? 1 : 0;
        HudColors.drawIcon(ms, HudColors.ICON_WHEEL, mx + 8, my + 5 + wheelBob, 12);
        font.drawShadow(ms, BingoLang.t("bingomalus.wheel.title", state.wheelRoundNumber), mx + 23, my + 8, HudColors.GOLD_TEXT);

        // Badge SYNC clignotant
        boolean dotOn = ((System.currentTimeMillis() / 350L) % 2L) == 0L;
        String syncBadge = (dotOn ? "● " : "  ") + BingoLang.t("bingomalus.wheel.sync_badge", state.wheelPlayerCount);
        int sbW = font.width(syncBadge) + 8;
        AbstractGui.fill(ms, mx + MODAL_W - 9 - sbW, my + 6, mx + MODAL_W - 9, my + 17, 0x881E3A8A);
        HudColors.drawBorderOnly(ms, mx + MODAL_W - 9 - sbW, my + 6, sbW, 11, 0xFF3B82F6);
        font.drawShadow(ms, syncBadge, mx + MODAL_W - 5 - sbW, my + 8, 0xFF93C5FD);

        float targetOffset = state.wheelWinnerIndex * CARD_STEP + (CARD_W / 2.0F) - (VIEW_W / 2.0F);
        float defiScroll = targetOffset * defiProg;
        float malusScroll = targetOffset * malusProg;

        // Clics sonores à chaque carte qui franchit le curseur
        int curDefiIdx = (int) Math.floor((defiScroll + VIEW_W / 2.0F) / CARD_STEP);
        if (!defiLocked && curDefiIdx != state.wheelLastDefiCardIdx) {
            state.wheelLastDefiCardIdx = curDefiIdx;
            float pitch = 1.05F + (1.0F - defiProg) * 0.45F;
            mc.getSoundManager().play(SimpleSound.forUI(SoundEvents.NOTE_BLOCK_HAT, pitch, 0.4F));
        }
        int curMalusIdx = (int) Math.floor((malusScroll + VIEW_W / 2.0F) / CARD_STEP);
        if (!malusLocked && curMalusIdx != state.wheelLastMalusCardIdx) {
            state.wheelLastMalusCardIdx = curMalusIdx;
            float pitch = 0.78F + (1.0F - malusProg) * 0.35F;
            mc.getSoundManager().play(SimpleSound.forUI(SoundEvents.NOTE_BLOCK_HAT, pitch, 0.4F));
        }

        // Rebond subtil des flèches sur chaque franchissement de carte
        float defiTickFrac = ((defiScroll + VIEW_W / 2.0F) % CARD_STEP) / CARD_STEP;
        int defiArrowBounce = (!defiLocked && defiTickFrac < 0.25F) ? 2 : 0;
        float malusTickFrac = ((malusScroll + VIEW_W / 2.0F) % CARD_STEP) / CARD_STEP;
        int malusArrowBounce = (!malusLocked && malusTickFrac < 0.25F) ? 2 : 0;

        int viewX = mx + (MODAL_W - VIEW_W) / 2;

        // ─── ROUE 1 : DÉFI COMMUN ───
        int defiHeadY = my + 27;
        HudColors.drawIcon(ms, HudColors.ICON_TARGET, viewX, defiHeadY - 1, 10);
        font.drawShadow(ms, BingoLang.t("bingomalus.wheel.reel_challenge"), viewX + 13, defiHeadY, HudColors.GREEN_OK);
        ChallengeDefinition winDefi = state.wheelChallengeReel.get(
                Math.min(state.wheelWinnerIndex, state.wheelChallengeReel.size() - 1));
        String winDefiTitle = BingoLang.challengeTitle(winDefi);
        String defiStat = defiLocked ? HudColors.trimToWidth(font, winDefiTitle, 125) : BingoLang.t("bingomalus.wheel.spinning");
        int defiStatX = viewX + VIEW_W - font.width(defiStat);
        if (defiLocked) {
            HudColors.drawIcon(ms, HudColors.ICON_CHECK, defiStatX - 12, defiHeadY - 1, 10);
        }
        font.drawShadow(ms, defiStat, defiStatX, defiHeadY, defiLocked ? HudColors.GOLD_TEXT : HudColors.MUTED_TEXT);

        float sinceDefiLock = defiLocked ? (elapsed - defiDuration) : -1.0F;
        renderChallengeReel(ms, mc, font, state, viewX, defiHeadY + 12, defiScroll, defiLocked, sinceDefiLock, defiArrowBounce);

        // ─── ROUE 2 : MALUS COMMUN ───
        int malusHeadY = defiHeadY + 63;
        HudColors.drawIcon(ms, HudColors.ICON_SKULL, viewX, malusHeadY - 1, 10);
        font.drawShadow(ms, BingoLang.t("bingomalus.wheel.reel_malus"), viewX + 13, malusHeadY, HudColors.RED_TEXT);
        MalusDefinition winMalus = state.wheelMalusReel.get(
                Math.min(state.wheelWinnerIndex, state.wheelMalusReel.size() - 1));
        String winMalusName = BingoLang.malusName(winMalus);
        String malusStat = malusLocked ? HudColors.trimToWidth(font, winMalusName, 125) : BingoLang.t("bingomalus.wheel.spinning");
        int malusStatX = viewX + VIEW_W - font.width(malusStat);
        if (malusLocked) {
            HudColors.drawIcon(ms, HudColors.ICON_WARNING, malusStatX - 12, malusHeadY - 1, 10);
        }
        font.drawShadow(ms, malusStat, malusStatX, malusHeadY, malusLocked ? HudColors.RED_TEXT : HudColors.MUTED_TEXT);

        float sinceMalusLock = malusLocked ? (elapsed - malusDuration) : -1.0F;
        renderMalusReel(ms, mc, font, state, viewX, malusHeadY + 12, malusScroll, malusLocked, sinceMalusLock, malusArrowBounce);

        // Footer résumé
        int footY = my + MODAL_H - 19;
        AbstractGui.fill(ms, mx + 3, footY - 2, mx + MODAL_W - 3, footY - 1, HudColors.DIVIDER);
        AbstractGui.fill(ms, mx + 3, footY - 1, mx + MODAL_W - 3, my + MODAL_H - 3, 0xAA0A0B0F);
        String summary;
        if (malusLocked) {
            summary = BingoLang.t("bingomalus.wheel.footer_go",
                    HudColors.trimToWidth(font, winDefiTitle, 105),
                    HudColors.trimToWidth(font, winMalusName, 95));
        } else {
            summary = BingoLang.t("bingomalus.wheel.footer_sync");
        }
        font.drawShadow(ms, summary, mx + 10, footY + 4, malusLocked ? HudColors.GOLD_TEXT : HudColors.MUTED_TEXT);

        RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
    }

    private void renderChallengeReel(MatrixStack ms, Minecraft mc, FontRenderer font, ClientBingoState state,
                                     int viewX, int viewY, float scrollX, boolean locked, float sinceLock, int arrowBounce) {
        HudColors.drawTexturedPanel(ms, viewX, viewY, VIEW_W, VIEW_H, HudColors.PANEL_SLATE_U);
        HudColors.drawBorderOnly(ms, viewX, viewY, VIEW_W, VIEW_H, locked ? HudColors.GREEN_OK : 0xFF166534);

        enableScissor(mc, viewX + 2, viewY + 2, VIEW_W - 4, VIEW_H - 4);
        long now = System.currentTimeMillis();
        for (int i = 0; i < state.wheelChallengeReel.size(); i++) {
            float fx = viewX + i * CARD_STEP - scrollX;
            int cx = Math.round(fx);
            if (cx + CARD_W < viewX - 4 || cx > viewX + VIEW_W + 4) {
                continue;
            }
            ChallengeDefinition def = state.wheelChallengeReel.get(i);
            boolean isWin = locked && i == state.wheelWinnerIndex;
            float pulse = isWin ? (float) (0.5 + 0.5 * Math.sin(now / 110.0)) : 0.0F;
            int cardBg = isWin ? ((((int) (0x48 + pulse * 0x45)) << 24) | 0xEAB308) : 0xDD1B1F2B;
            int cardBorder = isWin ? HudColors.GOLD_TEXT : (def.custom ? 0xFFA855F7 : 0xFF333B52);

            AbstractGui.fill(ms, cx, viewY + 4, cx + CARD_W, viewY + VIEW_H - 4, cardBg);
            HudColors.drawBorderOnly(ms, cx, viewY + 4, CARD_W, VIEW_H - 8, cardBorder);

            float itemScale = 1.0F;
            if (isWin && sinceLock >= 0.0F && sinceLock < 8.0F) {
                itemScale = 1.0F + 0.25F * (float) Math.sin((sinceLock / 8.0F) * Math.PI);
            }
            float iconOffset = (16.0F * itemScale) / 2.0F;
            ItemStack stack = HudColors.resolveIconStack(def.iconItemId);
            HudColors.drawScaledItem(stack, fx + CARD_W / 2.0F - iconOffset, viewY + 15.0F - iconOffset, itemScale);

            String label = HudColors.trimToWidth(font, BingoLang.challengeTitle(def), CARD_W - 6);
            font.drawShadow(ms, label, cx + (CARD_W - font.width(label)) / 2.0F, viewY + 27, HudColors.WHITE_TEXT);
        }

        // Flash doré rapide au moment du verrouillage
        if (locked && sinceLock >= 0.0F && sinceLock < 8.0F) {
            int flashA = (int) ((1.0F - sinceLock / 8.0F) * 140.0F);
            AbstractGui.fill(ms, viewX + 2, viewY + 2, viewX + VIEW_W - 2, viewY + VIEW_H - 2, (flashA << 24) | 0xFEF08A);
        }

        // Dégradés latéraux sombres (effet tambour cylindrique)
        drawSideFades(ms, viewX + 2, viewY + 2, VIEW_W - 4, VIEW_H - 4);
        RenderSystem.disableScissor();

        // Curseur central doré avec rebond animé
        int ptrX = viewX + VIEW_W / 2;
        AbstractGui.fill(ms, ptrX - 1, viewY + 5, ptrX + 1, viewY + VIEW_H - 5, 0xCCFFD700);
        HudColors.drawWheelPointers(ms, ptrX, viewY - 1 + arrowBounce, viewY + VIEW_H + 1 - arrowBounce);

        // Étincelles dorées animées autour de la carte gagnante
        if (locked && sinceLock >= 0.0F) {
            drawWinSparkles(ms, ptrX, viewY + VIEW_H / 2, sinceLock, HudColors.GOLD_TEXT);
        }
    }

    private void renderMalusReel(MatrixStack ms, Minecraft mc, FontRenderer font, ClientBingoState state,
                                 int viewX, int viewY, float scrollX, boolean locked, float sinceLock, int arrowBounce) {
        HudColors.drawTexturedPanel(ms, viewX, viewY, VIEW_W, VIEW_H, HudColors.PANEL_SLATE_U);
        HudColors.drawBorderOnly(ms, viewX, viewY, VIEW_W, VIEW_H, locked ? HudColors.RED_CRIT : HudColors.RED_CRIT_DARK);

        enableScissor(mc, viewX + 2, viewY + 2, VIEW_W - 4, VIEW_H - 4);
        long now = System.currentTimeMillis();
        for (int i = 0; i < state.wheelMalusReel.size(); i++) {
            float fx = viewX + i * CARD_STEP - scrollX;
            int cx = Math.round(fx);
            if (cx + CARD_W < viewX - 4 || cx > viewX + VIEW_W + 4) {
                continue;
            }
            MalusDefinition def = state.wheelMalusReel.get(i);
            boolean isWin = locked && i == state.wheelWinnerIndex;
            float pulse = isWin ? (float) (0.5 + 0.5 * Math.sin(now / 100.0)) : 0.0F;
            int cardBg = isWin ? ((((int) (0x55 + pulse * 0x55)) << 24) | 0xDC2626) : 0xDD26141A;
            int cardBorder = isWin ? HudColors.GOLD_TEXT : (def.custom ? 0xFFA855F7 : 0xFF6B2230);

            AbstractGui.fill(ms, cx, viewY + 4, cx + CARD_W, viewY + VIEW_H - 4, cardBg);
            HudColors.drawBorderOnly(ms, cx, viewY + 4, CARD_W, VIEW_H - 8, cardBorder);

            float itemScale = 1.0F;
            if (isWin && sinceLock >= 0.0F && sinceLock < 8.0F) {
                itemScale = 1.0F + 0.28F * (float) Math.sin((sinceLock / 8.0F) * Math.PI);
            }
            float iconOffset = (16.0F * itemScale) / 2.0F;
            ItemStack stack = HudColors.resolveIconStack(def.iconItemId);
            HudColors.drawScaledItem(stack, fx + CARD_W / 2.0F - iconOffset, viewY + 15.0F - iconOffset, itemScale);

            String label = HudColors.trimToWidth(font, BingoLang.malusName(def), CARD_W - 6);
            font.drawShadow(ms, label, cx + (CARD_W - font.width(label)) / 2.0F, viewY + 27, HudColors.RED_SOFT_TEXT);
        }

        // Flash cramoisi au verrouillage du Malus
        if (locked && sinceLock >= 0.0F && sinceLock < 8.0F) {
            int flashA = (int) ((1.0F - sinceLock / 8.0F) * 155.0F);
            AbstractGui.fill(ms, viewX + 2, viewY + 2, viewX + VIEW_W - 2, viewY + VIEW_H - 2, (flashA << 24) | 0xFF3B3B);
        }

        drawSideFades(ms, viewX + 2, viewY + 2, VIEW_W - 4, VIEW_H - 4);
        RenderSystem.disableScissor();

        int ptrX = viewX + VIEW_W / 2;
        AbstractGui.fill(ms, ptrX - 1, viewY + 5, ptrX + 1, viewY + VIEW_H - 5, 0xCCFFD700);
        HudColors.drawWheelPointers(ms, ptrX, viewY - 1 + arrowBounce, viewY + VIEW_H + 1 - arrowBounce);

        if (locked && sinceLock >= 0.0F) {
            drawWinSparkles(ms, ptrX, viewY + VIEW_H / 2, sinceLock, HudColors.RED_CRIT);
        }
    }

    private void drawSideFades(MatrixStack ms, int x, int y, int w, int h) {
        int steps = 10;
        int stripW = 4;
        for (int s = 0; s < steps; s++) {
            int alpha = (int) ((1.0F - (float) s / (float) steps) * 210.0F);
            int col = (alpha << 24) | 0x0B0D14;
            AbstractGui.fill(ms, x + s * stripW, y, x + (s + 1) * stripW, y + h, col);
            AbstractGui.fill(ms, x + w - (s + 1) * stripW, y, x + w - s * stripW, y + h, col);
        }
    }

    private void drawWinSparkles(MatrixStack ms, int cx, int cy, float sinceLock, int color) {
        if (sinceLock > 18.0F) {
            return;
        }
        float t = sinceLock / 18.0F;
        int alpha = (int) ((1.0F - t) * 255.0F);
        int col = (alpha << 24) | (color & 0x00FFFFFF);
        for (int i = 0; i < 8; i++) {
            double ang = (Math.PI * 2.0 * i) / 8.0 + t * 0.6;
            float dist = 14.0F + t * 24.0F;
            int px = Math.round(cx + (float) Math.cos(ang) * dist);
            int py = Math.round(cy + (float) Math.sin(ang) * (dist * 0.55F));
            AbstractGui.fill(ms, px - 1, py - 1, px + 1, py + 1, col);
        }
    }

    private void enableScissor(Minecraft mc, int x, int y, int w, int h) {
        double scale = mc.getWindow().getGuiScale();
        int fbH = mc.getWindow().getHeight();
        int sx = (int) Math.floor(x * scale);
        int sy = (int) Math.floor(fbH - (y + h) * scale);
        int sw = Math.max(1, (int) Math.ceil(w * scale));
        int sh = Math.max(1, (int) Math.ceil(h * scale));
        RenderSystem.enableScissor(sx, sy, sw, sh);
    }

    private float easeOutQuart(float t) {
        float inv = 1.0F - t;
        return 1.0F - inv * inv * inv * inv;
    }

    private float easeOutBack(float t) {
        float c1 = 1.70158F;
        float c3 = c1 + 1.0F;
        float x = t - 1.0F;
        return 1.0F + c3 * x * x * x + c1 * x * x;
    }
}
