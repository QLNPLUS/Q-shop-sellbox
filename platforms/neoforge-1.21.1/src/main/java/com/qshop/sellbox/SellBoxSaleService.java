package com.qshop.sellbox;

import com.qshop.QShopMod;
import com.qshop.api.CurrencyChangedEvent;
import com.qshop.api.CurrencyMath;
import com.qshop.api.QShopAddonApi;
import com.qshop.currency.CurrencyRegistry;
import com.qshop.kubejs.QShopCurrencyEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

public final class SellBoxSaleService {
    public static final ResourceLocation SOURCE = ResourceLocation.fromNamespaceAndPath(
            SellBoxMod.MODID, "auto_sell");
    private static final Logger LOGGER = LoggerFactory.getLogger(SellBoxSaleService.class);

    // Identity guards prevent a price or notification callback from settling the same inventory again.
    private static final ThreadLocal<Set<IItemHandler>> ACTIVE =
            ThreadLocal.withInitial(() -> Collections.newSetFromMap(new IdentityHashMap<>()));
    private static final Map<MinecraftServer, Set<UUID>> UNCONFIRMED_OWNERS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private SellBoxSaleService() {}

    public static void sellContents(SellBoxBlockEntity box) {
        UUID owner = box.owner();
        if (owner == null || box.isSaleSettlementSuspended() || !(box.getLevel() instanceof ServerLevel level)
                || !(box.items() instanceof ItemStackHandler items)) return;
        MinecraftServer server = level.getServer();
        if (server == null || !server.isSameThread() || !ACTIVE.get().add(items)) return;
        try {
            MarketGuard guard = box.takeCloseGuard();
            if (guard != null && !guard.current(items)) return;
            ServerPlayer online = server.getPlayerList().getPlayer(owner);
            SalePlan plan = new SalePlan();
            for (int slot = 0; slot < items.getSlots(); slot++) {
                ItemStack stack = items.getStackInSlot(slot).copy();
                if (stack.isEmpty()) continue;
                // Legacy price redirects can rebuild a quote without its market ID. Keep
                // them for unbound items only; explicit bindings always use the server quote.
                var market = SellBoxPrices.marketQuote(stack);
                plan.add(slot, stack, market != null ? market : SellBoxPrices.resolve(stack));
            }
            Settlement sale = settle(server, owner, box.getBlockPos(), items, plan,
                    () -> owner.equals(box.owner()) && !box.isRemoved(), box::suspendSaleSettlement);
            if (sale.earnings.isEmpty()) return;
            announce(sale, owner, online, level, box.getBlockPos());
            if (online == null) return;
            if (SellBoxConfig.blockSellSoundEnabled()) playSound(level, online);
            Component message = buildSoldMessage("qshop_sellbox.message.sold",
                    "qshop_sellbox.message.sold_multi", sale.quantity, sale.earnings);
            if (box.showActionBarNotification() || box.showChatNotification()) message = BusinessNotice.mark(message);
            if (box.showActionBarNotification()) online.displayClientMessage(message, true);
            if (box.showChatNotification()) online.sendSystemMessage(message);
        } finally {
            finishGuard(items);
        }
    }

    /** Settles a virtual /sellbox and returns every rejected or unpriced stack to its owner. */
    public static void sellContents(ServerPlayer player, IItemHandler items) {
        if (player.level().isClientSide) return;
        MinecraftServer server = player.getServer();
        if (server == null || !server.isSameThread() || !ACTIVE.get().add(items)) return;
        try {
            Settlement sale;
            try {
                if (items instanceof SellBoxCommandMenu.TemporaryItems temporary
                        && temporary.guard != null && !temporary.guard.current(items)) return;
                SalePlan plan = new SalePlan();
                for (int slot = 0; slot < items.getSlots(); slot++) {
                    ItemStack stack = items.getStackInSlot(slot).copy();
                    if (stack.isEmpty()) continue;
                    // Legacy price redirects can rebuild a quote without its market ID. Keep
                    // them for unbound items only; explicit bindings always use the server quote.
                    var market = SellBoxPrices.marketQuote(stack);
                    plan.add(slot, stack, market != null ? market : SellBoxPrices.resolve(stack));
                }
                sale = items instanceof ItemStackHandler owned
                        ? settle(server, player.getUUID(), null, owned, plan, () -> true, () -> {})
                        : new Settlement();
            } finally {
                returnUnsold(player, items);
            }
            if (sale.earnings.isEmpty()) return;
            ServerLevel level = player.serverLevel();
            announce(sale, player.getUUID(), player, level, null);
            if (SellBoxConfig.sellSoundEnabled()) playSound(level, player);
            Component message = BusinessNotice.mark(buildSoldMessage("qshop_sellbox.message.command_sold",
                    "qshop_sellbox.message.command_sold_multi", sale.quantity, sale.earnings));
            player.displayClientMessage(message, true);
            player.sendSystemMessage(message);
        } finally {
            finishGuard(items);
        }
    }

    private static Settlement settle(MinecraftServer server, UUID owner, BlockPos pos,
                                     ItemStackHandler items, SalePlan plan, BooleanSupplier stillOwned, Runnable suspend) {
        Settlement result = new Settlement();
        Set<UUID> stopped = UNCONFIRMED_OWNERS.computeIfAbsent(server, ignored -> Collections.synchronizedSet(new HashSet<>()));
        if (stopped.contains(owner)) return result;

        plan.complete();
        var currency = QShopAddonApi.currency();
        for (var entry : plan.batches.entrySet()) {
            if (!stillOwned.getAsBoolean()) break;
            String id = entry.getKey();
            Batch batch = entry.getValue();
            if (!Double.isFinite(batch.amount) || batch.lines.stream().anyMatch(line ->
                    !ItemStack.matches(line.original(), items.getStackInSlot(line.slot())))) continue;
            var reserved = new LinkedHashMap<String, SellBoxMarkets.Snapshot>();
            for (var entryCount : batch.marketCounts.entrySet()) {
                var snap = SellBoxMarkets.snapshot(entryCount.getKey());
                if (snap == null || snap.remaining() < entryCount.getValue()) break;
                reserved.put(entryCount.getKey(), snap);
            }
            if (reserved.size() != batch.marketCounts.size()) continue;

            // The native handler and ledger run on the server thread. Do not dispatch external
            // currency callbacks while the paid-for inventory is still present.
            SellBoxCredit.Receipt receipt = SellBoxCredit.settle(new SellBoxCredit.Wallet() {
                public double balance() { return currency.getBalance(server, owner, id); }
                public double deposit(double amount) {
                    for (var market : reserved.entrySet()) {
                        if (!MarketFence.arm(market.getKey(), market.getValue().data())) return balance();
                    }
                    return currency.deposit(server, owner, id, amount, SOURCE, pos, false);
                }
                public double restore(double balance) { return currency.set(server, owner, id, balance, SOURCE, pos, false); }
            }, batch.amount, batch.decimals);
            if (receipt.status() == SellBoxCredit.Status.UNCONFIRMED) {
                reserved.keySet().forEach(MarketFence::uncertain);
                stopped.add(owner);
                suspend.run();
                LOGGER.error("Sell Box: ambiguous credit for {} ({}, {}) at {}; items retained and automatic retry stopped",
                        owner, id, batch.amount, pos);
                break;
            }
            if (receipt.status() != SellBoxCredit.Status.CREDITED) continue;

            for (SoldItem line : batch.lines) {
                // This is the mod-owned ItemStackHandler, not an arbitrary automation capability.
                // Keep any units beyond the current price tier intact, including all components.
                int left = line.original().getCount() - line.item().getCount();
                items.setStackInSlot(line.slot(), left == 0 ? ItemStack.EMPTY : line.original().copyWithCount(left));
                result.quantity += line.item().getCount();
                result.soldItems.add(line);
            }
            reserved.forEach((market, snapshot) -> snapshot.sell(market, batch.marketCounts.get(market)));
            result.earnings.put(id, batch.amount);
            result.credits.put(id, receipt);
        }
        return result;
    }

    private static void announce(Settlement sale, UUID owner, ServerPlayer online, ServerLevel level, BlockPos pos) {
        // Same recipients, source, position and one currency event per credited currency as the
        // QShop API; dispatch after slot removal so observers cannot re-sell settled stock.
        for (var entry : sale.credits.entrySet()) {
            String id = entry.getKey();
            SellBoxCredit.Receipt credit = entry.getValue();
            NeoForge.EVENT_BUS.post(new CurrencyChangedEvent(
                    online, owner, id, credit.before(), credit.after(), SOURCE, pos));
            if (online != null) QShopCurrencyEvents.post(online, id, credit.before(), credit.after(), SOURCE, pos);
        }
        for (SoldItem item : sale.soldItems) {
            SellBoxSaleEvents.post(item.item(), online, level, item.itemPrice(), item.currency());
        }
    }

    private static void finishGuard(IItemHandler items) {
        Set<IItemHandler> active = ACTIVE.get();
        active.remove(items);
        if (active.isEmpty()) ACTIVE.remove();
    }

    private static void playSound(ServerLevel level, ServerPlayer player) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                QShopMod.TRADE_SUCCESS_SOUND.get(), SoundSource.MASTER, 1.0F, 1.0F);
    }

    private static void returnUnsold(ServerPlayer player, IItemHandler items) {
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack stack = items.extractItem(slot, items.getStackInSlot(slot).getCount(), false);
            if (!stack.isEmpty() && !player.getInventory().add(stack)) player.drop(stack, false);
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

    private static final class SalePlan {
        private final Map<String, Batch> batches = new LinkedHashMap<>();

        private final MarketBatch markets = new MarketBatch();

        void add(int slot, ItemStack stack, PriceQuote quote) {
            if (quote != null && quote.market()) {
                markets.add(slot, stack, quote);
                return;
            }
            if (quote == null || !Double.isFinite(quote.price()) || quote.price() <= 0D
                    || quote.currency() == null || CurrencyRegistry.get(quote.currency()) == null) return;
            int decimals = CurrencyRegistry.decimalsOf(quote.currency());
            double gain = CurrencyMath.multiply(quote.price(), stack.getCount(), decimals);
            if (!Double.isFinite(gain) || gain <= 0D) return;
            Batch batch = batches.computeIfAbsent(quote.currency(), ignored -> new Batch(decimals));
            batch.amount = SellBoxCredit.exactSum(batch.amount, gain, decimals);
            batch.lines.add(new SoldItem(slot, stack, stack, quote.price(), quote.currency()));
        }

        void complete() {
            markets.complete(fill -> {
                PriceQuote q = fill.quote();
                int decimals = CurrencyRegistry.decimalsOf(q.currency());
                Batch batch = batches.computeIfAbsent(q.currency(), ignored -> new Batch(decimals));
                batch.amount = SellBoxCredit.exactSum(batch.amount, fill.proceeds(), decimals);
                batch.marketCounts.merge(q.marketId(), fill.count(), Integer::sum);
                batch.lines.add(new SoldItem(fill.slot(), fill.original(), fill.original().copyWithCount(fill.count()),
                        q.price(), q.currency()));
            });
        }
    }

    private static final class Batch {
        private final int decimals;
        private final Map<String, Integer> marketCounts = new LinkedHashMap<>();
        private final List<SoldItem> lines = new ArrayList<>();
        private double amount;
        private Batch(int decimals) { this.decimals = decimals; }
    }

    private static final class Settlement {
        private final Map<String, Double> earnings = new LinkedHashMap<>();
        private final Map<String, SellBoxCredit.Receipt> credits = new LinkedHashMap<>();
        private final List<SoldItem> soldItems = new ArrayList<>();
        private int quantity;
    }

    private record SoldItem(int slot, ItemStack original, ItemStack item, double itemPrice, String currency) {}
}
