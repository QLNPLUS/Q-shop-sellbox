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
        return resolve(stack, clientRules, clientCurrency);
    }

    public static PriceQuote resolve(ItemStack stack, List<PriceRule> rules, String defaultCurrency) {
        PriceRule base = null;
        for (PriceRule rule : rules) {
            if (rule.kind() == PriceRule.Kind.PRICE && rule.matches(stack)
                    && (base == null || rule.specificity() > base.specificity())) {
                base = rule;
            }
        }
        if (base == null) return null;
        double value = base.value();
        String currency = base.currency().isBlank() ? defaultCurrency : base.currency();
        for (PriceRule multiplier : rules) {
            if (multiplier.kind() != PriceRule.Kind.MULTIPLIER || !multiplier.matches(stack)) continue;
            value *= multiplier.value();
            if (!multiplier.currency().isBlank()) currency = multiplier.currency();
        }
        return Double.isFinite(value) && value > 0 ? new PriceQuote(value, currency) : null;
    }
}
