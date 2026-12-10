package com.qshop.sellbox;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Shared interval rules for server, menu, settings editor, and the optional Jade view. */
public final class SellInterval {
    public static final int TICKS_PER_SECOND = 20;
    public static final int MIN_TICKS = 1;
    public static final int MAX_TICKS = Math.toIntExact(20L * 60 * 60 * 24 * 7);
    public static final int DEFAULT_TICKS = 1200;

    private static final BigDecimal MIN = BigDecimal.valueOf(MIN_TICKS);
    private static final BigDecimal MAX = BigDecimal.valueOf(MAX_TICKS);

    private SellInterval() {}

    public static int clamp(long ticks) {
        return (int) Math.max(MIN_TICKS, Math.min(ticks, MAX_TICKS));
    }

    public static int remainingTicks(int configuredTicks, long now, long next) {
        return now >= 0L && next > now ? (int) Math.min(next - now, configuredTicks) : configuredTicks;
    }

    public static boolean wholeSeconds(int ticks) {
        return ticks % TICKS_PER_SECOND == 0;
    }

    public static String exactSeconds(int ticks) {
        return BigDecimal.valueOf(ticks).divide(BigDecimal.valueOf(TICKS_PER_SECOND))
                .stripTrailingZeros().toPlainString();
    }

    enum Unit {
        SECONDS("qshop_sellbox.unit.seconds", TICKS_PER_SECOND),
        MINUTES("qshop_sellbox.unit.minutes", TICKS_PER_SECOND * 60),
        HOURS("qshop_sellbox.unit.hours", TICKS_PER_SECOND * 60 * 60),
        GAME_DAYS("qshop_sellbox.unit.game_days", 24000),
        TICKS("qshop_sellbox.unit.ticks", 1);

        final String translationKey;
        private final BigDecimal scale;

        Unit(String translationKey, int ticks) {
            this.translationKey = translationKey;
            this.scale = BigDecimal.valueOf(ticks);
        }

        Unit next() {
            Unit[] values = values();
            return values[(ordinal() + 1) % values.length];
        }

        boolean accepts(String input) {
            if (input.length() > 16) return false;
            return this == TICKS ? input.matches("[0-9]*") : input.matches("[0-9]*(?:\\.[0-9]{0,8})?");
        }

        String format(int ticks) {
            return BigDecimal.valueOf(ticks).divide(scale, 8, RoundingMode.HALF_UP)
                    .stripTrailingZeros().toPlainString();
        }

        int read(String input, int fallback) {
            if (!accepts(input) || input.isEmpty() || input.equals(".")) return fallback;
            return new BigDecimal(input).multiply(scale).max(MIN).min(MAX)
                    .setScale(0, RoundingMode.HALF_UP).intValueExact();
        }
    }

    /** A unit change is a projection of the canonical ticks, never a new interval edit. */
    static final class Editor {
        private int sourceTicks;
        private int draftTicks;
        private Unit unit;
        private boolean unitChosen;
        private String text;
        private String projected;

        Editor(int ticks) {
            load(clamp(ticks));
        }

        Unit unit() { return unit; }
        String text() { return text; }
        void edit(String value) { text = value; }

        int ticks() {
            return text.equals(projected) ? draftTicks : unit.read(text, draftTicks);
        }

        void cycle() {
            draftTicks = ticks();
            unitChosen = true;
            unit = unit.next();
            project();
        }

        void refresh(int ticks) {
            int validated = clamp(ticks);
            if (text.equals(projected) && draftTicks == sourceTicks) {
                load(validated);
            } else {
                // A fresh server snapshot may update the source but not a pending local edit.
                sourceTicks = validated;
            }
        }

        private void load(int ticks) {
            draftTicks = sourceTicks = ticks;
            if (!unitChosen) unit = wholeSeconds(ticks) ? Unit.SECONDS : Unit.TICKS;
            project();
        }

        private void project() {
            text = projected = unit.format(draftTicks);
        }
    }
}
