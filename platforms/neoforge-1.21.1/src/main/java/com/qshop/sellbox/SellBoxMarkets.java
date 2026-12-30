package com.qshop.sellbox;

import com.google.gson.JsonParser;
import com.qshop.currency.CurrencyRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.slf4j.LoggerFactory;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Optional script overlay and file definitions. Never share records across world saves. */
public final class SellBoxMarkets {
    private static final Logger LOG = LoggerFactory.getLogger(SellBoxMarkets.class);
    private static Map<String, MarketTerms> files = Map.of();
    private static final Map<String, Map<String, Object>> scripts = new HashMap<>();
    private static final Set<String> warned = new HashSet<>();
    private SellBoxMarkets() {}

    static boolean validId(String id) {
        return id != null && id.length() <= 128 && id.indexOf(':') > 0
                && !id.endsWith(":") && ResourceLocation.tryParse(id) != null;
    }

    static synchronized boolean configure(List<? extends String> definitions) {
        var next = new LinkedHashMap<String, MarketTerms>();
        try {
            for (String text : definitions) {
                var obj = JsonParser.parseString(text).getAsJsonObject();
                var idField = obj.remove("marketId");
                if (idField == null || !idField.isJsonPrimitive() || !idField.getAsJsonPrimitive().isString())
                    throw new IllegalArgumentException("Missing marketId");
                String id = idField.getAsString();
                if (!validId(id) || next.containsKey(id)) throw new IllegalArgumentException("Invalid or duplicate market: " + id);
                var changes = new HashMap<String, Number>();
                for (var entry : obj.entrySet()) {
                    if (!entry.getValue().isJsonPrimitive() || !entry.getValue().getAsJsonPrimitive().isNumber())
                        throw new IllegalArgumentException("Expected number: " + entry.getKey());
                    changes.put(entry.getKey(), entry.getValue().getAsBigDecimal());
                }
                next.put(id, MarketTerms.DEFAULT.with(changes));
            }
        } catch (RuntimeException e) {
            LOG.error("Invalid Sell Box markets. Keeping last valid file definitions: {}", e.getMessage());
            return false;
        }
        files = Map.copyOf(next);
        warned.clear();
        return true;
    }

    public static synchronized boolean override(String id, Map<String, ?> patch) {
        if (!validId(id) || patch == null || patch.isEmpty()) return false;
        var merged = new LinkedHashMap<String, Object>(scripts.getOrDefault(id, Map.of()));
        if (patch.containsKey("referenceItems")) merged.remove("referenceTrades");
        if (patch.containsKey("referenceTrades")) merged.remove("referenceItems");
        merged.putAll(patch);
        try {
            files.getOrDefault(id, MarketTerms.DEFAULT).with(merged);
            scripts.put(id, Map.copyOf(merged));
            warned.remove(id);
            return true;
        } catch (RuntimeException bad) {
            LOG.warn("Ignoring invalid Sell Box market override for {}: {}", id, bad.getMessage());
            return false;
        }
    }

    public static synchronized boolean clear(String id) { return scripts.remove(id) != null; }

    public static void clearScripts() {
        synchronized (SellBoxMarkets.class) { scripts.clear(); }
        SellBoxPrices.clearScriptMarkets();
    }

    static void stop() {
        synchronized (SellBoxMarkets.class) {
            files = Map.of();
            scripts.clear();
            warned.clear();
        }
        SellBoxPrices.serverStopped();
    }

    private static synchronized MarketTerms terms(String id) {
        MarketTerms base = files.get(id);
        Map<String, Object> patch = scripts.get(id);
        if (patch != null) return (base == null ? MarketTerms.DEFAULT : base).with(patch);
        return base;
    }

    static Snapshot snapshot(String id) {
        MarketTerms terms = terms(id);
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (terms == null || server == null || !server.isSameThread() || server.overworld() == null) return null;
        long now = server.overworld().getGameTime();
        SellBoxMarketData data = SellBoxMarketData.get(server);
        var state = data.get(id, terms, now);
        if (state == null) return null;
        return new Snapshot(data, terms, state, now, terms.noise(id, data.salt(), now));
    }

    record Snapshot(SellBoxMarketData data, MarketTerms terms, MarketTerms.State state, long tick, int noise) {
        int remaining() { return state.remaining(terms); }
        void sell(String id, int count) { data.put(id, state.sell(terms, tick, count)); }
    }

    public static Map<String, Object> state(String id) {
        if (!validId(id)) return Map.of();
        var terms = terms(id);
        if (terms == null) return Map.of();
        var values = terms.fields();
        values.put("marketId", id);
        var snap = snapshot(id);
        boolean paused = snap != null && MarketFence.paused(id);
        values.put("paused", paused);
        values.put("valid", snap != null && !paused);
        if (snap != null) {
            values.put("totalItems", snap.state.total());
            values.put("totalTrades", snap.state.total()); // Old field name; counts items.
            values.put("progress", snap.state.progress());
            values.put("trendPercent", snap.state.trend() / 100D);
            values.put("randomPercent", snap.noise / 100D);
            values.put("remaining", snap.remaining());
        }
        return values;
    }

    static PriceQuote quote(PriceRule rule, double base, String currency) {
        String id = rule.marketId();
        var snap = snapshot(id);
        if (snap == null || MarketFence.paused(id) || CurrencyRegistry.get(currency) == null) {
            synchronized (SellBoxMarkets.class) {
                if (warned.add(id)) LOG.error("Pausing Sell Box rule {}: unavailable market {} or currency {}",
                        rule.itemId(), id, currency);
            }
            return new PriceQuote(0, currency, id, base, 0, -1, false);
        }
        int decimals = CurrencyRegistry.decimalsOf(currency);
        double original = snap.terms.price(base, MarketTerms.PAR, 0, decimals);
        double value = snap.terms.price(base, snap.state.trend(), snap.noise, decimals);
        return new PriceQuote(value, currency, id, original, snap.remaining(), snap.state.total(), false);
    }
}
