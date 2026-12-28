package com.qshop.sellbox;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SellBoxPrices {
    private static final Map<String, PriceRule> KJS_RULES = new LinkedHashMap<>();
    private static DynamicPriceResolver KJS_DYNAMIC_RESOLVER;
    private static List<PriceRule> CLIENT_RULES = List.of();
    private static String CLIENT_DEFAULT_CURRENCY = "coins";

    private SellBoxPrices() {}

    public static synchronized void setKubeJsPrice(String itemId, CompoundTag nbt,
                                                    double price, String currency) {
        if (!valid(itemId, price)) return;
        PriceRule rule = new PriceRule(itemId, nbt, price,
                currency == null || currency.isBlank() ? SellBoxConfig.defaultCurrency() : currency,
                PriceRule.Kind.PRICE, true);
        KJS_RULES.put(rule.key(), rule);
        broadcast();
    }

    public static synchronized boolean setKubeJsPrice(String itemId, CompoundTag nbt, double price,
                                                        String currency, String marketId) {
        if (!valid(itemId, price) || itemId.length() > 256 || price <= 0 || !SellBoxMarkets.validId(marketId)
                || (currency != null && currency.length() > 64)) return false;
        PriceRule rule = new PriceRule(itemId, nbt, price,
                currency == null || currency.isBlank() ? SellBoxConfig.defaultCurrency() : currency,
                PriceRule.Kind.PRICE, true, marketId);
        KJS_RULES.put(rule.key(), rule);
        broadcast();
        return true;
    }

    static synchronized void clearScriptMarkets() {
        if (KJS_RULES.values().removeIf(rule -> !rule.marketId().isEmpty())) broadcast();
    }

    static synchronized void serverStopped() {
        KJS_RULES.clear();
        KJS_DYNAMIC_RESOLVER = null;
    }

    public static synchronized void setKubeJsMultiplier(String itemId, CompoundTag nbt,
                                                         double multiplier, String currency) {
        if (!valid(itemId, multiplier) || multiplier < 0) return;
        PriceRule rule = new PriceRule(itemId, nbt, multiplier,
                currency == null ? "" : currency, PriceRule.Kind.MULTIPLIER, true);
        KJS_RULES.put(rule.key(), rule);
        broadcast();
    }

    public static synchronized void setKubeJsPriceFunction(DynamicPriceResolver resolver) {
        KJS_DYNAMIC_RESOLVER = resolver;
        broadcast();
    }

    public static synchronized boolean hasDynamicPriceFunction() {
        return KJS_DYNAMIC_RESOLVER != null;
    }

    public static synchronized List<PriceRule> serverRules() {
        List<PriceRule> rules = new ArrayList<>(SellBoxConfig.rules());
        rules.addAll(KJS_RULES.values());
        return List.copyOf(rules);
    }

    public static synchronized void setClientRules(String currency, List<PriceRule> rules) {
        CLIENT_DEFAULT_CURRENCY = currency == null || currency.isBlank() ? "coins" : currency;
        CLIENT_RULES = List.copyOf(rules);
    }

    public static synchronized void clearClientRules() {
        CLIENT_RULES = List.of();
    }

    public static PriceQuote resolve(ItemStack stack) {
        DynamicPriceResolver resolver;
        synchronized (SellBoxPrices.class) {
            resolver = KJS_DYNAMIC_RESOLVER;
        }
        var rules = serverRules();
        PriceRule base = bestPrice(stack, rules, true);
        if (resolver != null && (base == null || base.marketId().isEmpty())) {
            return resolver.resolve(stack.copy());
        }
        return resolve(stack, rules, SellBoxConfig.defaultCurrency(), base);
    }

    public static synchronized boolean needsMarketQuote(ItemStack stack) {
        PriceRule base = bestPrice(stack, CLIENT_RULES, true);
        return base != null && !base.marketId().isEmpty();
    }

    public static synchronized PriceQuote resolveClient(ItemStack stack) {
        return resolve(stack, CLIENT_RULES, CLIENT_DEFAULT_CURRENCY);
    }

    public static PriceQuote resolve(ItemStack stack, List<PriceRule> rules, String defaultCurrency) {
        return resolve(stack, rules, defaultCurrency, bestPrice(stack, rules, true));
    }

    static PriceQuote marketQuote(ItemStack stack) {
        var rules = serverRules();
        PriceRule base = bestPrice(stack, rules, true);
        if (base == null || base.marketId().isEmpty()) return null;
        return resolve(stack, rules, SellBoxConfig.defaultCurrency(), base);
    }

    static synchronized boolean hasMarkets() {
        return serverRules().stream().anyMatch(rule -> !rule.marketId().isEmpty());
    }

    private static PriceQuote resolve(ItemStack stack, List<PriceRule> rules, String defaultCurrency, PriceRule base) {
        if (base == null) return null;
        double value = base.value();
        String currency = base.currency().isBlank() ? defaultCurrency : base.currency();
        List<PriceRule> multipliers = matchingMultipliers(stack, rules);
        boolean hasKubeJsMultiplier = multipliers.stream().anyMatch(PriceRule::kubeJs);
        for (PriceRule multiplier : multipliers) {
            // KubeJS multipliers replace config multipliers, while all matching
            // rules within the selected source compose in declaration order.
            if (multiplier.kubeJs() != hasKubeJsMultiplier) continue;
            value *= multiplier.value();
            if (!multiplier.currency().isBlank()) currency = multiplier.currency();
        }
        // A disabled binding is still a binding. Do not let fallback providers sell
        // invalid bundle rules or zero-valued NBT overrides at another price.
        if (!Double.isFinite(value) || value <= 0) return base.marketId().isEmpty() ? null
                : new PriceQuote(0, currency, base.marketId(), 0, 0, -1, false);
        return base.marketId().isEmpty() ? new PriceQuote(value, currency)
                : SellBoxMarkets.quote(base, value, currency);
    }

    private static PriceRule bestPrice(ItemStack stack, List<PriceRule> rules, boolean preferKjs) {
        PriceRule best = null;
        for (PriceRule rule : rules) {
            if (rule.kind() != PriceRule.Kind.PRICE || !rule.matches(stack)) continue;
            if (best == null || compare(rule, best, preferKjs) > 0) best = rule;
        }
        return best;
    }

    private static List<PriceRule> matchingMultipliers(ItemStack stack, List<PriceRule> rules) {
        List<PriceRule> matches = new ArrayList<>();
        for (PriceRule rule : rules) {
            if (rule.kind() != PriceRule.Kind.MULTIPLIER || !rule.matches(stack)) continue;
            matches.add(rule);
        }
        return matches;
    }

    private static int compare(PriceRule left, PriceRule right, boolean preferKjs) {
        return SellBoxPolicy.compareRule(preferKjs, left.kubeJs(), left.specificity(),
                right.kubeJs(), right.specificity());
    }

    private static boolean valid(String itemId, double value) {
        return itemId != null && !itemId.isBlank() && Double.isFinite(value) && value >= 0;
    }

    private static void broadcast() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.getPlayerList() != null) {
            if (server.isSameThread()) SellBoxNetwork.broadcastPrices(server);
            else server.execute(() -> SellBoxNetwork.broadcastPrices(server));
        }
    }
}
