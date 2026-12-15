package com.qshop.sellbox.client;

import com.qshop.sellbox.SellBoxNetwork.ClaimOwnerPacket;
import com.qshop.sellbox.SellBoxNetwork.SetSettingsPacket;
import com.qshop.sellbox.SellBoxNetwork.SyncOwnersPacket;
import com.qshop.sellbox.SellBoxNetwork.SyncPricesPacket;
import com.qshop.sellbox.SellBoxNetwork.QueryPricePacket;
import com.qshop.sellbox.SellBoxNetwork.PriceResultPacket;
import com.qshop.sellbox.SellMode;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;

public final class SellBoxClientNetwork {
    private SellBoxClientNetwork() {}

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(SyncOwnersPacket.TYPE,
                (packet, context) -> SellBoxClient.applyOwners(packet));
        ClientPlayNetworking.registerGlobalReceiver(SyncPricesPacket.TYPE,
                (packet, context) -> SellBoxClient.applyPrices(packet));
        ClientPlayNetworking.registerGlobalReceiver(PriceResultPacket.TYPE,
                (packet, context) -> SellBoxClient.applyPriceResult(packet));
    }

    static void query(QueryPricePacket packet) {
        if (ClientPlayNetworking.canSend(QueryPricePacket.TYPE)) ClientPlayNetworking.send(packet);
    }

    public static void sendClaimOwner(int menu, BlockPos pos) {
        if (ClientPlayNetworking.canSend(ClaimOwnerPacket.TYPE))
            ClientPlayNetworking.send(new ClaimOwnerPacket(menu, pos));
    }

    public static void sendSettings(int menu, BlockPos pos, SellMode mode, int interval,
                                    boolean actionBar, boolean chat, boolean ownerOnly) {
        if (ClientPlayNetworking.canSend(SetSettingsPacket.TYPE))
            ClientPlayNetworking.send(new SetSettingsPacket(menu, pos, mode, interval, actionBar, chat, ownerOnly));
    }
}
