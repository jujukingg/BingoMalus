package com.bingomalus;

import com.bingomalus.client.ClientInit;
import com.bingomalus.game.BingoServerEvents;
import com.bingomalus.network.BingoNetwork;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(BingoMalusMod.MOD_ID)
public class BingoMalusMod {
    public static final String MOD_ID = "bingomalus";

    public BingoMalusMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::onCommonSetup);

        MinecraftForge.EVENT_BUS.register(new BingoServerEvents());

        // Isolation stricte du code client pour zéro crash sur serveur dédié
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientInit.init());
    }

    private void onCommonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(BingoNetwork::register);
    }
}
