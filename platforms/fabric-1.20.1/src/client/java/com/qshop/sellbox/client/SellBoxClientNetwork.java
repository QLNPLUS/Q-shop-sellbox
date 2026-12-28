package com.qshop.sellbox.client;

import com.qshop.sellbox.SellBoxMod;
import com.qshop.sellbox.SellBoxNetwork;
import com.qshop.sellbox.SellBoxNetwork.ClaimOwnerPacket;
import com.qshop.sellbox.SellBoxNetwork.SetSettingsPacket;
import com.qshop.sellbox.SellBoxNetwork.SyncOwnersPacket;
import com.qshop.sellbox.SellBoxNetwork.SyncPricesPacket;
import com.qshop.sellbox.SellBoxNetwork.PriceResultPacket;
import com.qshop.sellbox.SellBoxNetwork.QueryPricePacket;
import com.qshop.sellbox.SellMode;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

public final class SellBoxClientNetwork {
    private SellBoxClientNetwork() {}

    static void init() {
        register(SellBoxNetwork.OWNERS, 512, SyncOwnersPacket::decode, SellBoxClient::applyOwners);
        register(SellBoxNetwork.PRICES, SellBoxNetwork.MAX_SNAPSHOT, SyncPricesPacket::decode, SellBoxClient::applyPrices);
        register(SellBoxNetwork.PRICE, 1024, PriceResultPacket::decode, SellBoxClient::applyPriceResult);
    }

    private static <T> void register(ResourceLocation channel, int max, Function<FriendlyByteBuf,T> decoder,
                                     Consumer<T> receiver) {
        ClientPlayNetworking.registerGlobalReceiver(channel, (client, connection, buf, response) -> {
            if (buf.readableBytes() > max) return;
            final T packet;
            try {
                packet = decoder.apply(buf);
                if (buf.isReadable()) return;
            } catch (RuntimeException malformed) {
                return;
            }
            client.execute(() -> {
                if (client.getConnection() == connection) receiver.accept(packet);
            });
        });
    }

    public static void sendClaimOwner(int menu, BlockPos pos) {
        send(SellBoxNetwork.CLAIM, new ClaimOwnerPacket(menu, pos), ClaimOwnerPacket::encode, 32);
    }

    public static void sendSettings(int menu, BlockPos pos, SellMode mode, int interval,
                                    boolean actionBar, boolean chat, boolean ownerOnly) {
        send(SellBoxNetwork.SETTINGS, new SetSettingsPacket(menu, pos, mode, interval, actionBar, chat, ownerOnly),
                SetSettingsPacket::encode, 32);
    }

    static void sendPriceQuery(int request, ItemStack stack) {
        send(SellBoxNetwork.QUERY, new QueryPricePacket(request, stack.copy()), QueryPricePacket::encode, 32 * 1024);
    }

    private static <T> void send(ResourceLocation channel, T packet, BiConsumer<T,FriendlyByteBuf> encoder, int max) {
        if (!ClientPlayNetworking.canSend(channel)) return;
        FriendlyByteBuf buf = PacketByteBufs.create();
        try {
            encoder.accept(packet, buf);
            if (buf.readableBytes() > max) {
                buf.release();
                return;
            }
        } catch (RuntimeException invalid) {
            buf.release();
            SellBoxMod.LOGGER.debug("Unable to encode Sell Box input for {}", channel, invalid);
            return;
        }
        ClientPlayNetworking.send(channel, buf);
    }
}
