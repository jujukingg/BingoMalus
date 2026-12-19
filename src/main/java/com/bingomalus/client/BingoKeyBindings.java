package com.bingomalus.client;

import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import org.lwjgl.glfw.GLFW;

@OnlyIn(Dist.CLIENT)
public class BingoKeyBindings {
    public static KeyBinding OPEN_MENU;

    public static void register() {
        OPEN_MENU = new KeyBinding(
                "key.bingomalus.open_menu",
                GLFW.GLFW_KEY_B,
                "key.categories.bingomalus"
        );
        ClientRegistry.registerKeyBinding(OPEN_MENU);
    }
}
