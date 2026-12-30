package com.qshop.sellbox;

import com.qshop.api.QShopAddonApi;
import com.qshop.currency.CurrencyRegistry;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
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
            join(handler.getPlayer(), server);
            SellBoxNetwork.sendPrices(handler.getPlayer());
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.getPlayer();
            if (player.containerMenu instanceof SellBoxCommandMenu menu) menu.settle(player);
        });
    }

    static void join(ServerPlayer player, MinecraftServer server) {
        SellBoxSavedData data = SellBoxSavedData.get(server);
        data.recordPlayer(player.getUUID(), player.getGameProfile().getName());
        SellBoxSavedData.PendingResult pending = data.peekPending(player.getUUID());
        var currency = QShopAddonApi.currency();
        for (var entry : pending.earnings().entrySet()) {
            String id = entry.getKey();
            double amount = entry.getValue();
            if (CurrencyRegistry.get(id) == null || !Double.isFinite(amount) || amount <= 0D) continue;
            var receipt = SellBoxCredit.settle(new SellBoxCredit.Wallet() {
                public double balance() { return currency.getBalance(server, player.getUUID(), id); }
                public double deposit(double a) {
                    return currency.deposit(server, player.getUUID(), id, a, SellBoxSaleService.SOURCE, null, false);
                }
                public double restore(double b) {
                    return currency.set(server, player.getUUID(), id, b, SellBoxSaleService.SOURCE, null, false);
                }
            }, amount, CurrencyRegistry.decimalsOf(id));
            if (receipt.status() == SellBoxCredit.Status.UNCONFIRMED) {
                data.suspendPending(player.getUUID());
                SellBoxSaleService.suspendOwner(server, player.getUUID());
                return;
            }
            if (receipt.status() != SellBoxCredit.Status.CREDITED) continue;
            data.markPendingPaid(player.getUUID(), id);
            SellBoxSaleService.postCurrency(player, player.getUUID(), id, receipt, null);
            Component message = Component.translatable("qshop_sellbox.message.synced",
                    CurrencyRegistry.format(id, amount), CurrencyRegistry.displayName(id));
            if (pending.showActionBarNotification() || pending.showChatNotification()) message = BusinessNotice.mark(message);
            if (pending.showActionBarNotification()) player.displayClientMessage(message, true);
            if (pending.showChatNotification()) player.sendSystemMessage(message);
        }
    }
}
