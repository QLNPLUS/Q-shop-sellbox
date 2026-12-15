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
    }

    public static void applyOwners(SellBoxNetwork.SyncOwnersPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof SellBoxScreen screen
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
        if (quote != null) {
            DYNAMIC_PRICE_CACHE.put(key, quote);
        } else {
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
        if (market) expireMarketQuote(key);
        PriceQuote cached = DYNAMIC_PRICE_CACHE.get(key);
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
        if (PENDING_PRICE_REQUESTS.containsValue(key)) {
            return;
        }
        int requestId = nextPriceRequestId++;
        if (requestId < 0) {
            nextPriceRequestId = 1;
            requestId = 0;
        }
        PENDING_PRICE_REQUESTS.put(requestId, key);
        SellBoxNetwork.sendPriceQuery(requestId, copy);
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

    private static void expireMarketQuote(String key) {
        long now = net.minecraft.Util.getMillis();
        if (now < MARKET_REFRESH.getOrDefault(key, 0L)) return;
        if (MARKET_REFRESH.size() >= 512) {
            for (String old : MARKET_REFRESH.keySet()) {
                DYNAMIC_PRICE_CACHE.remove(old);
                DYNAMIC_NO_PRICE.remove(old);
            }
            MARKET_REFRESH.clear();
        }
        MARKET_REFRESH.put(key, now + 750L);
        DYNAMIC_PRICE_CACHE.remove(key);
        DYNAMIC_NO_PRICE.remove(key);
    }

    private static void addDynamicPriceTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        String key = priceKey(stack);
        if (SellBoxPrices.needsMarketQuote(stack)) expireMarketQuote(key);
        PriceQuote quote = DYNAMIC_PRICE_CACHE.get(key);
        if (quote != null) {
            addPriceTooltip(event, quote);
            return;
        }
        if (DYNAMIC_NO_PRICE.contains(key) || Minecraft.getInstance().getConnection() == null) return;
        if (PENDING_PRICE_REQUESTS.containsValue(key)) return;
        int requestId = nextPriceRequestId++;
        if (requestId < 0) {
            nextPriceRequestId = 1;
            requestId = 0;
        }
        PENDING_PRICE_REQUESTS.put(requestId, key);
        SellBoxNetwork.sendPriceQuery(requestId, stack);
    }

    private static void addPriceTooltip(ItemTooltipEvent event, PriceQuote quote) {
        if (!shouldShowPriceTooltip(quote.currency())) return;
        Currency cur = CURRENCIES.get(quote.currency());
        String fallbackName = currencyDisplayName(quote.currency());
        if (quote.market()) {
            var tip = event.getToolTip();
            if (quote.available() == -2) {
                tip.add(net.minecraft.network.chat.Component.translatable("qshop_sellbox.market.refresh")
                        .withStyle(net.minecraft.ChatFormatting.YELLOW));
                return;
            }
            if (!(quote.price() > 0)) {
                tip.add(net.minecraft.network.chat.Component.translatable("qshop_sellbox.market.paused")
                        .withStyle(net.minecraft.ChatFormatting.RED));
                return;
            }
            var amount = CurrencyDisplays.format(cur, quote.currency(), quote.price(), false, 0, fallbackName);
            tip.add(net.minecraft.network.chat.Component.translatable("qshop_sellbox.market.unit", quote.bundleSize(), amount)
                    .withStyle(net.minecraft.ChatFormatting.GOLD));
            var player = Minecraft.getInstance().player;
            boolean inBox = player != null && (player.containerMenu instanceof com.qshop.sellbox.SellBoxMenu
                    || player.containerMenu instanceof com.qshop.sellbox.SellBoxCommandMenu);
            tip.add(net.minecraft.network.chat.Component.translatable(inBox
                    ? "qshop_sellbox.market.box" : "qshop_sellbox.market.stack", quote.available(), quote.batch())
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
            var proceeds = CurrencyDisplays.format(cur, quote.currency(), quote.proceeds(), false, 0, fallbackName);
            tip.add(net.minecraft.network.chat.Component.translatable("qshop_sellbox.market.payout", proceeds)
                    .withStyle(net.minecraft.ChatFormatting.GREEN));
            return;
        }
        if (cur != null && cur.hasSymbol()) {
            String number = cur.formatNumber(quote.price(), false);
            String sep = cur.symbolSpace ? " " : "";
            String formatted = cur.symbolPosition == Currency.SymbolPosition.PREFIX
                    ? cur.symbol + sep + number : number + sep + cur.symbol;
            net.minecraft.network.chat.Component hooked = CurrencyDisplays.format(
                    cur, quote.currency(), quote.price(), false, 0, fallbackName);
            net.minecraft.network.chat.Component defaultFull = CurrencyDisplays.defaultComponent(
                    cur, quote.price(), false, fallbackName);
            net.minecraft.network.chat.Component valueComp = hooked.getString().equals(defaultFull.getString())
                    ? com.qshop.util.QText.parse(formatted) : hooked;
            event.getToolTip().add(net.minecraft.network.chat.Component.translatable(
                    "qshop_sellbox.tooltip.price_formatted", valueComp));
            return;
        }
        int decimals = cur != null ? cur.decimals : com.qshop.api.CurrencyMath.MAX_DECIMALS;
        event.getToolTip().add(net.minecraft.network.chat.Component.translatable(
                "qshop_sellbox.tooltip.price", quote.formattedPrice(decimals), fallbackName));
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
