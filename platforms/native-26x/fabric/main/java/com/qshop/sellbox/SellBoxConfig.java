package com.qshop.sellbox;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.CompoundTag;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

/** Native Fabric JSON, with the same logical settings/rule syntax as the other targets. */
public final class SellBoxConfig {
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(SellBoxMod.MODID);
    static final String FILE = "qshop_sellbox.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int MAX_RULES = 1024;
    private static final int MAX_SYNC_RULES = 2048;
    private static final long MAX_FILE_BYTES = 1_048_576;
    private static volatile Settings settings = new Settings();
    private static volatile List<PriceRule> cachedRules = List.of();

    private SellBoxConfig() {}

    public static synchronized void refresh() {
        refresh(FabricLoader.getInstance().getConfigDir().resolve(FILE));
    }

    static synchronized void refresh(Path path) {
        Settings next = new Settings();
        try {
            if (Files.notExists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, GSON.toJson(next) + "\n", StandardOpenOption.CREATE_NEW);
            } else {
                if (Files.size(path) > MAX_FILE_BYTES) throw new IOException("Config exceeds 1 MiB");
                try (var reader = Files.newBufferedReader(path)) {
                    next = parse(JsonParser.parseReader(reader).getAsJsonObject());
                }
            }
        } catch (IOException | RuntimeException failure) {
            LOGGER.warn("Cannot read {}; leaving the file unchanged and retaining last usable Sell Box config",
                    path.getFileName(), failure);
            return;
        }
        List<PriceRule> rules = new ArrayList<>();
        // Market rows precede equally specific fixed-price entries.
        try {
            for (String raw : next.marketRules) rules.add(parseMarketRule(raw, next.defaultCurrency));
        } catch (RuntimeException failure) {
            LOGGER.error("Invalid marketRules entry, retaining last usable Sell Box config: {}", failure.getMessage());
            return;
        }
        for (String raw : next.priceRules) parsePriceRule(raw, rules, next.defaultCurrency);
        for (String raw : next.nbtMultipliers) parseMultiplier(raw, rules);
        if (rules.size() > MAX_SYNC_RULES) {
            LOGGER.error("Over {} Sell Box price rules and multipliers, retaining last usable config", MAX_SYNC_RULES);
            return;
        }
        if (!SellBoxMarkets.configure(next.markets)) return;
        settings = next;
        cachedRules = List.copyOf(rules);
    }

    private static Settings parse(JsonObject root) {
        Settings result = new Settings();
        JsonElement currency = root.get("defaultCurrency");
        if (currency != null && currency.isJsonPrimitive() && currency.getAsJsonPrimitive().isString()) {
            String value = currency.getAsString().trim();
            if (!value.isBlank() && value.length() <= 64) result.defaultCurrency = value;
        }
        result.markets = marketEntries(root, "markets", true);
        result.marketRules = marketEntries(root, "marketRules", false);
        result.priceRules = strings(root.get("priceRules"), MAX_RULES);
        result.nbtMultipliers = strings(root.get("nbtMultipliers"), MAX_RULES);
        result.priceTooltipCurrencies = strings(root.get("priceTooltipCurrencies"), 256);
        result.showPriceTooltip = bool(root, "showPriceTooltip", result.showPriceTooltip);
        result.enableLayoutDebug = bool(root, "enableLayoutDebug", result.enableLayoutDebug);
        result.debugDynamicPrice = bool(root, "debugDynamicPrice", result.debugDynamicPrice);
        result.commandRequiresPermission = bool(root, "commandRequiresPermission", result.commandRequiresPermission);
        result.sellSound = bool(root, "sellSound", result.sellSound);
        result.blockSellSound = bool(root, "blockSellSound", result.blockSellSound);
        return result;
    }

    private static List<String> strings(JsonElement element, int cap) {
        if (element == null || !element.isJsonArray()) return List.of();
        List<String> result = new ArrayList<>();
        for (var item : element.getAsJsonArray()) {
            if (result.size() >= cap) break;
            if (item.isJsonPrimitive() && item.getAsJsonPrimitive().isString()) {
                String value = item.getAsString();
                if (!value.isBlank() && value.length() <= 16384) result.add(value.trim());
            }
        }
        return List.copyOf(result);
    }

    private static boolean bool(JsonObject root, String key, boolean fallback) {
        JsonElement value = root.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()
                ? value.getAsBoolean() : fallback;
    }

    private static final class Settings {
        private String defaultCurrency = "coins";
        private List<String> markets = List.of();
        private List<String> marketRules = List.of();
        private List<String> priceRules = List.of();
        private List<String> nbtMultipliers = List.of();
        private List<String> priceTooltipCurrencies = List.of();
        private boolean showPriceTooltip = true;
        private boolean enableLayoutDebug;
        private boolean debugDynamicPrice;
        private boolean commandRequiresPermission;
        private boolean sellSound = true;
        private boolean blockSellSound = true;
    }

    public static List<PriceRule> rules() { return cachedRules; }
    public static String defaultCurrency() { return settings.defaultCurrency; }
    public static boolean showPriceTooltip() { return settings.showPriceTooltip; }
    public static List<String> priceTooltipCurrencies() { return settings.priceTooltipCurrencies; }
    public static boolean layoutDebugEnabled() { return settings.enableLayoutDebug; }
    public static boolean debugDynamicPrice() { return settings.debugDynamicPrice; }
    public static boolean commandRequiresPermission() { return settings.commandRequiresPermission; }
    public static boolean sellSoundEnabled() { return settings.sellSound; }
    public static boolean blockSellSoundEnabled() { return settings.blockSellSound; }

    private static PriceRule parseMarketRule(String raw, String defaultCurrency) {
        String[] parts = raw.split("\\|", 5);
        if (parts.length < 4) throw new IllegalArgumentException("Expected item|unitPrice|currency|marketId[|nbt]");
        String item = parts[0].trim(), id = parts[3].trim();
        double price = Double.parseDouble(parts[1].trim());
        String currency = parts[2].isBlank() ? defaultCurrency : parts[2].trim();
        if (!valid(item, price) || price <= 0 || item.length() > 256 || currency.length() > 64
                || !SellBoxMarkets.validId(id))
            throw new IllegalArgumentException("Invalid market rule for " + item);
        if (parts.length == 5 && !parts[4].trim().startsWith("{")) {
            // Suppress a fallback fixed price for this item while keeping unrelated entries available.
            LOGGER.error(
                    "Sell Box rule {} disabled. Convert dev.1 price to a unit price and remove quantity before optional NBT.", item);
            return new PriceRule(item, new CompoundTag(), 0, currency, PriceRule.Kind.PRICE, id);
        }
        var nbt = parts.length == 5 ? NbtStrings.parse(parts[4].trim()) : new CompoundTag();
        return new PriceRule(item, nbt, price, currency, PriceRule.Kind.PRICE, id);
    }

    // Never truncate a market table: a dropped override could inadvertently pay a fixed fallback.
    private static List<String> marketEntries(JsonObject root, String key, boolean allowObject) {
        JsonElement value = root.get(key);
        if (value == null) return List.of();
        if (!value.isJsonArray() || value.getAsJsonArray().size() > MAX_RULES)
            throw new IllegalArgumentException("Expected an array of up to " + MAX_RULES + " " + key);
        List<String> entries = new ArrayList<>();
        for (var entry : value.getAsJsonArray()) {
            String row;
            if (allowObject && entry.isJsonObject()) row = entry.toString();
            else if (entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isString()) row = entry.getAsString().trim();
            else throw new IllegalArgumentException("Invalid entry in " + key);
            if (row.isEmpty() || row.length() > 16384)
                throw new IllegalArgumentException("Invalid length for " + key + " entry");
            entries.add(row);
        }
        return List.copyOf(entries);
    }

    private static void parsePriceRule(String raw, List<PriceRule> rules, String defaultCurrency) {
        try {
            String[] parts = raw.split("\\|", 4);
            if (parts.length < 2) return;
            String itemId = parts[0].trim();
            double price = Double.parseDouble(parts[1].trim());
            String currency = parts.length >= 3 && !parts[2].isBlank()
                    ? parts[2].trim() : defaultCurrency;
            CompoundTag nbt = parts.length == 4 ? NbtStrings.parse(parts[3].trim()) : new CompoundTag();
            if (valid(itemId, price)) {
                rules.add(new PriceRule(itemId, nbt, price, currency, PriceRule.Kind.PRICE));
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
                    PriceRule.Kind.MULTIPLIER));
        }
    }

    private static boolean valid(String itemId, double value) {
        return itemId != null && !itemId.isBlank() && Double.isFinite(value) && value >= 0;
    }
}
