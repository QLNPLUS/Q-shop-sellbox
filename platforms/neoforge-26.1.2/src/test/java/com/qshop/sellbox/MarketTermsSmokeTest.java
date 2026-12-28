package com.qshop.sellbox;

import java.util.Map;

/** Pure quote, recovery, bounds and unit-sale checks. No live registries or world required. */
public final class MarketTermsSmokeTest {
    private static long checks;
    private static void check(boolean good) {
        checks++;
        if (!good) throw new AssertionError("Market check #" + checks);
    }
    private static void reject(Runnable call) {
        try {
            call.run();
            throw new AssertionError("Invalid market accepted");
        } catch (IllegalArgumentException | ArithmeticException expected) { checks++; }
    }

    public static void run() {
        var p = MarketTerms.DEFAULT.with(Map.of("referenceTrades", 4.0, "randomAmplitudePercent", 3));
        var state = MarketTerms.State.EMPTY;
        var q1 = state.sell(p, 10, 3);
        check(q1.total() == 3 && q1.remaining(p) == 1 && q1.trend() == 10000);
        reject(() -> q1.sell(p, 11, 2));
        var q2 = q1.sell(p, 11, 1);
        check(q2.progress() == 0 && q2.total() == 4 && q2.trend() == 9500);
        check(q2.at(p, 36010).trend() == 9500);
        check(q2.at(p, 36011).trend() == 10000);
        var lower = p.with(Map.of("referenceTrades", 2));
        check(q1.remaining(lower) == 1 && q1.sell(lower, 17, 1).trend() == 9500);
        check(p.price(100, 9500, 200, 2) == 96.90);
        check(p.price(100, 9500, 200, 0) == 97);
        check(p.price(101, 4000, -300, 0) == 41);
        check(p.price(1, 4000, -300, 0) == 1);
        check(p.price(Double.NaN, 4000, -300, 4) == 0);
        check(p.price(Double.MAX_VALUE, 10000, 300, 4) == 0);
        for (int i = 0; i < 30; i++) state = state.sell(p, i, 4);
        check(state.trend() == 4000 && state.total() == 120);
        check(state.at(p, 36029).trend() == 4500);
        check(state.at(p, Long.MAX_VALUE).trend() == 10000);
        check(p.with(Map.of("recoveryPercent", 0)).recovery() == 0);
        reject(() -> p.with(Map.of("randomAmplitudePercent", 100)));
        reject(() -> p.with(Map.of("randomInterval", 0)));
        reject(() -> p.with(Map.of("referenceTrades", 0)));
        reject(() -> p.with(Map.of("referenceTrades", 1.1)));
        reject(() -> p.with(Map.of("minPricePercent", 0)));
        reject(() -> p.with(Map.of("dropPercent", Double.NaN)));
        reject(() -> p.with(Map.of("notKnown", 2)));
        reject(() -> p.with(Map.of("recoveryInterval", "60")));
        reject(() -> p.with(Map.of("randomAmplitudePercent", 1.111)));
        reject(() -> p.with(Map.of("dropPercent", -1)));
        check(MarketTerms.DEFAULT.with(p.fields()).equals(p));
        check(p.with(Map.of("referenceItems", 4)).equals(p));
        reject(() -> p.with(Map.of("referenceItems", 2, "referenceTrades", 4)));
        var hundred = MarketTerms.DEFAULT.with(Map.of("referenceItems", 100));
        var odd = MarketTerms.State.EMPTY.sell(hundred, 1, 1).sell(hundred, 2, 49);
        check(odd.progress() == 50 && odd.total() == 50 && odd.remaining(hundred) == 50);
        check(odd.sell(hundred, 3, 50).trend() == 9500);
        check(new PriceQuote(95,"coins","qa:i",100,1,1,false).percentChange().toPlainString().equals("-5"));
        check(new PriceQuote(101,"coins","qa:i",99,1,1,false).percentChange().toPlainString().equals("2.02"));
        check(new PriceQuote(1,"coins","qa:i",1,1,1,false).percentChange().signum() == 0);
        boolean varied = false;
        for (int i = 0; i < 20000; i++) {
            long tick = 36000L * i;
            int a = p.noise("market:iron", 173L, tick);
            int b = p.noise("market:iron", 173L, tick + 35999);
            check(a >= -300 && a <= 300);
            check(a == b);
            check(MarketTerms.DEFAULT.noise("market:iron", 173L, tick) == 0);
            check(p.price(1000, 4000, a, 0) >= 400);
            if (a != p.noise("market:iron", 173L, tick + 36000)) varied = true;
        }
        check(varied);
        System.out.println("QSHOP_SELLBOX_MARKET PASS " + checks);
    }
}
