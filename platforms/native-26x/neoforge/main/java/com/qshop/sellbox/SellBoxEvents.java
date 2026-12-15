package com.qshop.sellbox;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@EventBusSubscriber(modid = SellBoxMod.MODID)
public final class SellBoxEvents {
    private static final Logger LOGGER = LoggerFactory.getLogger(SellBoxEvents.class);

    private SellBoxEvents() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        SellBoxCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        SellBoxConfig.refresh();
        SellBoxNetwork.broadcastPrices(event.getServer());
    }

    @SubscribeEvent
    public static void onConfigReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() != SellBoxConfig.SPEC) return;
        SellBoxConfig.refresh();
        if (net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer() != null) {
            SellBoxNetwork.broadcastPrices(net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer());
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        PendingCredits.join(player, player.level().getServer());
        SellBoxNetwork.sendPrices(player);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.containerMenu instanceof SellBoxCommandMenu menu)
            menu.settle(player);
    }
}
