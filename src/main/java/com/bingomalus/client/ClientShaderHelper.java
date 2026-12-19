package com.bingomalus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Charge et nettoie proprement les shaders post-traitement vanilla 1.16.5 (flip.json / wobble.json).
 */
@OnlyIn(Dist.CLIENT)
public class ClientShaderHelper {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final ResourceLocation SHADER_FLIP = new ResourceLocation("minecraft", "shaders/post/flip.json");
    private static final ResourceLocation SHADER_WOBBLE = new ResourceLocation("minecraft", "shaders/post/wobble.json");

    private static boolean modShaderActive = false;
    private static boolean shaderLoadFailed = false;
    private static int activeShaderCode = 0;

    public static void applyFlip() {
        activeShaderCode = com.bingomalus.network.TriggerMalusPacket.SABOTAGE_FLIP;
        shaderLoadFailed = false;
        loadShader(SHADER_FLIP);
    }

    public static void applyWobble() {
        activeShaderCode = com.bingomalus.network.TriggerMalusPacket.SABOTAGE_WOBBLE;
        shaderLoadFailed = false;
        loadShader(SHADER_WOBBLE);
    }

    private static void loadShader(ResourceLocation shader) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gameRenderer == null) {
            return;
        }
        try {
            mc.gameRenderer.loadEffect(shader);
            modShaderActive = true;
            shaderLoadFailed = false;
        } catch (Throwable t) {
            LOGGER.warn("Impossible de charger le shader client " + shader + " (fallback vignette active)", t);
            modShaderActive = false;
            shaderLoadFailed = true;
        }
    }

    public static void ensureShaderActive(int sabotageCode) {
        if (shaderLoadFailed && activeShaderCode == sabotageCode) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gameRenderer == null) {
            return;
        }
        if (mc.gameRenderer.currentEffect() == null) {
            if (sabotageCode == com.bingomalus.network.TriggerMalusPacket.SABOTAGE_WOBBLE) {
                applyWobble();
            } else if (sabotageCode == com.bingomalus.network.TriggerMalusPacket.SABOTAGE_FLIP) {
                applyFlip();
            }
        }
    }

    public static void clearShader() {
        shaderLoadFailed = false;
        activeShaderCode = 0;
        if (!modShaderActive) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.gameRenderer != null) {
            try {
                mc.gameRenderer.shutdownEffect();
            } catch (Throwable ignored) {
            }
        }
        modShaderActive = false;
    }
}
