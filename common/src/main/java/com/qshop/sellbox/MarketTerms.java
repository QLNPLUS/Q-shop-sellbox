package com.qshop.sellbox;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** A market is a throughput counter, not a shop entry. Monetary math is rounded once per item. */
public record MarketTerms(int referenceTrades, int drop, int floor, int recoveryInterval,
                          int recovery, int amplitude, int randomInterval) {
    public static final int PAR = 10_000; // percentage points x 100
    private static final Set<String> FIELDS = Set.of("referenceItems", "referenceTrades", "dropPercent", "minPricePercent",
            "recoveryInterval", "recoveryPercent", "randomAmplitudePercent", "randomInterval");
    public static final MarketTerms DEFAULT = new MarketTerms(100, 500, 4000, 1800, 500, 0, 1800);

    public MarketTerms {
        if (referenceTrades <= 0 || drop < 0 || drop > PAR || floor < 1 || floor > PAR
                || recoveryInterval < 1 || recovery < 0 || recovery > PAR || amplitude < 0
                || amplitude >= PAR || randomInterval < 1) throw new IllegalArgumentException("Invalid market parameters");
    }

    public MarketTerms with(Map<String, ?> changes) {
        if (!FIELDS.containsAll(changes.keySet())) throw new IllegalArgumentException("Unknown market parameter");
        if (changes.containsKey("referenceItems") && changes.containsKey("referenceTrades")
                && number(changes, "referenceItems", 0, 0) != number(changes, "referenceTrades", 0, 0))
            throw new IllegalArgumentException("Conflicting item thresholds");
        return new MarketTerms(number(changes, changes.containsKey("referenceItems")
                ? "referenceItems" : "referenceTrades", referenceTrades, 0),
                number(changes, "dropPercent", drop, 2), number(changes, "minPricePercent", floor, 2),
                number(changes, "recoveryInterval", recoveryInterval, 0),
                number(changes, "recoveryPercent", recovery, 2),
                number(changes, "randomAmplitudePercent", amplitude, 2),
                number(changes, "randomInterval", randomInterval, 0));
    }

    private static int number(Map<String, ?> changes, String name, int fallback, int shift) {
        if (!changes.containsKey(name)) return fallback;
        if (!(changes.get(name) instanceof Number n)) throw new IllegalArgumentException(name + " must be numeric");
        return new BigDecimal(n.toString()).movePointRight(shift).intValueExact();
    }

    public Map<String, Object> fields() {
        var values = new LinkedHashMap<String, Object>();
        values.put("referenceItems", referenceTrades);
        values.put("referenceTrades", referenceTrades); // Legacy name; also measured in items.
        values.put("dropPercent", drop / 100D);
        values.put("minPricePercent", floor / 100D);
        values.put("recoveryInterval", recoveryInterval);
        values.put("recoveryPercent", recovery / 100D);
        values.put("randomAmplitudePercent", amplitude / 100D);
        values.put("randomInterval", randomInterval);
        return values;
    }

    /** Stable, independent of query count, viewer, dimension, and reload order. */
    public int noise(String id, long salt, long gameTime) {
        if (amplitude == 0) return 0;
        long hash = salt;
        for (int i = 0; i < id.length(); i++) hash = (hash ^ id.charAt(i)) * 0x100000001b3L;
        long z = hash + (gameTime / (20L * randomInterval)) * 0x9e3779b97f4a7c15L;
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return Math.floorMod(z ^ (z >>> 31), amplitude * 2 + 1) - amplitude;
    }

    public double price(double base, int trend, int noise, int decimals) {
        if (base <= 0 || !Double.isFinite(base)) return 0;
        int places = Math.max(0, Math.min(4, decimals));
        BigDecimal value = BigDecimal.valueOf(base);
        BigDecimal raw = value.multiply(BigDecimal.valueOf((long) trend * (PAR + noise), 8));
        BigDecimal minimum = value.multiply(BigDecimal.valueOf(floor, 4)).setScale(places, RoundingMode.CEILING);
        double result = raw.setScale(places, RoundingMode.HALF_UP).max(minimum).doubleValue();
        return Double.isFinite(result) && result > 0 ? result : 0;
    }

    public record State(long total, int progress, int trend, long anchor) {
        public static final State EMPTY = new State(0, 0, PAR, 0);
        public State {
            if (total < 0 || progress < 0 || trend < 1 || trend > PAR || anchor < 0)
                throw new IllegalArgumentException("Corrupt market state");
        }

        public State at(MarketTerms t, long now) {
            int start = Math.max(t.floor, trend);
            long interval = 20L * t.recoveryInterval;
            long steps = Math.max(0L, now - anchor) / interval;
            if (start < PAR && steps > 0 && t.recovery > 0) {
                int updated = (int) Math.min(PAR, start + Math.min(PAR, steps) * t.recovery);
                return new State(total, progress, updated, anchor + steps * interval);
            }
            return start == trend ? this : new State(total, progress, start, anchor);
        }

        // A lower referenceTrades after reload may already be met. Do not retroactively
        // reprice accepted sales: trigger at most one step on the next successful item.
        public int remaining(MarketTerms t) { return Math.max(1, t.referenceTrades - progress); }

        public State sell(MarketTerms t, long now, int items) {
            if (items < 1 || items > remaining(t)) throw new IllegalArgumentException("Batch crosses a price step");
            State current = at(t, now);
            boolean step = items == remaining(t);
            int rate = step ? Math.max(t.floor, current.trend - t.drop) : current.trend;
            long count = total > Long.MAX_VALUE - items ? Long.MAX_VALUE : total + items;
            return new State(count, step ? 0 : progress + items, rate, now);
        }
    }
}
