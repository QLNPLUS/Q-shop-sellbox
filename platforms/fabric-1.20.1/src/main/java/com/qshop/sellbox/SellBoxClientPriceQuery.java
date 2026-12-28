package com.qshop.sellbox;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.world.item.ItemStack;

/** Physical-client adapter for optional scripts. No client-only or KubeJS classes here. */
public final class SellBoxClientPriceQuery {
    private SellBoxClientPriceQuery() {}
    private static BiConsumer<ItemStack, Consumer<PriceQuote>> handler;
    public static void register(BiConsumer<ItemStack, Consumer<PriceQuote>> query) { handler = query; }
    public static void query(ItemStack stack, Consumer<PriceQuote> callback) {
        if (handler != null) handler.accept(stack, callback);
    }
}
