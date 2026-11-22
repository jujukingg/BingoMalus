package com.bingomalus.client;

import com.bingomalus.client.gui.BingoHudOverlay;
import com.bingomalus.client.gui.BingoWheelOverlay;
import com.mojang.authlib.minecraft.SocialInteractionsService;
import com.mojang.authlib.yggdrasil.YggdrasilSocialInteractionsService;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;

@OnlyIn(Dist.CLIENT)
public class ClientInit {
    private static final Logger LOGGER = LogManager.getLogger();

    public static void init() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(ClientInit::onClientSetup);

        MinecraftForge.EVENT_BUS.register(new ClientEvents());
        MinecraftForge.EVENT_BUS.register(new BingoHudOverlay());
        MinecraftForge.EVENT_BUS.register(new BingoWheelOverlay());
    }

    private static void onClientSetup(final FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            BingoKeyBindings.register();
            if (!FMLEnvironment.production) {
                enableDevChatAndMultiplayer();
            }
        });
    }

    /**
     * En environnement de développement Forge (token factice DONT_CRASH),
     * YggdrasilSocialInteractionsService laisse serversAllowed/chatAllowed à false.
     * On active ces champs non-final uniquement hors production pour pouvoir tester
     * le multijoueur et le chat/commandes en local.
     */
    private static void enableDevChatAndMultiplayer() {
        try {
            Minecraft mc = Minecraft.getInstance();
            SocialInteractionsService service = null;
            for (Field field : Minecraft.class.getDeclaredFields()) {
                if (SocialInteractionsService.class.isAssignableFrom(field.getType())) {
                    field.setAccessible(true);
                    service = (SocialInteractionsService) field.get(mc);
                    break;
                }
            }
            if (service instanceof YggdrasilSocialInteractionsService) {
                Field serversField = YggdrasilSocialInteractionsService.class.getDeclaredField("serversAllowed");
                serversField.setAccessible(true);
                serversField.setBoolean(service, true);

                Field chatField = YggdrasilSocialInteractionsService.class.getDeclaredField("chatAllowed");
                chatField.setAccessible(true);
                chatField.setBoolean(service, true);

                LOGGER.info("[BingoMalus] Mode dev : multijoueur et chat activés pour les tests locaux.");
            }
        } catch (Exception e) {
            LOGGER.warn("[BingoMalus] Impossible d'activer le chat/multijoueur en mode dev : {}", e.getMessage());
        }
    }
}
