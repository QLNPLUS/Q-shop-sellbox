package com.qshop.sellbox;

import com.qshop.sellbox.SellBoxNetwork.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

final class SellBoxTransport {
    static final String CHANNEL = "neo/v7/";
    private SellBoxTransport() {}

    static boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return player.connection != null && !player.isRemoved();
    }

    static void send(ServerPlayer player, CustomPacketPayload value) {
        PacketDistributor.sendToPlayer(player, value);
    }

    static void init(IEventBus bus) {
        bus.addListener(SellBoxTransport::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("7");
        registrar.playToServer(ClaimOwnerPacket.TYPE, ClaimOwnerPacket.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer sender && !sender.isRemoved())
                SellBoxNetwork.claim(sender, packet);
        });
        registrar.playToServer(SetSettingsPacket.TYPE, SetSettingsPacket.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer sender && !sender.isRemoved())
                SellBoxNetwork.settings(sender, packet);
        });
        registrar.playToClient(SyncOwnersPacket.TYPE, SyncOwnersPacket.CODEC,
                (packet, context) -> com.qshop.sellbox.client.SellBoxClient.applyOwners(packet));
        registrar.playToServer(QueryPricePacket.TYPE, QueryPricePacket.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer sender) SellBoxNetwork.query(sender, packet);
        });
        registrar.playToClient(PriceResultPacket.TYPE, PriceResultPacket.CODEC,
                (packet, context) -> com.qshop.sellbox.client.SellBoxClient.applyPriceResult(packet));
        registrar.playToClient(SyncPricesPacket.TYPE, SyncPricesPacket.CODEC,
                (packet, context) -> com.qshop.sellbox.client.SellBoxClient.applyPrices(packet));
    }
}
