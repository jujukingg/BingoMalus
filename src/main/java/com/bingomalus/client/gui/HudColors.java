package com.bingomalus.client.gui;

import com.bingomalus.BingoMalusMod;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;

/**
 * Palette ARGB exacte + moteur de rendu des textures pixel-art (assets/bingomalus/textures/gui/widgets.png) :
 *  - Panneaux 9-slice en obsidienne/or, cramoisi malus, émeraude victoire et ardoise ciselée (grain 1:1 non étiré)
 *  - Slots d'items ciselés (32x32, 28x28, 24x24, 20x20, variantes normales et or)
 *  - Barre de progression texturée (verte, ambre, rouge hachurée animée)
 *  - 11 icônes pixel-art 12x12 + flèches dorées de la roue
 */
@OnlyIn(Dist.CLIENT)
public final class HudColors {
    public static final ResourceLocation WIDGETS_TEX =
            new ResourceLocation(BingoMalusMod.MOD_ID, "textures/gui/widgets.png");

    // Coordonnées UV des panneaux 9-slice (48x48 chacun, bordure 8px, centre 32x32)
    public static final int PANEL_OBSIDIAN_U = 0;
    public static final int PANEL_CRIMSON_U  = 48;
    public static final int PANEL_EMERALD_U  = 96;
    public static final int PANEL_SLATE_U    = 144;

    // Indices des icônes pixel-art 12x12 (rangée y=148, espacées de 14px)
    public static final int ICON_STAR    = 0;
    public static final int ICON_WARNING = 1;
    public static final int ICON_CLOCK   = 2;
    public static final int ICON_CHECK   = 3;
    public static final int ICON_CROSS   = 4;
    public static final int ICON_SKULL   = 5;
    public static final int ICON_WHEEL   = 6;
    public static final int ICON_TARGET  = 7;
    public static final int ICON_INVERT  = 8;
    public static final int ICON_CROWN   = 9;
    public static final int ICON_ACTIVE  = 10;

    // Palette texte & overlays
    public static final int HEADER_BG        = 0x770A0B0F;
    public static final int DIVIDER          = 0xFF2B3042;
    public static final int GOLD_ACCENT      = 0xFFEAB308;
    public static final int GOLD_TEXT        = 0xFFFFD700;
    public static final int SILVER_TEXT      = 0xFFC0C7D6;
    public static final int BRONZE_TEXT      = 0xFFCD7F32;
    public static final int GREEN_OK         = 0xFF55FF55;
    public static final int GREEN_DARK       = 0xFF15803D;
    public static final int AMBER_WARN       = 0xFFFFAA00;
    public static final int RED_CRIT         = 0xFFFF3B3B;
    public static final int RED_CRIT_DARK    = 0xFF991B1B;
    public static final int RED_TEXT         = 0xFFFF5555;
    public static final int RED_SOFT_TEXT    = 0xFFFCA5A5;
    public static final int MUTED_TEXT       = 0xFF9CA3AF;
    public static final int WHITE_TEXT       = 0xFFFFFFFF;
    public static final int CYAN_PILL_BG     = 0xFF1E3A5F;
    public static final int CYAN_PILL_TEXT   = 0xFFBAE6FD;
    public static final int ROUND_MALUS_BG   = 0xB83A0E16;
    public static final int SELF_ROW_TINT    = 0x29FFD700;

    private static final Map<String, ItemStack> ICON_CACHE = new HashMap<String, ItemStack>();

    private HudColors() {
    }

    public static void bindWidgets() {
        Minecraft.getInstance().getTextureManager().bind(WIDGETS_TEX);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /**
     * Dessine un panneau 9-slice texturé à partir de widgets.png (source 48x48, coins 8x8, tuile centrale 32x32)
     * avec répétition 1:1 des pixels pour préserver le grain pixel-art Minecraft sans étirement.
     */
    public static void drawTexturedPanel(MatrixStack ms, int x, int y, int w, int h, int uBase) {
        bindWidgets();
        int border = Math.min(8, Math.min(w / 2, h / 2));
        int innerW = Math.max(0, w - border * 2);
        int innerH = Math.max(0, h - border * 2);
        int tile = 32;

        // 4 Coins
        AbstractGui.blit(ms, x, y, uBase, 0, border, border, 256, 256);
        AbstractGui.blit(ms, x + w - border, y, uBase + 48 - border, 0, border, border, 256, 256);
        AbstractGui.blit(ms, x, y + h - border, uBase, 48 - border, border, border, 256, 256);
        AbstractGui.blit(ms, x + w - border, y + h - border, uBase + 48 - border, 48 - border, border, border, 256, 256);

        // Bords haut et bas (tuilés en tranches de 32px)
        for (int dx = 0; dx < innerW; dx += tile) {
            int cw = Math.min(tile, innerW - dx);
            AbstractGui.blit(ms, x + border + dx, y, uBase + 8, 0, cw, border, 256, 256);
            AbstractGui.blit(ms, x + border + dx, y + h - border, uBase + 8, 48 - border, cw, border, 256, 256);
        }

        // Bords gauche et droite (tuilés en tranches de 32px)
        for (int dy = 0; dy < innerH; dy += tile) {
            int ch = Math.min(tile, innerH - dy);
            AbstractGui.blit(ms, x, y + border + dy, uBase, 8, border, ch, 256, 256);
            AbstractGui.blit(ms, x + w - border, y + border + dy, uBase + 48 - border, 8, border, ch, 256, 256);
        }

        // Centre texturé (tuilé 32x32)
        for (int dy = 0; dy < innerH; dy += tile) {
            int ch = Math.min(tile, innerH - dy);
            for (int dx = 0; dx < innerW; dx += tile) {
                int cw = Math.min(tile, innerW - dx);
                AbstractGui.blit(ms, x + border + dx, y + border + dy, uBase + 8, 8, cw, ch, 256, 256);
            }
        }
    }

    public static void drawSlot32(MatrixStack ms, int x, int y, boolean gold) {
        bindWidgets();
        AbstractGui.blit(ms, x, y, gold ? 32 : 0, 48, 32, 32, 256, 256);
    }

    public static void drawSlot28(MatrixStack ms, int x, int y, boolean gold) {
        bindWidgets();
        AbstractGui.blit(ms, x, y, gold ? 92 : 64, 48, 28, 28, 256, 256);
    }

    public static void drawSlot20(MatrixStack ms, int x, int y) {
        bindWidgets();
        AbstractGui.blit(ms, x, y, 120, 48, 20, 20, 256, 256);
    }

    public static void drawBannerSlot24(MatrixStack ms, int x, int y, boolean positive) {
        bindWidgets();
        AbstractGui.blit(ms, x, y, positive ? 164 : 140, 48, 24, 24, 256, 256);
    }

    /**
     * Barre de progression texturée (158x10 px) : verte, ambre ou rouge hachurée animée.
     */
    public static void drawTexturedProgressBar(MatrixStack ms, int x, int y, float ratio, boolean isWarn, boolean isCrit, boolean blinkFrame) {
        bindWidgets();
        // Piste ciselée 158x10
        AbstractGui.blit(ms, x, y, 0, 84, 158, 10, 256, 256);
        int fillW = Math.max(0, Math.min(154, Math.round(154.0F * Math.max(0.0F, Math.min(1.0F, ratio)))));
        if (fillW > 0) {
            int fillV;
            if (isCrit) {
                fillV = blinkFrame ? 120 : 132;
            } else if (isWarn) {
                fillV = 108;
            } else {
                fillV = 96;
            }
            AbstractGui.blit(ms, x + 2, y + 2, 0, fillV, fillW, 6, 256, 256);
        }
    }

    /**
     * Dessine une icône pixel-art 12x12 (ou redimensionnée à dstSize x dstSize) depuis widgets.png.
     */
    public static void drawIcon(MatrixStack ms, int iconIndex, int x, int y, int dstSize) {
        bindWidgets();
        int u = iconIndex * 14;
        if (dstSize == 12) {
            AbstractGui.blit(ms, x, y, u, 148, 12, 12, 256, 256);
        } else {
            AbstractGui.blit(ms, x, y, dstSize, dstSize, u, 148, 12, 12, 256, 256);
        }
    }

    public static void drawWheelPointers(MatrixStack ms, int centerX, int topY, int bottomY) {
        bindWidgets();
        AbstractGui.blit(ms, centerX - 5, topY, 0, 166, 11, 7, 256, 256);
        AbstractGui.blit(ms, centerX - 5, bottomY - 7, 16, 166, 11, 7, 256, 256);
    }

    public static void drawBorderOnly(MatrixStack ms, int x, int y, int w, int h, int color) {
        AbstractGui.fill(ms, x, y, x + w, y + 1, color);
        AbstractGui.fill(ms, x, y + h - 1, x + w, y + h, color);
        AbstractGui.fill(ms, x, y, x + 1, y + h, color);
        AbstractGui.fill(ms, x + w - 1, y, x + w, y + h, color);
    }

    public static ItemStack resolveIconStack(String itemIdStr) {
        if (itemIdStr == null || itemIdStr.trim().isEmpty()) {
            return new ItemStack(Items.DIAMOND);
        }
        ItemStack cached = ICON_CACHE.get(itemIdStr);
        if (cached != null) {
            return cached;
        }
        ResourceLocation rl = ResourceLocation.tryParse(itemIdStr.trim());
        Item item = rl != null ? ForgeRegistries.ITEMS.getValue(rl) : null;
        ItemStack stack = (item != null && item != Items.AIR) ? new ItemStack(item) : new ItemStack(Items.NETHER_STAR);
        ICON_CACHE.put(itemIdStr, stack);
        return stack;
    }

    public static void drawScaledItem(ItemStack stack, float x, float y, float scale) {
        Minecraft mc = Minecraft.getInstance();
        RenderSystem.pushMatrix();
        RenderSystem.translatef(x, y, 0.0F);
        RenderSystem.scalef(scale, scale, 1.0F);
        mc.getItemRenderer().renderAndDecorateItem(stack, 0, 0);
        RenderSystem.popMatrix();
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static String trimToWidth(FontRenderer font, String text, int maxWidth) {
        if (text == null) {
            return "";
        }
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int ellW = font.width(ellipsis);
        return font.plainSubstrByWidth(text, Math.max(4, maxWidth - ellW)) + ellipsis;
    }

    public static String formatTime(int seconds) {
        int s = Math.max(0, seconds);
        int m = s / 60;
        int r = s % 60;
        return String.format("%02d:%02d", m, r);
    }
}
