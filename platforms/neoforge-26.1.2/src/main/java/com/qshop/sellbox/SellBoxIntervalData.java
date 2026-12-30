package com.qshop.sellbox;

import net.minecraft.world.level.storage.ValueInput;

/** Exact legacy field on the native NeoForge 26 save path, independent of block registration. */
final class SellBoxIntervalData {
    private SellBoxIntervalData() {}

    static int read(ValueInput input) {
        return SellInterval.clamp(input.getLongOr("saleIntervalTicks", SellInterval.DEFAULT_TICKS));
    }
}
