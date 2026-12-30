package com.qshop.sellbox;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** Capture the market shown when a slot is filled, not a fresh one on every menu sync. */
final class MarketGuard {
    private final ServerPlayer player;
    private final ItemStack[] contents = new ItemStack[27];
    private final PriceQuote[] prices = new PriceQuote[27];

    MarketGuard(ServerPlayer player) { this.player = player; }

    void observe(IItemHandler inventory) {
        if (!SellBoxPrices.hasMarkets() && contents[0] == null) return;
        for (int i = 0; i < 27; i++) {
            var stack = inventory.getStackInSlot(i);
            if (contents[i] != null && ItemStack.matches(stack, contents[i])) continue;
            if (stack.isEmpty()) prices[i] = null;
            else if (contents[i] == null || !ItemStack.isSameItemSameComponents(contents[i], stack)) {
                prices[i] = SellBoxPrices.marketQuote(stack);
            }
            contents[i] = stack.copy();
        }
    }

    boolean current(IItemHandler inventory) {
        if (matches(inventory)) return true;
        player.displayClientMessage(BusinessNotice.mark(Component.translatable("qshop_sellbox.market.stale")), false);
        return false;
    }

    boolean matches(IItemHandler inventory) {
        for (int i = 0; i < 27; i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (stack.isEmpty()) continue;
            var quote = SellBoxPrices.marketQuote(stack);
            if (quote == null && prices[i] == null) continue;
            if (contents[i] == null || !ItemStack.matches(stack, contents[i])
                    || !java.util.Objects.equals(quote, prices[i])) {
                return false;
            }
        }
        return true;
    }
}
