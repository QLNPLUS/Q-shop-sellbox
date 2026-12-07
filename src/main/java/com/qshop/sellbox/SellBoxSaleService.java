package com.qshop.sellbox;

import com.qshop.api.CurrencyMath;
import com.qshop.api.QShopAddonApi;
import com.qshop.QShopMod;
import com.qshop.currency.CurrencyRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SellBoxSaleService {
    public static final ResourceLocation SOURCE = ResourceLocation.fromNamespaceAndPath(
            SellBoxMod.MODID, "auto_sell");

    private SellBoxSaleService() {}

    public static void sellContents(SellBoxBlockEntity box) {
        if (box.owner() == null || !(box.getLevel() instanceof ServerLevel level)
                || level.getServer() == null) return;
        Map<String, Double> earnings = new LinkedHashMap<>();
        List<SoldItem> soldItems = new ArrayList<>();
        int itemCount = 0;
        for (int slot = 0; slot < box.items().getSlots(); slot++) {
            ItemStack stack = box.items().getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            PriceQuote quote = SellBoxPrices.resolve(stack);
            if (quote == null || quote.price() <= 0) continue;
            ItemStack removed = box.items().extractItem(slot, stack.getCount(), false);
            if (removed.isEmpty()) continue;
            itemCount += removed.getCount();
            int dec = CurrencyRegistry.decimalsOf(quote.currency());
            double lineGain = CurrencyMath.multiply(quote.price(), removed.getCount(), dec);
            double prev = earnings.getOrDefault(quote.currency(), 0D);
            earnings.put(quote.currency(), CurrencyMath.add(prev, lineGain, dec));
            soldItems.add(new SoldItem(removed, quote.price(), quote.currency()));
        }
        if (earnings.isEmpty()) return;

        UUID owner = box.owner();
        MinecraftServer server = box.getLevel().getServer();
        ServerPlayer online = server.getPlayerList().getPlayer(owner);
        for (var entry : earnings.entrySet()) {
            // QShop's UUID overload writes directly to an offline player's wallet data.
            QShopAddonApi.currency().deposit(server, owner, entry.getKey(), entry.getValue(),
                    SOURCE, box.getBlockPos());
        }
        for (SoldItem soldItem : soldItems) {
            SellBoxSaleEvents.post(soldItem.item(), online, level,
                    soldItem.itemPrice(), soldItem.currency());
        }
        if (online != null && SellBoxConfig.blockSellSoundEnabled()) {
            // null excludes nobody, so the online owner (and nearby players) hear the sound.
            level.playSound(null, online.getX(), online.getY(), online.getZ(),
                    QShopMod.TRADE_SUCCESS_SOUND.get(), SoundSource.MASTER, 1.0F, 1.0F);
        }
        if (itemCount > 0 && !earnings.isEmpty()) {
            Component message = buildSoldMessage("qshop_sellbox.message.sold",
                    "qshop_sellbox.message.sold_multi", itemCount, earnings);
            if (online != null && box.showActionBarNotification()) online.displayClientMessage(message, true);
            if (online != null && box.showChatNotification()) online.sendSystemMessage(message);
        }
    }

    /**
     * Settles the virtual /sellbox container for the player who opened it.
     * Priced items are sold to the player directly; everything else goes back to the
     * player's inventory (or is dropped when the inventory is full).
     */
    public static void sellContents(ServerPlayer player, IItemHandler items) {
        if (player.level().isClientSide) return;
        MinecraftServer server = player.getServer();
        if (server == null) return;

        Map<String, Double> earnings = new LinkedHashMap<>();
        List<SoldItem> soldItems = new ArrayList<>();
        int itemCount = 0;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            PriceQuote quote = SellBoxPrices.resolve(stack);
            if (quote == null || quote.price() <= 0) continue;
            ItemStack removed = items.extractItem(slot, stack.getCount(), false);
            if (removed.isEmpty()) continue;
            itemCount += removed.getCount();
            int dec = CurrencyRegistry.decimalsOf(quote.currency());
            double lineGain = CurrencyMath.multiply(quote.price(), removed.getCount(), dec);
            double prev = earnings.getOrDefault(quote.currency(), 0D);
            earnings.put(quote.currency(), CurrencyMath.add(prev, lineGain, dec));
            soldItems.add(new SoldItem(removed, quote.price(), quote.currency()));
        }

        if (!earnings.isEmpty()) {
            for (var entry : earnings.entrySet()) {
                QShopAddonApi.currency().deposit(player, entry.getKey(), entry.getValue(),
                        SOURCE, null);
            }
            ServerLevel level = player.serverLevel();
            if (SellBoxConfig.sellSoundEnabled()) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        QShopMod.TRADE_SUCCESS_SOUND.get(), SoundSource.MASTER, 1.0F, 1.0F);
            }
            for (SoldItem soldItem : soldItems) {
                SellBoxSaleEvents.post(soldItem.item(), player, level,
                        soldItem.itemPrice(), soldItem.currency());
            }
            Component message = buildSoldMessage("qshop_sellbox.message.command_sold",
                    "qshop_sellbox.message.command_sold_multi", itemCount, earnings);
            player.displayClientMessage(message, true);
            player.sendSystemMessage(message);
        }

        returnUnsold(player, items);
    }

    private static void returnUnsold(ServerPlayer player, IItemHandler items) {
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack stack = items.extractItem(slot, items.getStackInSlot(slot).getCount(), false);
            if (stack.isEmpty()) continue;
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
        }
    }

    private static Component buildSoldMessage(String singleKey, String multiKey,
                                              int itemCount, Map<String, Double> earnings) {
        if (earnings.size() == 1) {
            var first = earnings.entrySet().iterator().next();
            return Component.translatable(singleKey, itemCount,
                    CurrencyRegistry.format(first.getKey(), first.getValue()),
                    CurrencyRegistry.displayNameComponent(first.getKey()));
        }
        MutableComponent summary = Component.empty();
        int i = 0;
        for (var e : earnings.entrySet()) {
            if (i++ > 0) summary.append(Component.literal(", "));
            summary.append(CurrencyRegistry.formatWithUnitComponent(e.getKey(), e.getValue(), false));
        }
        return Component.translatable(multiKey, itemCount, summary);
    }

    private record SoldItem(ItemStack item, double itemPrice, String currency) {}
}
