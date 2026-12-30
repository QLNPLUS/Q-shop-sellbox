package com.qshop.sellbox;

import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.List;

/** Forge COMMON config stored at config/qshop_sellbox-common.toml. */
public final class SellBoxConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.ConfigValue<String> DEFAULT_CURRENCY = BUILDER
            .comment("Currency used when a price rule does not specify one.")
            .define("defaultCurrency", "coins", value -> value instanceof String s && !s.isBlank());
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> PRICE_RULES = BUILDER
            .comment("item|price|currency[|nbt], for example minecraft:diamond|100|coins")
            .defineList("priceRules", List.of(), value -> value instanceof String s && !s.isBlank());
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> MARKETS = BUILDER
            .comment("JSON objects: marketId, referenceItems, dropPercent, minPricePercent, recoveryInterval,",
                    "recoveryPercent, randomAmplitudePercent and randomInterval. Intervals in seconds.")
            .defineListAllowEmpty("markets", List.of(), value -> value instanceof String s && !s.isBlank());
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> MARKET_RULES = BUILDER
            .comment("item|unit price|currency|marketId[|nbt]. A missing market pauses this rule.")
            .defineListAllowEmpty("marketRules", List.of(), value -> value instanceof String s && !s.isBlank());
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> NBT_MULTIPLIERS = BUILDER
            .comment("nbt|multiplier applies to every item; item|nbt|multiplier targets one item")
            .defineList("nbtMultipliers", List.of(), value -> value instanceof String s && !s.isBlank());
    public static final ForgeConfigSpec.BooleanValue SHOW_PRICE_TOOLTIP = BUILDER
            .comment("Whether item tooltips show the configured sell price.")
            .define("showPriceTooltip", true);
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> PRICE_TOOLTIP_CURRENCIES = BUILDER
            .comment("Currency IDs allowed in item price tooltips. Leave empty to show all currencies.")
            .defineList("priceTooltipCurrencies", List.of(), value -> value instanceof String s && !s.isBlank());
    public static final ForgeConfigSpec.BooleanValue ENABLE_LAYOUT_DEBUG = BUILDER
            .comment("DEBUG ONLY. Enables the F8 GUI layout editor. Disabled by default.")
            .define("enableLayoutDebug", false);
    public static final ForgeConfigSpec.BooleanValue DEBUG_DYNAMIC_PRICE = BUILDER
            .comment("DEBUG ONLY. Logs the item, NBT and result of every dynamic KubeJS price call.")
            .define("debugDynamicPrice", false);
    public static final ForgeConfigSpec.BooleanValue COMMAND_REQUIRES_PERMISSION = BUILDER
            .comment("Require permission level 2 to use /sellbox. Disabled by default.")
            .define("commandRequiresPermission", false);
    public static final ForgeConfigSpec.BooleanValue SELL_SOUND = BUILDER
            .comment("Whether a successful /sellbox sale plays QShop's trade sound. Enabled by default.")
            .define("sellSound", true);
    public static final ForgeConfigSpec.BooleanValue BLOCK_SELL_SOUND = BUILDER
            .comment("Whether a sell box block sale plays QShop's trade sound to the owner. Enabled by default.")
            .define("blockSellSound", true);
    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private static List<PriceRule> cachedRules = List.of();

    private SellBoxConfig() {}

    public static synchronized void refresh() {
        List<PriceRule> rules = new ArrayList<>();
        // When a market and an old fixed rule have the same specificity the explicit market wins.
        for (String raw : MARKET_RULES.get()) {
            try { rules.add(parseMarketRule(raw)); }
            catch (RuntimeException error) {
                org.slf4j.LoggerFactory.getLogger(SellBoxConfig.class).error(
                        "Invalid marketRules entry: {}. Keeping last valid price rules.", error.getMessage());
                return;
            }
        }
        for (String raw : PRICE_RULES.get()) parsePriceRule(raw, rules);
        for (String raw : NBT_MULTIPLIERS.get()) parseMultiplier(raw, rules);
        // A bad reload must not replace just one half of the pricing table.
        if (SellBoxMarkets.configure(MARKETS.get())) cachedRules = List.copyOf(rules);
    }

    public static synchronized List<PriceRule> rules() {
        return cachedRules;
    }

    public static String defaultCurrency() {
        String currency = DEFAULT_CURRENCY.get();
        return currency == null || currency.isBlank() ? "coins" : currency;
    }

    public static boolean showPriceTooltip() {
        return SHOW_PRICE_TOOLTIP.get();
    }

    public static List<String> priceTooltipCurrencies() {
        List<String> currencies = new ArrayList<>();
        for (String currency : PRICE_TOOLTIP_CURRENCIES.get()) {
            if (currency != null && !currency.isBlank()) currencies.add(currency.trim());
        }
        return List.copyOf(currencies);
    }

    public static boolean layoutDebugEnabled() {
        return ENABLE_LAYOUT_DEBUG.get();
    }

    public static boolean debugDynamicPrice() {
        return DEBUG_DYNAMIC_PRICE.get();
    }

    public static boolean commandRequiresPermission() {
        return COMMAND_REQUIRES_PERMISSION.get();
    }

    public static boolean sellSoundEnabled() {
        return SELL_SOUND.get();
    }

    public static boolean blockSellSoundEnabled() {
        return BLOCK_SELL_SOUND.get();
    }

    private static PriceRule parseMarketRule(String raw) {
        String[] parts = raw.split("\\|", 5);
        if (parts.length < 4) throw new IllegalArgumentException("Expected item|unitPrice|currency|marketId[|nbt]");
        String item = parts[0].trim(), id = parts[3].trim();
        double price = Double.parseDouble(parts[1].trim());
        String currency = parts[2].isBlank() ? defaultCurrency() : parts[2].trim();
        if (!valid(item, price) || price <= 0 || item.length() > 256 || currency.length() > 64
                || !SellBoxMarkets.validId(id))
            throw new IllegalArgumentException("Invalid market rule for " + item);
        if (parts.length == 5 && !parts[4].trim().startsWith("{")) {
            // Suppress a fallback fixed price for this item while keeping unrelated entries available.
            org.slf4j.LoggerFactory.getLogger(SellBoxConfig.class).error(
                    "Sell Box rule {} disabled. Convert dev.1 price to a unit price and remove quantity before optional NBT.", item);
            return new PriceRule(item, new CompoundTag(), 0, currency, PriceRule.Kind.PRICE, false, id);
        }
        var nbt = parts.length == 5 ? NbtStrings.parse(parts[4].trim()) : new CompoundTag();
        return new PriceRule(item, nbt, price, currency, PriceRule.Kind.PRICE, false, id);
    }

    private static void parsePriceRule(String raw, List<PriceRule> rules) {
        try {
            String[] parts = raw.split("\\|", 4);
            if (parts.length < 2) return;
            String itemId = parts[0].trim();
            double price = Double.parseDouble(parts[1].trim());
            String currency = parts.length >= 3 && !parts[2].isBlank()
                    ? parts[2].trim() : defaultCurrency();
            CompoundTag nbt = parts.length == 4 ? NbtStrings.parse(parts[3].trim()) : new CompoundTag();
            if (valid(itemId, price)) {
                rules.add(new PriceRule(itemId, nbt, price, currency, PriceRule.Kind.PRICE, false));
            }
        } catch (Exception ignored) {
            // Ignore one malformed optional rule and keep the remaining config usable.
        }
    }

    private static void parseMultiplier(String raw, List<PriceRule> rules) {
        try {
            String[] parts = raw.split("\\|", 3);
            if (parts.length == 2) {
                addMultiplier(rules, "*", parts[0], parts[1]);
            } else if (parts.length == 3) {
                addMultiplier(rules, parts[0].trim(), parts[1], parts[2]);
            }
        } catch (Exception ignored) {
            // Ignore one malformed optional rule and keep the remaining config usable.
        }
    }

    private static void addMultiplier(List<PriceRule> rules, String itemId, String nbtText,
                                      String multiplierText) {
        double multiplier = Double.parseDouble(multiplierText.trim());
        CompoundTag nbt = NbtStrings.parse(nbtText.trim());
        if (valid(itemId, multiplier) && multiplier >= 0) {
            rules.add(new PriceRule(itemId, nbt, multiplier, "",
                    PriceRule.Kind.MULTIPLIER, false));
        }
    }

    private static boolean valid(String itemId, double value) {
        return itemId != null && !itemId.isBlank() && Double.isFinite(value) && value >= 0;
    }
}
