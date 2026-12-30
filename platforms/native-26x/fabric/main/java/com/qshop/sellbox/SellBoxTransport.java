package com.qshop.sellbox;

import com.qshop.sellbox.SellBoxNetwork.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

final class SellBoxTransport {
    static final String CHANNEL = "fabric/v4/";
    private SellBoxTransport() {}

    static boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return ServerPlayNetworking.canSend(player, type);
    }

    static void send(ServerPlayer player, CustomPacketPayload value) {
        ServerPlayNetworking.send(player, value);
    }

    static void init() {
        PayloadTypeRegistry.serverboundPlay().register(ClaimOwnerPacket.TYPE, ClaimOwnerPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SetSettingsPacket.TYPE, SetSettingsPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SyncOwnersPacket.TYPE, SyncOwnersPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SyncPricesPacket.TYPE, SyncPricesPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(QueryPricePacket.TYPE, QueryPricePacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PriceResultPacket.TYPE, PriceResultPacket.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(QueryPricePacket.TYPE,
                (packet, context) -> { if (!context.player().isRemoved()) SellBoxNetwork.query(context.player(), packet); });
        ServerPlayNetworking.registerGlobalReceiver(ClaimOwnerPacket.TYPE,
                (packet, context) -> { if (!context.player().isRemoved()) SellBoxNetwork.claim(context.player(), packet); });
        ServerPlayNetworking.registerGlobalReceiver(SetSettingsPacket.TYPE,
                (packet, context) -> { if (!context.player().isRemoved()) SellBoxNetwork.settings(context.player(), packet); });
    }
}
