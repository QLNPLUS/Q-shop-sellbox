package com.qshop.sellbox;

import com.qshop.api.CurrencyMath;
import com.qshop.currency.CurrencyRegistry;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The quote preview and settlement use identical slot order and allocation. Bundle split
 * across slots is allowed, but different components (names, damage etc.) never mix.
 */
final class MarketBatch {
    record SlotInput(int slot, ItemStack original) {}
    record Fill(PriceQuote quote, int count, List<SlotInput> slots) {}

    private static final class Group {
        final ItemStack sample;
        final PriceQuote quote;
        final List<SlotInput> slots = new ArrayList<>();
        int quantity;
        Group(ItemStack sample, PriceQuote quote) { this.sample = sample; this.quote = quote; }
    }

    private final List<Group> groups = new ArrayList<>();

    void add(int slot, ItemStack stack, PriceQuote quote) {
        if (quote == null || !quote.market() || quote.price() <= 0) return;
        Group match = null;
        for (Group existing : groups) {
            if (existing.quote.equals(quote) && ItemStack.isSameItemSameComponents(stack, existing.sample)) {
                match = existing;
                break;
            }
        }
        if (match == null) {
            match = new Group(stack, quote);
            groups.add(match);
        }
        match.slots.add(new SlotInput(slot, stack));
        match.quantity = Math.addExact(match.quantity, stack.getCount());
    }

    private PriceQuote allocate(ItemStack target, PriceQuote fallback, Consumer<Fill> consumer) {
        Map<String, Integer> allocated = new HashMap<>();
        for (Group group : groups) {
            PriceQuote q = group.quote;
            String id = q.marketId();
            int full = group.quantity / q.bundleSize();
            int used = allocated.getOrDefault(id, 0);
            int count = Math.min(full, Math.max(0, q.remaining() - used));
            double gain = CurrencyMath.multiply(q.price(), count, CurrencyRegistry.decimalsOf(q.currency()));
            if (!Double.isFinite(gain) || gain <= 0) { count = 0; gain = 0; }
            allocated.put(id, used + count);
            PriceQuote detail = q.preview(full, count, gain);
            if (target != null && ItemStack.isSameItemSameComponents(group.sample, target)) return detail;
            if (count > 0 && consumer != null) consumer.accept(new Fill(detail, count, group.slots));
        }
        return fallback;
    }

    void complete(Consumer<Fill> consumer) {
        // A price callback for an unrelated stack may have caused a nested sale or config reload.
        // Re-read the authoritative quotes once all callbacks finish, before touching a wallet.
        for (Group group : groups) {
            if (!group.quote.equals(SellBoxPrices.marketQuote(group.sample))) return;
        }
        allocate(null, null, consumer);
    }

    static PriceQuote preview(AbstractContainerMenu menu, ItemStack stack, PriceQuote quote) {
        if (quote == null || !quote.market() || quote.price() <= 0) return quote;
        if ((menu instanceof SellBoxCommandMenu cmd && cmd.staleQuote())
                || (menu instanceof SellBoxMenu box && box.staleQuote())) {
            return quote.preview(-2, 0, 0);
        }
        MarketBatch batch = new MarketBatch();
        if (menu instanceof SellBoxMenu || menu instanceof SellBoxCommandMenu) {
            for (int i = 0; i < 27; i++) {
                ItemStack each = menu.getSlot(i).getItem();
                if (!each.isEmpty()) batch.add(i, each, SellBoxPrices.marketQuote(each));
            }
            return batch.allocate(stack, quote.preview(0, 0, 0), null);
        }
        batch.add(0, stack, quote);
        return batch.allocate(stack, quote, null);
    }
}
