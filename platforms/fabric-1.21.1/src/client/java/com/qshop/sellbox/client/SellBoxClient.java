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
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.item.Item;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SellBoxClient implements ClientModInitializer {
    private static boolean showPriceTooltip = true;
    private static final Map<String, String> CURRENCY_DISPLAY_NAMES = new HashMap<>();
    private static final Map<String, Currency> CURRENCIES = new HashMap<>();
    private static final Set<String> PRICE_TOOLTIP_CURRENCIES = new HashSet<>();
    @Override public void onInitializeClient() {
        MenuScreens.register(SellBoxMod.SELL_BOX_MENU, SellBoxScreen::new);
        MenuScreens.register(SellBoxMod.SELL_BOX_COMMAND_MENU, SellBoxCommandScreen::new);
        SellBoxClientNetwork.init();
        ItemTooltipCallback.EVENT.register(SellBoxClient::onItemTooltip);
        ClientPlayConnectionEvents.DISCONNECT.register((connection, client) -> client.execute(SellBoxClient::reset));
    }
    public static void applyOwners(SellBoxNetwork.SyncOwnersPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof SellBoxScreen screen
                && screen.getMenu().containerId == packet.container() && screen.getMenu().pos().equals(packet.pos())) {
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
        CURRENCY_DISPLAY_NAMES.clear();
        CURRENCY_DISPLAY_NAMES.putAll(packet.currencyDisplayNames());
        CURRENCIES.clear();
        for (Currency c : packet.currencies()) {
            CURRENCIES.put(c.id, c);
        }
        PRICE_TOOLTIP_CURRENCIES.clear();
        PRICE_TOOLTIP_CURRENCIES.addAll(packet.priceTooltipCurrencies());
    }

    private static void onItemTooltip(ItemStack stack, Item.TooltipContext itemContext, TooltipFlag flag,
                                      List<Component> lines) {
        if (!showPriceTooltip) return;
        var quote = SellBoxPrices.resolveClient(stack);
        if (quote != null) addPriceTooltip(lines, quote);
    }

    private static void addPriceTooltip(List<Component> lines, PriceQuote quote) {
        if (!shouldShowPriceTooltip(quote.currency())) return;
        Currency cur = CURRENCIES.get(quote.currency());
        String fallbackName = currencyDisplayName(quote.currency());
        if (cur != null && cur.hasSymbol()) {
            // 有货币符号时使用完整数字 + 符号(如 1.5$ / $1.5),保持外部 CurrencyPriceDisplay 钩子优先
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
            lines.add(net.minecraft.network.chat.Component.translatable(
                    "qshop_sellbox.tooltip.price_formatted", valueComp));
            return;
        }
        int decimals = cur != null ? cur.decimals : com.qshop.api.CurrencyMath.MAX_DECIMALS;
        lines.add(net.minecraft.network.chat.Component.translatable(
                "qshop_sellbox.tooltip.price", quote.formattedPrice(decimals), fallbackName));
    }

    private static boolean shouldShowPriceTooltip(String currencyId) {
        return PRICE_TOOLTIP_CURRENCIES.isEmpty() || PRICE_TOOLTIP_CURRENCIES.contains(currencyId);
    }

    private static String currencyDisplayName(String currencyId) {
        String displayName = CURRENCY_DISPLAY_NAMES.get(currencyId);
        return displayName == null || displayName.isBlank() ? currencyId : displayName;
    }

    private static void reset() {
        SellBoxPrices.clearClientRules();
        showPriceTooltip = true;
        CURRENCY_DISPLAY_NAMES.clear();
        CURRENCIES.clear();
        PRICE_TOOLTIP_CURRENCIES.clear();
    }
}
