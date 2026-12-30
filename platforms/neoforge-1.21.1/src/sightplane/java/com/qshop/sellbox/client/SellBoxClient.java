package com.qshop.sellbox.client;

import com.qshop.currency.Currency;
import com.qshop.currency.CurrencyDisplays;
import com.qshop.sellbox.SellBoxMod;
import com.qshop.sellbox.SellBoxNetwork;
import com.qshop.sellbox.SellBoxPrices;
import com.qshop.sellbox.SellBoxCommandScreen;
import com.qshop.sellbox.SellBoxScreen;
import com.qshop.sellbox.PriceQuote;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.fml.common.EventBusSubscriber;

import java.util.HashMap;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

@EventBusSubscriber(modid = SellBoxMod.MODID, value = Dist.CLIENT)
public final class SellBoxClient {
    private static boolean showPriceTooltip = true;
    private static boolean hasDynamicPriceFunction;
    private static int nextPriceRequestId;
    private static final Map<String, String> CURRENCY_DISPLAY_NAMES = new HashMap<>();
    private static final Map<String, Currency> CURRENCIES = new HashMap<>();
    private static final Set<String> PRICE_TOOLTIP_CURRENCIES = new HashSet<>();
    private static final Map<String, PriceQuote> DYNAMIC_PRICE_CACHE = new HashMap<>();
    private static final Map<String, Long> MARKET_REFRESH = new HashMap<>();
    private static final Set<String> DYNAMIC_NO_PRICE = new HashSet<>();
    private static final Map<Integer, String> PENDING_PRICE_REQUESTS = new HashMap<>();
    private static final Map<String, List<Consumer<PriceQuote>>> PRICE_CALLBACKS = new HashMap<>();

    private SellBoxClient() {}

    public static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(SellBoxMod.SELL_BOX_MENU.get(), SellBoxScreen::new);
        event.register(SellBoxMod.SELL_BOX_COMMAND_MENU.get(), SellBoxCommandScreen::new);
        SellBoxExternalUi.register();
    }

    public static void applyOwners(SellBoxNetwork.SyncOwnersPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        Object origin=SellBoxExternalUi.originalFor(minecraft.screen);
        if (origin instanceof SellBoxScreen screen&&minecraft.player!=null&&minecraft.player.containerMenu==screen.getMenu()
                && screen.getMenu().pos().equals(packet.pos())) {
            screen.getMenu().setOwnerData(packet.owner(), packet.ownerName());
            screen.getMenu().setSettingsData(packet.sellMode(), packet.saleIntervalTicks(),
                    packet.showActionBarNotification(), packet.showChatNotification(),
                    packet.onlyOwnerCanOpen());
            screen.refreshIntervalInput();
        }
    }

    public static void applyPrices(SellBoxNetwork.SyncPricesPacket packet) {
        SellBoxPrices.setClientRules(packet.defaultCurrency(), packet.rules());
        showPriceTooltip = packet.showPriceTooltip();
        hasDynamicPriceFunction = packet.hasDynamicPriceFunction();
        CURRENCY_DISPLAY_NAMES.clear();
        CURRENCY_DISPLAY_NAMES.putAll(packet.currencyDisplayNames());
        CURRENCIES.clear();
        for (Currency c : packet.currencies()) {
            CURRENCIES.put(c.id, c);
        }
        PRICE_TOOLTIP_CURRENCIES.clear();
        PRICE_TOOLTIP_CURRENCIES.addAll(packet.priceTooltipCurrencies());
        DYNAMIC_PRICE_CACHE.clear();
        MARKET_REFRESH.clear();
        DYNAMIC_NO_PRICE.clear();
        PENDING_PRICE_REQUESTS.clear();
        PRICE_CALLBACKS.clear();
    }

    public static void applyPriceResult(SellBoxNetwork.PriceResultPacket packet) {
        String key = PENDING_PRICE_REQUESTS.remove(packet.requestId());
        if (key == null) return;
        PriceQuote quote = packet.quote();
        if (MARKET_REFRESH.containsKey(key)) MARKET_REFRESH.put(key, net.minecraft.Util.getMillis() + 750L);
        if (quote != null) {
            DYNAMIC_NO_PRICE.remove(key);
            DYNAMIC_PRICE_CACHE.put(key, quote);
        } else {
            DYNAMIC_PRICE_CACHE.remove(key);
            DYNAMIC_NO_PRICE.add(key);
        }
        List<Consumer<PriceQuote>> callbacks = PRICE_CALLBACKS.remove(key);
        if (callbacks != null) {
            for (Consumer<PriceQuote> callback : callbacks) callback.accept(quote);
        }
    }

    /** Queries a client-visible price, using the local cache or the server when necessary. */
    public static void queryPrice(ItemStack stack, Consumer<PriceQuote> callback) {
        if (stack == null || stack.isEmpty() || callback == null) return;
        ItemStack copy = stack.copy();
        String key = priceKey(copy);
        boolean market = SellBoxPrices.needsMarketQuote(copy);
        if (!hasDynamicPriceFunction && !market) {
            callback.accept(SellBoxPrices.resolveClient(copy));
            return;
        }
        boolean refresh = market && marketRefreshDue(key);
        PriceQuote cached = refresh ? null : DYNAMIC_PRICE_CACHE.get(key);
        if (cached != null) {
            callback.accept(cached);
            return;
        }
        if (DYNAMIC_NO_PRICE.contains(key)) {
            callback.accept(null);
            return;
        }
        if (Minecraft.getInstance().getConnection() == null) {
            callback.accept(null);
            return;
        }
        PRICE_CALLBACKS.computeIfAbsent(key, ignored -> new ArrayList<>()).add(callback);
        requestPrice(key, copy);
    }

    private static void requestPrice(String key, ItemStack stack) {
        if (PENDING_PRICE_REQUESTS.containsValue(key)) return;
        int requestId = nextPriceRequestId++;
        if (requestId < 0) {
            nextPriceRequestId = 1;
            requestId = 0;
        }
        PENDING_PRICE_REQUESTS.put(requestId, key);
        SellBoxNetwork.sendPriceQuery(requestId, stack);
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (!showPriceTooltip) return;
        if (hasDynamicPriceFunction || SellBoxPrices.needsMarketQuote(event.getItemStack())) {
            addDynamicPriceTooltip(event);
            return;
        }
        var quote = SellBoxPrices.resolveClient(event.getItemStack());
        if (quote != null && shouldShowPriceTooltip(quote.currency())) {
            addPriceTooltip(event, quote);
        }
    }

    /** Remove the legacy total only for a linked market, never for fixed or NPC prices. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMarketTooltip(ItemTooltipEvent event) {
        if (!showPriceTooltip || MARKET_REFRESH.isEmpty()) return;
        var lines = event.getToolTip();
        if (lines.stream().noneMatch(line -> line.getContents() instanceof TranslatableContents text
                && "qshop_sellbox.market.original".equals(text.getKey()))) return;
        var quote = DYNAMIC_PRICE_CACHE.get(priceKey(event.getItemStack()));
        if (quote == null || !quote.market() || !currencyDisplayName(quote.currency()).isBlank()) return;
        lines.removeIf(line -> line.getContents() instanceof TranslatableContents text
                && "tooltip.price.sell".equals(text.getKey()) && text.getArgs().length == 0);
    }

    private static boolean marketRefreshDue(String key) {
        long now = net.minecraft.Util.getMillis();
        long due = MARKET_REFRESH.getOrDefault(key, 0L);
        if (now < due) return false;
        if (MARKET_REFRESH.size() >= 512) {
            for (String old : MARKET_REFRESH.keySet()) {
                DYNAMIC_PRICE_CACHE.remove(old);
                DYNAMIC_NO_PRICE.remove(old);
            }
            MARKET_REFRESH.clear();
        }
        // Keep the visible line steady during a routine round trip, never past the
        // short grace period. Script callbacks still wait for the fresh response.
        MARKET_REFRESH.put(key, due);
        if (due == 0 || now - due > 500L) DYNAMIC_PRICE_CACHE.remove(key);
        DYNAMIC_NO_PRICE.remove(key);
        return true;
    }

    private static void addDynamicPriceTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        String key = priceKey(stack);
        boolean refresh = SellBoxPrices.needsMarketQuote(stack) && marketRefreshDue(key);
        PriceQuote quote = DYNAMIC_PRICE_CACHE.get(key);
        if (quote != null) addPriceTooltip(event, quote);
        if ((refresh || quote == null) && !DYNAMIC_NO_PRICE.contains(key)
                && Minecraft.getInstance().getConnection() != null) requestPrice(key, stack);
    }

    private static void addPriceTooltip(ItemTooltipEvent event, PriceQuote quote) {
        if (!shouldShowPriceTooltip(quote.currency())) return;
        Currency cur = CURRENCIES.get(quote.currency());
        String fallbackName = currencyDisplayName(quote.currency());
        if (quote.market() && (quote.stale() || !(quote.price() > 0))) {
            event.getToolTip().add(net.minecraft.network.chat.Component.translatable(
                    quote.stale() ? "qshop_sellbox.market.refresh" : "qshop_sellbox.market.paused")
                    .withStyle(quote.stale() ? net.minecraft.ChatFormatting.YELLOW : net.minecraft.ChatFormatting.RED));
            return;
        }
        // The original Sell Box price line, including QShop's currency symbol and custom formatter.
        addPriceLine(event, quote, cur, fallbackName, "qshop_sellbox.tooltip.price");
        if (quote.market()) {
            var delta = quote.percentChange();
            var change = net.minecraft.network.chat.Component.literal(
                    (delta.signum() > 0 ? "+" : "") + delta.toPlainString() + "%")
                    .withStyle(delta.signum() > 0 ? net.minecraft.ChatFormatting.GREEN
                            : delta.signum() < 0 ? net.minecraft.ChatFormatting.RED : net.minecraft.ChatFormatting.GRAY);
            var original = net.minecraft.network.chat.Component.translatable(
                    "qshop_sellbox.market.original", formatAmount(quote.originalPrice(), cur, quote.currency(), fallbackName), change);
            event.getToolTip().add(original.withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    private static void addPriceLine(ItemTooltipEvent event, PriceQuote quote, Currency cur,
                                     String fallbackName, String key) {
        if ((cur != null && cur.hasSymbol()) || (quote.market() && fallbackName.isBlank())) {
            // 有货币符号时使用完整数字 + 符号(如 1.5$ / $1.5),保持外部 CurrencyPriceDisplay 钩子优先
            event.getToolTip().add(net.minecraft.network.chat.Component.translatable(key + "_formatted",
                    formatAmount(quote.price(), cur, quote.currency(), fallbackName)));
            return;
        }
        int decimals = cur != null ? cur.decimals : com.qshop.api.CurrencyMath.MAX_DECIMALS;
        event.getToolTip().add(net.minecraft.network.chat.Component.translatable(
                key, quote.formattedPrice(decimals), fallbackName));
    }

    private static net.minecraft.network.chat.Component formatAmount(double price, Currency cur,
                                                                    String currency, String fallbackName) {
        // A blank label is also the legacy bridge's marker for "multiply this
        // price by stack size". Send both market lines already formatted by QShop
        // so the linked currency keeps its denomination and stays per item.
        if (cur == null || !cur.hasSymbol()) {
            return CurrencyDisplays.format(cur, currency, price, false, 0,
                    fallbackName.isBlank() ? currency : fallbackName);
        }
        String number = cur.formatNumber(price, false);
        String sep = cur.symbolSpace ? " " : "";
        String formatted = cur.symbolPosition == Currency.SymbolPosition.PREFIX
                ? cur.symbol + sep + number : number + sep + cur.symbol;
        net.minecraft.network.chat.Component hooked = CurrencyDisplays.format(
                cur, currency, price, false, 0, fallbackName);
        net.minecraft.network.chat.Component defaultFull = CurrencyDisplays.defaultComponent(
                cur, price, false, fallbackName);
        return hooked.getString().equals(defaultFull.getString()) ? com.qshop.util.QText.parse(formatted) : hooked;
    }

    private static boolean shouldShowPriceTooltip(String currencyId) {
        return PRICE_TOOLTIP_CURRENCIES.isEmpty() || PRICE_TOOLTIP_CURRENCIES.contains(currencyId);
    }

    private static String currencyDisplayName(String currencyId) {
        String displayName = CURRENCY_DISPLAY_NAMES.get(currencyId);
        return displayName == null || displayName.isBlank() ? currencyId : displayName;
    }

    private static String priceKey(ItemStack stack) {
        var player = Minecraft.getInstance().player;
        String context = player != null && SellBoxPrices.needsMarketQuote(stack)
                ? player.containerMenu.containerId + ":" : "";
        return context + stack.save(player == null
                ? RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY) : player.registryAccess()).toString();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        SellBoxPrices.clearClientRules();
        showPriceTooltip = true;
        hasDynamicPriceFunction = false;
        CURRENCY_DISPLAY_NAMES.clear();
        CURRENCIES.clear();
        PRICE_TOOLTIP_CURRENCIES.clear();
        DYNAMIC_PRICE_CACHE.clear();
        MARKET_REFRESH.clear();
        DYNAMIC_NO_PRICE.clear();
        PENDING_PRICE_REQUESTS.clear();
        PRICE_CALLBACKS.clear();
    }
}
