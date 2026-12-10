package com.qshop.sellbox;

import net.minecraft.network.chat.Component;

/** Whole-second display for Jade; the saved and scheduled interval remains exact ticks. */
public final class SellIntervalText {
    private SellIntervalText() {}

    public static Component configuredLine(int ticks) {
        if (ticks < SellInterval.TICKS_PER_SECOND) {
            String key = ticks == 1 ? "qshop_sellbox.jade.execution_interval_tick"
                    : "qshop_sellbox.jade.execution_interval_ticks";
            return Component.translatable(key, ticks);
        }
        return Component.translatable("qshop_sellbox.jade.interval", duration(ticks));
    }

    public static boolean showCountdown(int configuredTicks, int remainingTicks, boolean powered) {
        return !powered && configuredTicks >= SellInterval.TICKS_PER_SECOND && remainingTicks > 0;
    }

    public static Component duration(int ticks) {
        // Round up so a positive countdown never displays zero before the sale is due.
        int seconds = (int) ((Math.max(0L, ticks) + SellInterval.TICKS_PER_SECOND - 1)
                / SellInterval.TICKS_PER_SECOND);
        return Component.translatable(seconds == 1 ? "qshop_sellbox.duration.second" : "qshop_sellbox.duration.seconds",
                seconds);
    }
}
