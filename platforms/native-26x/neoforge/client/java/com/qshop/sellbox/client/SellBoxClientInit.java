package com.qshop.sellbox.client;

import com.qshop.sellbox.SellBoxMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = SellBoxMod.MODID, value = Dist.CLIENT)
public final class SellBoxClientInit {
    private SellBoxClientInit() {}

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        SellBoxClient.onItemTooltip(event.getItemStack(), event.getContext(), event.getFlags(), event.getToolTip());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        SellBoxClient.reset();
    }
}
