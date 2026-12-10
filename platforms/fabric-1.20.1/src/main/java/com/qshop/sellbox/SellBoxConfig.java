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
        for (String raw : next.priceRules) parsePriceRule(raw, rules, next.defaultCurrency);
        for (String raw : next.nbtMultipliers) parseMultiplier(raw, rules);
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
