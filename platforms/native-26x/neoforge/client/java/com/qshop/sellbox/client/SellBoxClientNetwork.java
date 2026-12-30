package com.qshop.sellbox.client;

import com.qshop.sellbox.SellBoxNetwork.ClaimOwnerPacket;
import com.qshop.sellbox.SellBoxNetwork.SetSettingsPacket;
import com.qshop.sellbox.SellMode;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.minecraft.core.BlockPos;

public final class SellBoxClientNetwork {
    private SellBoxClientNetwork() {}

    static void query(com.qshop.sellbox.SellBoxNetwork.QueryPricePacket packet) {
        ClientPacketDistributor.sendToServer(packet);
    }

    public static void sendClaimOwner(int menu, BlockPos pos) {
        ClientPacketDistributor.sendToServer(new ClaimOwnerPacket(menu, pos));
    }

    public static void sendSettings(int menu, BlockPos pos, SellMode mode, int interval,
                                    boolean actionBar, boolean chat, boolean ownerOnly) {
        ClientPacketDistributor.sendToServer(new SetSettingsPacket(menu, pos, mode, interval, actionBar, chat, ownerOnly));
    }
}
