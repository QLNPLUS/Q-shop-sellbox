package com.qshop.sellbox.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public final class SellBoxClientInit implements ClientModInitializer {
    @Override public void onInitializeClient() {
        NativeMenus.register();
        SellBoxClientNetwork.init();
        ItemTooltipCallback.EVENT.register(SellBoxClient::onItemTooltip);
        ClientPlayConnectionEvents.DISCONNECT.register((connection, client) -> client.execute(SellBoxClient::reset));
    }
}
