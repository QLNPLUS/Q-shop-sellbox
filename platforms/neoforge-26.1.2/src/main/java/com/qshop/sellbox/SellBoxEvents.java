package com.qshop.sellbox;

import com.qshop.api.QShopAddonApi;
import com.qshop.currency.CurrencyRegistry;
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
        MarketFence.start(event.getServer());
        SellBoxConfig.refresh();
        SellBoxNetwork.broadcastPrices(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStopping(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        MarketFence.stopping();
    }

    @SubscribeEvent
    public static void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        MarketFence.stopped();
        SellBoxMarkets.stop();
    }

    public static void onConfigReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() != SellBoxConfig.SPEC) return;
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server != null) server.execute(() -> {
            SellBoxConfig.refresh();
            SellBoxNetwork.broadcastPrices(server);
        });
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var server = player.level().getServer();
        var uuid = player.getUUID();
        SellBoxSavedData data = SellBoxSavedData.get(server);
        data.recordPlayer(uuid, player.getGameProfile().name());
        SellBoxSavedData.PendingResult pending = data.pendingSnapshot(uuid);
        var currency = QShopAddonApi.currency();
        for (var entry : pending.earnings().entrySet()) {
            String id = entry.getKey();
            double amount = entry.getValue();
            if (CurrencyRegistry.get(id) == null) continue;
            SellBoxCredit.Receipt receipt = SellBoxCredit.settle(new SellBoxCredit.Wallet() {
                public double balance() { return currency.getBalance(server, uuid, id); }
                public double deposit(double value) {
                    return currency.deposit(server, uuid, id, value, SellBoxSaleService.SOURCE, null, false);
                }
                public double restore(double balance) {
                    return currency.set(server, uuid, id, balance, SellBoxSaleService.SOURCE, null, false);
                }
            }, amount, CurrencyRegistry.decimalsOf(id));
            if (receipt.status() == SellBoxCredit.Status.UNCONFIRMED) {
                data.fencePending(uuid, id);
                LOGGER.error("Sell Box: ambiguous migrated wallet credit for {} ({}); pending claim retained and fenced", uuid, id);
                continue;
            }
            if (receipt.status() != SellBoxCredit.Status.CREDITED) continue;
            data.commitPending(uuid, id, amount);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.qshop.api.CurrencyChangedEvent(
                    player, uuid, id, receipt.before(), receipt.after(), SellBoxSaleService.SOURCE, null));
            com.qshop.kubejs.QShopCurrencyEvents.post(player, id, receipt.before(), receipt.after(),
                    SellBoxSaleService.SOURCE, null);
            net.minecraft.network.chat.Component message = net.minecraft.network.chat.Component.translatable(
                    "qshop_sellbox.message.synced", format(entry.getValue()),
                    CurrencyRegistry.displayName(entry.getKey()));
            if (pending.showActionBarNotification() || pending.showChatNotification()) message = BusinessNotice.mark(message);
            if (pending.showActionBarNotification()) player.sendSystemMessage(message, true);
            if (pending.showChatNotification()) player.sendSystemMessage(message);
        }
        SellBoxNetwork.sendPrices(player);
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && player.containerMenu instanceof SellBoxCommandMenu menu) {
            // Settle the temporary /sellbox slots even if the connection drops without
            // the client sending a container-close packet.
            menu.settle(player);
        }
    }

    private static String format(double value) {
        return Math.abs(value - Math.rint(value)) < 0.000001D
                ? String.format(java.util.Locale.ROOT, "%.0f", value)
                : String.format(java.util.Locale.ROOT, "%.2f", value);
    }
}
