package com.qshop.sellbox;

import com.qshop.currency.Currency;
import com.qshop.currency.CurrencyRegistry;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Native Fabric play channels, disjoint from the Forge/NeoForge envelopes. */
public final class SellBoxNetwork {
    public static final int MAX_SNAPSHOT = 512 * 1024;
    private static final int MAX_RULES = 3072;
    private static final int MAX_CURRENCIES = 1024;

    private SellBoxNetwork() {}

    private static ResourceLocation channel(String path) { return ResourceLocation.fromNamespaceAndPath(SellBoxMod.MODID, "fabric/v2/" + path); }

    static void init() {
        PayloadTypeRegistry.playC2S().register(ClaimOwnerPacket.TYPE, ClaimOwnerPacket.CODEC);
        PayloadTypeRegistry.playC2S().register(QueryPricePacket.TYPE, QueryPricePacket.CODEC);
        PayloadTypeRegistry.playS2C().register(PriceResultPacket.TYPE, PriceResultPacket.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(QueryPricePacket.TYPE, (packet, context) -> {
            var player = context.player();
            if (player.isRemoved() || packet.requestId < 0 || packet.stack.isEmpty()) return;
            var quote = SellBoxPrices.marketQuote(packet.stack);
            send(player, new PriceResultPacket(packet.requestId,
                    MarketBatch.preview(player.containerMenu, quote)), PriceResultPacket.CODEC);
        });
        PayloadTypeRegistry.playC2S().register(SetSettingsPacket.TYPE, SetSettingsPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncOwnersPacket.TYPE, SyncOwnersPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncPricesPacket.TYPE, SyncPricesPacket.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ClaimOwnerPacket.TYPE,
                (packet, context) -> { if (!context.player().isRemoved()) claim(context.player(), packet); });
        ServerPlayNetworking.registerGlobalReceiver(SetSettingsPacket.TYPE,
                (packet, context) -> { if (!context.player().isRemoved()) settings(context.player(), packet); });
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
        if (!ServerPlayNetworking.canSend(player, SyncPricesPacket.TYPE)) return;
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
        if (!ServerPlayNetworking.canSend(player, value.type())) return;
        var probe = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.registryAccess());
        try {
            // Skip invalid/oversized configured snapshots rather than disconnecting a client.
            codec.encode(probe, value);
        } catch (RuntimeException invalid) {
            SellBoxMod.LOGGER.debug("Could not encode valid Sell Box data for {}", value.type().id(), invalid);
            return;
        } finally {
            probe.release();
        }
        ServerPlayNetworking.send(player, value);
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
        public static final Type<SyncPricesPacket> TYPE = new Type<>(channel("market/prices"));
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

    /** Only the item and custom data affect Fabric component price rules. */
    public record QueryPricePacket(int requestId, net.minecraft.world.item.ItemStack stack) implements CustomPacketPayload {
        public static final Type<QueryPricePacket> TYPE = new Type<>(channel("market/query"));
        public static final StreamCodec<RegistryFriendlyByteBuf, QueryPricePacket> CODEC =
                bounded(32 * 1024, QueryPricePacket::encode, QueryPricePacket::decode);
        @Override public Type<QueryPricePacket> type() { return TYPE; }

        private static void encode(QueryPricePacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.requestId);
            buf.writeResourceLocation(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(packet.stack.getItem()));
            var data = packet.stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            buf.writeNbt(data == null ? null : data.copyTag());
        }

        private static QueryPricePacket decode(FriendlyByteBuf buf) {
            int requestId = buf.readVarInt();
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(buf.readResourceLocation());
            var stack = new net.minecraft.world.item.ItemStack(item);
            var nbt = buf.readNbt();
            if (!stack.isEmpty() && nbt != null) stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    net.minecraft.world.item.component.CustomData.of(nbt));
            return new QueryPricePacket(requestId, stack);
        }
    }

    public record PriceResultPacket(int requestId, PriceQuote quote) implements CustomPacketPayload {
        public static final Type<PriceResultPacket> TYPE = new Type<>(channel("market/price"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PriceResultPacket> CODEC =
                bounded(1024, PriceResultPacket::encode, PriceResultPacket::decode);
        @Override public Type<PriceResultPacket> type() { return TYPE; }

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
