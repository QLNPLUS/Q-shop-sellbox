package com.qshop.sellbox;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

final class SellBoxEvents {
    private static volatile MinecraftServer runningServer;
    private SellBoxEvents() {}

    static MinecraftServer server() { return runningServer; }

    static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) ->
                SellBoxCommand.register(dispatcher));
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            runningServer = server;
            MarketFence.start(server);
            SellBoxConfig.refresh();
        });
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, manager, success) -> {
            if (!success) return;
            SellBoxConfig.refresh();
            SellBoxNetwork.broadcastPrices(server);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> MarketFence.stopping());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            MarketFence.stopped();
            SellBoxMarkets.stop();
            if (runningServer == server) runningServer = null;
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            PendingCredits.join(handler.getPlayer(), server);
            SellBoxNetwork.sendPrices(handler.getPlayer());
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.getPlayer();
            if (player.containerMenu instanceof SellBoxCommandMenu menu) menu.settle(player);
        });
    }
}
