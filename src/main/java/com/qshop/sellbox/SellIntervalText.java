package com.qshop.sellbox;

import net.minecraft.network.chat.Component;

/** Localized exact durations shared by Settings and the optional Jade overlay. */
public final class SellIntervalText {
    private SellIntervalText() {}

    public static Component duration(int ticks) {
        if (ticks > SellInterval.TICKS_PER_SECOND) {
            return Component.translatable("qshop_sellbox.duration.seconds", SellInterval.exactSeconds(ticks));
        }
        return Component.translatable(ticks == 1 ? "qshop_sellbox.duration.one_tick" : "qshop_sellbox.duration.ticks",
                ticks);
    }
}
