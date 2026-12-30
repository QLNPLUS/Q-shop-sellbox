package com.qshop.sellbox;

import net.minecraft.world.item.ItemStack;
import java.util.List;

public final class SellBoxPrices {
    private static List<PriceRule> clientRules = List.of();
    private static String clientCurrency = "coins";

    private SellBoxPrices() {}

    public static List<PriceRule> serverRules() { return SellBoxConfig.rules(); }

    public static synchronized void setClientRules(String currency, List<PriceRule> rules) {
        clientCurrency = currency == null || currency.isBlank() ? "coins" : currency;
        clientRules = List.copyOf(rules);
    }

    public static synchronized void clearClientRules() {
        clientRules = List.of();
        clientCurrency = "coins";
    }

    public static PriceQuote resolve(ItemStack stack) {
        return resolve(stack, serverRules(), SellBoxConfig.defaultCurrency());
    }

    public static synchronized PriceQuote resolveClient(ItemStack stack) {
        return needsMarketQuote(stack) ? null : resolve(stack, clientRules, clientCurrency);
    }

    public static synchronized boolean needsMarketQuote(ItemStack stack) {
        PriceRule rule = bestPrice(stack, clientRules);
        return rule != null && !rule.marketId().isEmpty();
    }

    static boolean hasMarkets() {
        return serverRules().stream().anyMatch(rule -> !rule.marketId().isEmpty());
    }

    static PriceQuote marketQuote(ItemStack stack) {
        var rules = serverRules();
        var rule = bestPrice(stack, rules);
        if (rule == null || rule.marketId().isEmpty()) return null;
        return resolve(stack, rules, SellBoxConfig.defaultCurrency());
    }

    private static PriceRule bestPrice(ItemStack stack, List<PriceRule> rules) {
        PriceRule base = null;
        for (PriceRule rule : rules) {
            if (rule.kind() == PriceRule.Kind.PRICE && rule.matches(stack)
                    && (base == null || rule.specificity() > base.specificity())) {
                base = rule;
            }
        }
        return base;
    }

    public static PriceQuote resolve(ItemStack stack, List<PriceRule> rules, String defaultCurrency) {
        PriceRule base = bestPrice(stack, rules);
        if (base == null) return null;
        double value = base.value();
        String currency = base.currency().isBlank() ? defaultCurrency : base.currency();
        for (PriceRule multiplier : rules) {
            if (multiplier.kind() != PriceRule.Kind.MULTIPLIER || !multiplier.matches(stack)) continue;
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

}
