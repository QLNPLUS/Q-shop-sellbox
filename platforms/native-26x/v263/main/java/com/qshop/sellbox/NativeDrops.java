package com.qshop.sellbox;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

final class NativeDrops {
    private NativeDrops() {}
    static void giveBack(ServerPlayer player, ItemStack stack) {
        player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
    }
}
