package com.qshop.sellbox;

import net.minecraft.network.chat.Component;

/** Whole-second display for Jade; the saved and scheduled interval remains exact ticks. */
public final class SellIntervalText {
    private SellIntervalText() {}

    public static Component configuredDuration(int ticks) {
        return ticks < SellInterval.TICKS_PER_SECOND
                ? Component.translatable("qshop_sellbox.duration.less_than_one_second")
                : duration(ticks);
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
