package com.qshop.sellbox;

import com.qshop.currency.Currency;
import com.qshop.currency.CurrencyRegistry;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Exact-version play channels. All edits require the matching open server container. */
public final class SellBoxNetwork {
    public static final int MAX_SNAPSHOT = 512 * 1024;
    private static final int MAX_RULES = 2048;
    private static final int MAX_CURRENCIES = 1024;

    private SellBoxNetwork() {}

    private static Identifier channel(String path) {
        return Identifier.fromNamespaceAndPath(SellBoxMod.MODID, SellBoxTransport.CHANNEL + path);
    }

    static <T extends CustomPacketPayload> StreamCodec<RegistryFriendlyByteBuf, T> bounded(
            int max, BiConsumer<T,FriendlyByteBuf> encoder, Function<FriendlyByteBuf,T> decoder) {
        return StreamCodec.of((buf, value) -> {
            int start = buf.writerIndex();
            encoder.accept(value, buf);
            if (buf.writerIndex() - start > max) throw new IllegalArgumentException("Sell Box payload too large");
        }, buf -> {
            if (buf.readableBytes() > max) throw new IllegalArgumentException("Sell Box payload too large");
            T result = decoder.apply(buf);
            if (buf.isReadable()) throw new IllegalArgumentException("Trailing Sell Box payload data");
            return result;
        });
    }

    private static SellBoxBlockEntity activeBox(ServerPlayer sender, int container, BlockPos pos) {
        if (!(sender.containerMenu instanceof SellBoxMenu menu) || menu.containerId != container
                || !menu.pos().equals(pos) || !sender.level().hasChunkAt(pos)) return null;
        if (!(sender.level().getBlockEntity(pos) instanceof SellBoxBlockEntity box)
                || !menu.matches(box) || !box.stillValid(sender) || !box.canOpen(sender)) return null;
        return box;
    }

    static void claim(ServerPlayer player, ClaimOwnerPacket packet) {
        SellBoxBlockEntity box = activeBox(player, packet.container, packet.pos);
        if (box == null) return;
        // Same Claim policy as the original addon: an open public box can be claimed.
        box.setOwner(player.getUUID(), player.getGameProfile().name());
        broadcastOwner(player.level().getServer(), box);
    }

    static void settings(ServerPlayer player, SetSettingsPacket packet) {
        SellBoxBlockEntity box = activeBox(player, packet.container, packet.pos);
        if (box == null || !box.canEditOwner(player)) return;
        box.setSettings(packet.mode, packet.intervalTicks, packet.showActionBarNotification,
                packet.showChatNotification, packet.onlyOwnerCanOpen);
        broadcastOwner(player.level().getServer(), box);
    }

    static void sendOwners(ServerPlayer player, SellBoxBlockEntity box) {
        if (!(player.containerMenu instanceof SellBoxMenu menu) || !menu.matches(box)) return;
        send(player, new SyncOwnersPacket(menu.containerId, box.getBlockPos(), box.owner(),
                box.ownerName(), box.sellMode(), box.saleIntervalTicks(), box.showActionBarNotification(),
                box.showChatNotification(), box.onlyOwnerCanOpen()), SyncOwnersPacket.CODEC);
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
        if (!SellBoxTransport.canSend(player, SyncPricesPacket.TYPE)) return;
        List<PriceRule> rules = SellBoxPrices.serverRules();
        List<Currency> currencies = CurrencyRegistry.all();
        List<String> tooltipCurrencies = SellBoxConfig.priceTooltipCurrencies();
        if (rules.size() > MAX_RULES || currencies.size() > MAX_CURRENCIES
                || tooltipCurrencies.size() > MAX_CURRENCIES) return;
        Map<String, String> names = new LinkedHashMap<>();
        currencies.forEach(currency -> names.put(currency.id, currency.displayName));
        send(player, new SyncPricesPacket(SellBoxConfig.defaultCurrency(), rules,
                SellBoxConfig.showPriceTooltip(),
                names, currencies, tooltipCurrencies), SyncPricesPacket.CODEC);
    }

    public static void broadcastPrices(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) sendPrices(player);
    }

    private static <T extends CustomPacketPayload> void send(ServerPlayer player, T value,
                                                             StreamCodec<RegistryFriendlyByteBuf,T> codec) {
        if (!SellBoxTransport.canSend(player, value.type())) return;
        var probe = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.registryAccess());
        try {
            // Skip invalid/oversized configured snapshots rather than disconnecting a client.
            codec.encode(probe, value);
        } catch (RuntimeException invalid) {
            org.slf4j.LoggerFactory.getLogger(SellBoxNetwork.class).debug("Could not encode valid Sell Box data for {}", value.type().id(), invalid);
            return;
        } finally {
            probe.release();
        }
        SellBoxTransport.send(player, value);
    }

    private static int readCount(FriendlyByteBuf buf, int max) {
        int value = buf.readVarInt();
        if (value < 0 || value > max) throw new IllegalArgumentException("Sell Box list exceeds limit");
        return value;
    }

    public record SyncOwnersPacket(int container, BlockPos pos, UUID owner, String ownerName,
                                   SellMode sellMode, int saleIntervalTicks,
                                   boolean showActionBarNotification, boolean showChatNotification,
                                   boolean onlyOwnerCanOpen) implements CustomPacketPayload {
        public static final Type<SyncOwnersPacket> TYPE = new Type<>(channel("owners"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncOwnersPacket> CODEC =
                bounded(512, SyncOwnersPacket::encode, SyncOwnersPacket::decode);
        @Override public Type<SyncOwnersPacket> type() { return TYPE; }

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

    public record ClaimOwnerPacket(int container, BlockPos pos) implements CustomPacketPayload {
        public static final Type<ClaimOwnerPacket> TYPE = new Type<>(channel("claim"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ClaimOwnerPacket> CODEC =
                bounded(32, ClaimOwnerPacket::encode, ClaimOwnerPacket::decode);
        @Override public Type<ClaimOwnerPacket> type() { return TYPE; }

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
                                    boolean onlyOwnerCanOpen) implements CustomPacketPayload {
        public static final Type<SetSettingsPacket> TYPE = new Type<>(channel("settings"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SetSettingsPacket> CODEC =
                bounded(32, SetSettingsPacket::encode, SetSettingsPacket::decode);
        @Override public Type<SetSettingsPacket> type() { return TYPE; }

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
                                   boolean showPriceTooltip,
                                   Map<String, String> currencyDisplayNames,
                                   List<Currency> currencies,
                                   List<String> priceTooltipCurrencies) implements CustomPacketPayload {
        public static final Type<SyncPricesPacket> TYPE = new Type<>(channel("prices"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncPricesPacket> CODEC =
                bounded(MAX_SNAPSHOT, SyncPricesPacket::encode, SyncPricesPacket::decode);
        @Override public Type<SyncPricesPacket> type() { return TYPE; }

        public static void encode(SyncPricesPacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.defaultCurrency, 64);
            buf.writeBoolean(packet.showPriceTooltip);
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
                buf.writeUtf(rule.marketId(), 128);
            }
        }

        public static SyncPricesPacket decode(FriendlyByteBuf buf) {
            String currency = buf.readUtf(64);
            boolean showPriceTooltip = buf.readBoolean();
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
                rules.add(new PriceRule(item, nbt, value, ruleCurrency, kind, buf.readUtf(128)));
            }
            return new SyncPricesPacket(currency, rules, showPriceTooltip,
                    currencyDisplayNames, currencies, priceTooltipCurrencies);
        }

    }

    // The market matcher uses only the item id and custom_data; never trust an amount, price
    // or market supplied by the client, and do not deserialize a client-provided item stack.
    public record QueryPricePacket(int requestId, String itemId,
                                   net.minecraft.nbt.CompoundTag customData) implements CustomPacketPayload {
        public static final Type<QueryPricePacket> TYPE = new Type<>(channel("market_query"));
        public static final StreamCodec<RegistryFriendlyByteBuf, QueryPricePacket> CODEC =
                bounded(24576, (value, buf) -> {
                    buf.writeVarInt(value.requestId);
                    buf.writeUtf(value.itemId, 256);
                    buf.writeNbt(value.customData);
                }, buf -> new QueryPricePacket(buf.readVarInt(), buf.readUtf(256), buf.readNbt()));
        @Override public Type<QueryPricePacket> type() { return TYPE; }
    }

    public record PriceResultPacket(int requestId, PriceQuote quote) implements CustomPacketPayload {
        public static final Type<PriceResultPacket> TYPE = new Type<>(channel("market_result"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PriceResultPacket> CODEC =
                bounded(1024, (value, buf) -> {
                    buf.writeVarInt(value.requestId);
                    var q = value.quote;
                    buf.writeBoolean(q != null);
                    if (q == null) return;
                    buf.writeDouble(q.price());
                    buf.writeUtf(q.currency(), 64);
                    buf.writeUtf(q.marketId(), 128);
                    buf.writeDouble(q.originalPrice());
                    buf.writeBoolean(q.stale());
                }, buf -> new PriceResultPacket(buf.readVarInt(), !buf.readBoolean() ? null :
                        new PriceQuote(buf.readDouble(), buf.readUtf(64), buf.readUtf(128),
                                buf.readDouble(), 0, 0, buf.readBoolean())));
        @Override public Type<PriceResultPacket> type() { return TYPE; }
    }

    private static final Map<ServerPlayer, Integer> LAST_QUERY = new java.util.WeakHashMap<>();

    static void query(ServerPlayer sender, QueryPricePacket query) {
        if (sender == null || sender.isRemoved() || !SellBoxConfig.showPriceTooltip()) return;
        int tick = sender.level().getServer().getTickCount();
        if (Integer.valueOf(tick).equals(LAST_QUERY.put(sender, tick))) return;
        Identifier id = Identifier.tryParse(query.itemId);
        if (id == null) return;
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id);
        var sample = new net.minecraft.world.item.ItemStack(item);
        if (sample.isEmpty()) return;
        if (query.customData != null && !query.customData.isEmpty()) {
            sample.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    net.minecraft.world.item.component.CustomData.of(query.customData));
        }
        var quote = MarketBatch.preview(sender.containerMenu, SellBoxPrices.marketQuote(sample));
        send(sender, new PriceResultPacket(query.requestId, quote), PriceResultPacket.CODEC);
    }
}
