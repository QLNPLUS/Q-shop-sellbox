package com.qshop.sellbox;

import net.minecraft.network.chat.Component;

/** Whole-second display for Jade; the saved and scheduled interval remains exact ticks. */
public final class SellIntervalText {
    private SellIntervalText() {}

    public static Component duration(int ticks) {
        // Round up so a positive countdown never displays zero before the sale is due.
        int seconds = (int) ((Math.max(0L, ticks) + SellInterval.TICKS_PER_SECOND - 1)
                / SellInterval.TICKS_PER_SECOND);
        return Component.translatable(seconds == 1 ? "qshop_sellbox.duration.second" : "qshop_sellbox.duration.seconds",
                seconds);
    }
}
