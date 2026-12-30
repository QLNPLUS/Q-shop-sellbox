package com.qshop.sellbox;

import com.qshop.api.QShopAddonApi;
import com.qshop.currency.CurrencyRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

final class PendingCredits {
    private PendingCredits() {}

    static void join(ServerPlayer player, MinecraftServer server) {
        SellBoxSavedData data = SellBoxSavedData.get(server);
        data.recordPlayer(player.getUUID(), player.getGameProfile().name());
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
            if (pending.showActionBarNotification()) player.sendSystemMessage(message, true);
            if (pending.showChatNotification()) player.sendSystemMessage(message);
        }
    }
}
