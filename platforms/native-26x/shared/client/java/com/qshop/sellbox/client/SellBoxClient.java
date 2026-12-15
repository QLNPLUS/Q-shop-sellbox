package com.qshop.sellbox.client;

import com.qshop.currency.Currency;
import com.qshop.currency.CurrencyDisplays;
import com.qshop.sellbox.SellBoxNetwork;
import com.qshop.sellbox.SellBoxPrices;
import com.qshop.sellbox.SellBoxScreen;
import com.qshop.sellbox.PriceQuote;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SellBoxClient {
    private static boolean showPriceTooltip = true;
    private static final Map<String, String> CURRENCY_DISPLAY_NAMES = new HashMap<>();
    private static final Map<String, Currency> CURRENCIES = new HashMap<>();
    private static final Set<String> PRICE_TOOLTIP_CURRENCIES = new HashSet<>();
    public static void applyOwners(SellBoxNetwork.SyncOwnersPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() instanceof SellBoxScreen screen
                && screen.getMenu().containerId == packet.container() && screen.getMenu().pos().equals(packet.pos())) {
            screen.getMenu().setOwnerData(packet.owner(), packet.ownerName());
            screen.getMenu().setSettingsData(packet.sellMode(), packet.saleIntervalTicks(),
                    packet.showActionBarNotification(), packet.showChatNotification(),
                    packet.onlyOwnerCanOpen());
            screen.refreshIntervalInput();
        }
    }

    public static void applyPrices(SellBoxNetwork.SyncPricesPacket packet) {
        clearQuery();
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

    static void onItemTooltip(ItemStack stack, Item.TooltipContext itemContext, TooltipFlag flag,
                                      List<Component> lines) {
        if (!showPriceTooltip) return;
        var quote = SellBoxPrices.needsMarketQuote(stack) ? marketQuote(stack) : SellBoxPrices.resolveClient(stack);
        if (quote != null) addPriceTooltip(lines, quote);
    }

    private static ItemStack requested = ItemStack.EMPTY;
    private static PriceQuote response;
    private static int requestId;
    private static int container = -1;
    private static long requestAt;
    private static long responseAt;

    private static void clearQuery() {
        requested = ItemStack.EMPTY;
        response = null;
        container = -1;
        requestId++;
    }

    public static void applyPriceResult(SellBoxNetwork.PriceResultPacket packet) {
        if (packet.requestId() != requestId) return;
        response = packet.quote();
        responseAt = System.nanoTime();
    }

    private static PriceQuote marketQuote(ItemStack stack) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) return null;
        int menu = mc.player.containerMenu.containerId;
        long now = System.nanoTime();
        if (menu != container || !ItemStack.isSameItemSameComponents(stack, requested)) {
            clearQuery();
            requested = stack.copy();
            container = menu;
            requestAt = now - 750_000_000L;
        }
        if (now - requestAt >= 750_000_000L) {
            requestAt = now;
            var tag = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            var packet = new SellBoxNetwork.QueryPricePacket(++requestId,
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                    tag == null ? new net.minecraft.nbt.CompoundTag() : tag.copyTag());
            var probe = new net.minecraft.network.RegistryFriendlyByteBuf(
                    io.netty.buffer.Unpooled.buffer(), mc.player.registryAccess());
            try {
                SellBoxNetwork.QueryPricePacket.CODEC.encode(probe, packet);
            } catch (RuntimeException tooLarge) {
                return null;
            } finally {
                probe.release();
            }
            SellBoxClientNetwork.query(packet);
        }
        return now - responseAt <= 1_250_000_000L ? response : null;
    }

    private static void addPriceTooltip(List<Component> lines, PriceQuote quote) {
        if (!shouldShowPriceTooltip(quote.currency())) return;
        Currency cur = CURRENCIES.get(quote.currency());
        String fallbackName = currencyDisplayName(quote.currency());
        if (quote.market() && (quote.stale() || !(quote.price() > 0))) {
            lines.add(net.minecraft.network.chat.Component.translatable(
                    quote.stale() ? "qshop_sellbox.market.refresh" : "qshop_sellbox.market.paused")
                    .withStyle(quote.stale() ? net.minecraft.ChatFormatting.YELLOW : net.minecraft.ChatFormatting.RED));
            return;
        }
        // The original Sell Box price line, including QShop's currency symbol and custom formatter.
        addPriceLine(lines, quote, cur, fallbackName, "qshop_sellbox.tooltip.price");
        if (quote.market()) {
            var delta = quote.percentChange();
            var change = net.minecraft.network.chat.Component.literal(
                    (delta.signum() > 0 ? "+" : "") + delta.toPlainString() + "%")
                    .withStyle(delta.signum() > 0 ? net.minecraft.ChatFormatting.GREEN
                            : delta.signum() < 0 ? net.minecraft.ChatFormatting.RED : net.minecraft.ChatFormatting.GRAY);
            var original = net.minecraft.network.chat.Component.translatable(
                    "qshop_sellbox.market.original", formatAmount(quote.originalPrice(), cur, quote.currency(), fallbackName), change);
            lines.add(original.withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    private static void addPriceLine(List<Component> lines, PriceQuote quote, Currency cur,
                                     String fallbackName, String key) {
        if ((cur != null && cur.hasSymbol()) || (quote.market() && fallbackName.isBlank())) {
            // 有货币符号时使用完整数字 + 符号(如 1.5$ / $1.5),保持外部 CurrencyPriceDisplay 钩子优先
            lines.add(net.minecraft.network.chat.Component.translatable(key + "_formatted",
                    formatAmount(quote.price(), cur, quote.currency(), fallbackName)));
            return;
        }
        int decimals = cur != null ? cur.decimals : com.qshop.api.CurrencyMath.MAX_DECIMALS;
        lines.add(net.minecraft.network.chat.Component.translatable(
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

    static void reset() {
        clearQuery();
        SellBoxPrices.clearClientRules();
        showPriceTooltip = true;
        CURRENCY_DISPLAY_NAMES.clear();
        CURRENCIES.clear();
        PRICE_TOOLTIP_CURRENCIES.clear();
    }
}
