package com.qshop.sellbox;

import com.qshop.currency.Currency;
import com.qshop.currency.CurrencyRegistry;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Native Fabric play channels, disjoint from the Forge/NeoForge envelopes. */
public final class SellBoxNetwork {
    public static final ResourceLocation OWNERS = channel("owners");
    public static final ResourceLocation CLAIM = channel("claim");
    public static final ResourceLocation SETTINGS = channel("settings");
    public static final ResourceLocation PRICES = channel("market/prices");
    public static final ResourceLocation QUERY = channel("market/query");
    public static final ResourceLocation PRICE = channel("market/price");
    public static final int MAX_SNAPSHOT = 512 * 1024;
    private static final int MAX_QUERY = 32 * 1024;
    private static final int MAX_RULES = 3072;
    private static final int MAX_CURRENCIES = 1024;

    private SellBoxNetwork() {}

    private static ResourceLocation channel(String path) { return new ResourceLocation(SellBoxMod.MODID, "fabric/v1/" + path); }

    static void init() {
        register(CLAIM, 32, ClaimOwnerPacket::decode, SellBoxNetwork::claim);
        register(SETTINGS, 32, SetSettingsPacket::decode, SellBoxNetwork::settings);
        register(QUERY, MAX_QUERY, QueryPricePacket::decode, SellBoxNetwork::price);
    }

    private static <T> void register(ResourceLocation channel, int max,
                                     Function<FriendlyByteBuf,T> decoder, BiConsumer<ServerPlayer,T> callback) {
        ServerPlayNetworking.registerGlobalReceiver(channel, (server, player, connection, buf, response) -> {
            if (buf.readableBytes() > max) return;
            final T value;
            try {
                value = decoder.apply(buf);
                if (buf.isReadable()) return;
            } catch (RuntimeException malformed) {
                return;
            }
            server.execute(() -> {
                if (!player.isRemoved() && player.connection == connection) callback.accept(player, value);
            });
        });
    }

    private static SellBoxBlockEntity activeBox(ServerPlayer sender, int container, BlockPos pos) {
        if (!(sender.containerMenu instanceof SellBoxMenu menu) || menu.containerId != container
                || !menu.pos().equals(pos) || !sender.serverLevel().hasChunkAt(pos)) return null;
        if (!(sender.serverLevel().getBlockEntity(pos) instanceof SellBoxBlockEntity box)
                || !menu.matches(box) || !box.stillValid(sender) || !box.canOpen(sender)) return null;
        return box;
    }

    private static void claim(ServerPlayer player, ClaimOwnerPacket packet) {
        SellBoxBlockEntity box = activeBox(player, packet.container, packet.pos);
        if (box == null) return;
        // Same Claim policy as the original addon: an open public box can be claimed.
        box.setOwner(player.getUUID(), player.getGameProfile().getName());
        broadcastOwner(player.server, box);
    }

    private static void settings(ServerPlayer player, SetSettingsPacket packet) {
        SellBoxBlockEntity box = activeBox(player, packet.container, packet.pos);
        if (box == null || !box.canEditOwner(player)) return;
        box.setSettings(packet.mode, packet.intervalTicks, packet.showActionBarNotification,
                packet.showChatNotification, packet.onlyOwnerCanOpen);
        broadcastOwner(player.server, box);
    }

    private static void price(ServerPlayer player, QueryPricePacket packet) {
        if (packet.requestId < 0 || packet.stack.isEmpty()) return;
        PriceQuote quote = SellBoxPrices.resolve(packet.stack);
        send(player, PRICE, PriceResultPacket.from(packet.requestId, MarketBatch.preview(player.containerMenu, quote)),
                PriceResultPacket::encode);
    }

    static void sendOwners(ServerPlayer player, SellBoxBlockEntity box) {
        if (!(player.containerMenu instanceof SellBoxMenu menu) || !menu.matches(box)) return;
        send(player, OWNERS, new SyncOwnersPacket(menu.containerId, box.getBlockPos(), box.owner(),
                box.ownerName(), box.sellMode(), box.saleIntervalTicks(), box.showActionBarNotification(),
                box.showChatNotification(), box.onlyOwnerCanOpen()), SyncOwnersPacket::encode);
    }

    private static void broadcastOwner(MinecraftServer server, SellBoxBlockEntity box) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof SellBoxMenu menu && menu.matches(box) && box.stillValid(player)) {
                if (!box.canOpen(player)) player.closeContainer();
                else sendOwners(player, box);
            }
        }
    }

    static void sendPrices(ServerPlayer player) {
        if (!ServerPlayNetworking.canSend(player, PRICES)) return;
        List<PriceRule> rules = SellBoxPrices.serverRules();
        List<Currency> currencies = CurrencyRegistry.all();
        List<String> tooltipCurrencies = SellBoxConfig.priceTooltipCurrencies();
        if (rules.size() > MAX_RULES || currencies.size() > MAX_CURRENCIES
                || tooltipCurrencies.size() > MAX_CURRENCIES) return;
        Map<String, String> names = new LinkedHashMap<>();
        currencies.forEach(currency -> names.put(currency.id, currency.displayName));
        send(player, PRICES, new SyncPricesPacket(SellBoxConfig.defaultCurrency(), rules,
                SellBoxConfig.showPriceTooltip(), SellBoxPrices.hasDynamicPriceFunction(),
                names, currencies, tooltipCurrencies), SyncPricesPacket::encode);
    }

    public static void broadcastPrices(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) sendPrices(player);
    }

    private static <T> void send(ServerPlayer player, ResourceLocation channel, T value,
                                 BiConsumer<T,FriendlyByteBuf> encoder) {
        if (!ServerPlayNetworking.canSend(player, channel)) return;
        FriendlyByteBuf out = PacketByteBufs.create();
        try {
            encoder.accept(value, out);
            if (out.readableBytes() > MAX_SNAPSHOT) {
                out.release();
                return;
            }
        } catch (RuntimeException invalid) {
            out.release();
            SellBoxMod.LOGGER.debug("Could not encode valid Sell Box data for {}", channel, invalid);
            return;
        }
        ServerPlayNetworking.send(player, channel, out);
    }

    private static int readCount(FriendlyByteBuf buf, int max) {
        int value = buf.readVarInt();
        if (value < 0 || value > max) throw new IllegalArgumentException("Sell Box list exceeds limit");
        return value;
    }

    public record SyncOwnersPacket(int container, BlockPos pos, UUID owner, String ownerName,
                                   SellMode sellMode, int saleIntervalTicks,
                                   boolean showActionBarNotification, boolean showChatNotification,
                                   boolean onlyOwnerCanOpen) {
        public static void encode(SyncOwnersPacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.container);
            buf.writeBlockPos(packet.pos);
            buf.writeBoolean(packet.owner != null);
            if (packet.owner != null) buf.writeUUID(packet.owner);
            buf.writeUtf(packet.ownerName == null ? "" : packet.ownerName, 64);
            buf.writeEnum(packet.sellMode);
            buf.writeVarInt(packet.saleIntervalTicks);
            buf.writeBoolean(packet.showActionBarNotification);
            buf.writeBoolean(packet.showChatNotification);
            buf.writeBoolean(packet.onlyOwnerCanOpen);
        }

        public static SyncOwnersPacket decode(FriendlyByteBuf buf) {
            int container = buf.readVarInt();
            BlockPos pos = buf.readBlockPos();
            UUID owner = buf.readBoolean() ? buf.readUUID() : null;
            String ownerName = buf.readUtf(64);
            SellMode sellMode = buf.readEnum(SellMode.class);
            int saleIntervalTicks = buf.readVarInt();
            boolean showActionBarNotification = buf.readBoolean();
            boolean showChatNotification = buf.readBoolean();
            boolean onlyOwnerCanOpen = buf.readBoolean();
            return new SyncOwnersPacket(container, pos, owner, ownerName, sellMode, saleIntervalTicks,
                    showActionBarNotification, showChatNotification, onlyOwnerCanOpen);
        }

    }

    public record ClaimOwnerPacket(int container, BlockPos pos) {
        public static void encode(ClaimOwnerPacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.container);
            buf.writeBlockPos(packet.pos);
        }

        public static ClaimOwnerPacket decode(FriendlyByteBuf buf) {
            return new ClaimOwnerPacket(buf.readVarInt(), buf.readBlockPos());
        }

    }

    public record SetSettingsPacket(int container, BlockPos pos, SellMode mode, int intervalTicks,
                                    boolean showActionBarNotification, boolean showChatNotification,
                                    boolean onlyOwnerCanOpen) {
        public static void encode(SetSettingsPacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.container);
            buf.writeBlockPos(packet.pos);
            buf.writeEnum(packet.mode);
            buf.writeVarInt(packet.intervalTicks);
            buf.writeBoolean(packet.showActionBarNotification);
            buf.writeBoolean(packet.showChatNotification);
            buf.writeBoolean(packet.onlyOwnerCanOpen);
        }

        public static SetSettingsPacket decode(FriendlyByteBuf buf) {
            return new SetSettingsPacket(buf.readVarInt(), buf.readBlockPos(), buf.readEnum(SellMode.class), buf.readVarInt(),
                    buf.readBoolean(), buf.readBoolean(), buf.readBoolean());
        }

    }

    public record SyncPricesPacket(String defaultCurrency, List<PriceRule> rules,
                                   boolean showPriceTooltip, boolean hasDynamicPriceFunction,
                                   Map<String, String> currencyDisplayNames,
                                   List<Currency> currencies,
                                   List<String> priceTooltipCurrencies) {
        public static void encode(SyncPricesPacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.defaultCurrency, 64);
            buf.writeBoolean(packet.showPriceTooltip);
            buf.writeBoolean(packet.hasDynamicPriceFunction);
            buf.writeVarInt(packet.currencyDisplayNames.size());
            for (var entry : packet.currencyDisplayNames.entrySet()) {
                buf.writeUtf(entry.getKey(), 64);
                buf.writeUtf(entry.getValue(), 128);
            }
            buf.writeVarInt(packet.currencies.size());
            for (Currency c : packet.currencies) {
                buf.writeUtf(c.id == null ? "" : c.id, 64);
                buf.writeUtf(c.displayName == null ? "" : c.displayName, 128);
                buf.writeInt(c.color);
                buf.writeUtf(c.nameKey == null ? "" : c.nameKey, 128);
                buf.writeUtf(c.symbol == null ? "" : c.symbol, 32);
                buf.writeByte(c.symbolPosition == null ? 0 : c.symbolPosition.ordinal());
                buf.writeBoolean(c.symbolSpace);
                buf.writeByte(CurrencyRegistry.decimalsOf(c.id));
            }
            buf.writeVarInt(packet.priceTooltipCurrencies.size());
            for (String currency : packet.priceTooltipCurrencies) {
                buf.writeUtf(currency, 64);
            }
            buf.writeVarInt(packet.rules.size());
            for (PriceRule rule : packet.rules) {
                buf.writeUtf(rule.itemId(), 256);
                buf.writeNbt(rule.nbt());
                buf.writeDouble(rule.value());
                buf.writeUtf(rule.currency(), 64);
                buf.writeEnum(rule.kind());
                buf.writeBoolean(rule.kubeJs());
                buf.writeUtf(rule.marketId(), 128);
            }
        }

        public static SyncPricesPacket decode(FriendlyByteBuf buf) {
            String currency = buf.readUtf(64);
            boolean showPriceTooltip = buf.readBoolean();
            boolean hasDynamicPriceFunction = buf.readBoolean();
            int nameCount = readCount(buf, MAX_CURRENCIES);
            Map<String, String> currencyDisplayNames = new LinkedHashMap<>();
            for (int i = 0; i < nameCount; i++) {
                currencyDisplayNames.put(buf.readUtf(64), buf.readUtf(128));
            }
            int currencyCount = readCount(buf, MAX_CURRENCIES);
            List<Currency> currencies = new ArrayList<>();
            Currency.SymbolPosition[] positions = Currency.SymbolPosition.values();
            for (int i = 0; i < currencyCount; i++) {
                String id = buf.readUtf(64);
                String name = buf.readUtf(128);
                int color = buf.readInt();
                String nameKey = buf.readUtf(128);
                String symbol = buf.readUtf(32);
                int posOrd = buf.readByte() & 0xFF;
                Currency.SymbolPosition pos = posOrd < positions.length ? positions[posOrd] : Currency.SymbolPosition.SUFFIX;
                boolean space = buf.readBoolean();
                int decimals = buf.readByte() & 0xFF;
                currencies.add(new Currency(id, name, nameKey, color, symbol, pos, space, decimals));
            }
            int tooltipCurrencyCount = readCount(buf, MAX_CURRENCIES);
            List<String> priceTooltipCurrencies = new ArrayList<>();
            for (int i = 0; i < tooltipCurrencyCount; i++) {
                priceTooltipCurrencies.add(buf.readUtf(64));
            }
            int count = readCount(buf, MAX_RULES);
            List<PriceRule> rules = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                String item = buf.readUtf(256);
                net.minecraft.nbt.CompoundTag nbt = buf.readNbt();
                double value = buf.readDouble();
                String ruleCurrency = buf.readUtf(64);
                PriceRule.Kind kind = buf.readEnum(PriceRule.Kind.class);
                boolean kubeJs = buf.readBoolean();
                rules.add(new PriceRule(item, nbt, value, ruleCurrency, kind, kubeJs, buf.readUtf(128)));
            }
            return new SyncPricesPacket(currency, rules, showPriceTooltip,
                    hasDynamicPriceFunction, currencyDisplayNames, currencies, priceTooltipCurrencies);
        }

    }

    public record QueryPricePacket(int requestId, net.minecraft.world.item.ItemStack stack) {
        public static void encode(QueryPricePacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.requestId);
            buf.writeItem(packet.stack);
        }

        public static QueryPricePacket decode(FriendlyByteBuf buf) {
            return new QueryPricePacket(buf.readVarInt(), buf.readItem());
        }

    }

    public record PriceResultPacket(int requestId, PriceQuote quote) {
        private static PriceResultPacket from(int requestId, PriceQuote quote) {
            return new PriceResultPacket(requestId, quote);
        }

        public static void encode(PriceResultPacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.requestId);
            var q = packet.quote;
            buf.writeBoolean(q != null);
            if (q == null) return;
            buf.writeDouble(q.price());
            buf.writeUtf(q.currency(), 64);
            buf.writeUtf(q.marketId(), 128);
            if (q.market()) {
                buf.writeDouble(q.originalPrice());
                buf.writeBoolean(q.stale());
            }
        }

        public static PriceResultPacket decode(FriendlyByteBuf buf) {
            int requestId = buf.readVarInt();
            if (!buf.readBoolean()) return new PriceResultPacket(requestId, null);
            double price = buf.readDouble();
            String currency = buf.readUtf(64), id = buf.readUtf(128);
            return new PriceResultPacket(requestId, id.isEmpty() ? new PriceQuote(price, currency)
                    : new PriceQuote(price, currency, id, buf.readDouble(), 0, 0, buf.readBoolean()));
        }

    }
}
