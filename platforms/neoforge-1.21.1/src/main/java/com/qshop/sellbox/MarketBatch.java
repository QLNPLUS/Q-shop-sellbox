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

/** Pay a unit price in slot order. Each market can reach but not cross a new price tier. */
final class MarketBatch {
    private record Row(int slot, ItemStack original, PriceQuote quote) {}
    record Fill(int slot, ItemStack original, PriceQuote quote, int count, double proceeds) {}
    private final List<Row> rows = new ArrayList<>();

    void add(int slot, ItemStack stack, PriceQuote quote) {
        if (quote != null && quote.market() && quote.price() > 0) rows.add(new Row(slot, stack, quote));
    }

    void complete(Consumer<Fill> consumer) {
        // A callback on another item could have changed the quote or performed a nested sale.
        for (Row row : rows) {
            if (!row.quote.equals(SellBoxPrices.marketQuote(row.original))) return;
        }
        Map<String, Integer> allocated = new HashMap<>();
        for (Row row : rows) {
            PriceQuote q = row.quote;
            int used = allocated.getOrDefault(q.marketId(), 0);
            int count = Math.min(row.original.getCount(), q.remaining() - used);
            if (count <= 0) continue;
            double gain = CurrencyMath.multiply(q.price(), count, CurrencyRegistry.decimalsOf(q.currency()));
            if (!Double.isFinite(gain) || gain <= 0) continue;
            allocated.put(q.marketId(), used + count);
            consumer.accept(new Fill(row.slot, row.original, q, count, gain));
        }
    }

    static PriceQuote preview(AbstractContainerMenu menu, PriceQuote quote) {
        if (quote == null || !quote.market() || quote.price() <= 0) return quote;
        if ((menu instanceof SellBoxCommandMenu cmd && cmd.staleQuote())
                || (menu instanceof SellBoxMenu box && box.staleQuote())) return quote.outdated();
        return quote;
    }
}
