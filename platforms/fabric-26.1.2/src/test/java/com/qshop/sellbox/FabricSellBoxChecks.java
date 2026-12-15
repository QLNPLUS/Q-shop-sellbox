package com.qshop.sellbox;

import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.util.ProblemReporter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Java 25 native codec and domain fixtures. Real native transfers, menu clicks and wallet integration are tested separately. */
public final class FabricSellBoxChecks {
    private static int checks;
    private static final UUID OWNER = UUID.fromString("12345678-90ab-cdef-1234-567890abcdef");

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // The standalone codec probe does not run the game's resource reload. Bind only the
        // four fixed vanilla items used by this probe; the dedicated fixture uses real datapacks.
        var fixtureComponents = net.minecraft.core.component.DataComponentMap.builder()
                .set(DataComponents.MAX_STACK_SIZE, 64).build();
        for (var item : List.of(Items.AIR, Items.OAK_LOG, Items.STICK, Items.COPPER_INGOT)) {
            var holder = item.builtInRegistryHolder();
            if (!holder.areComponentsBound()) holder.bindComponents(fixtureComponents);
        }
        inventory();
        configuration(Path.of(args[0]));
        pricingAndRecovery();
        channels();
        System.out.println("FabricSellBoxChecks: " + checks + " checks passed");
    }

    private static void inventory() {
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        int[] dirty = {0};
        SellBoxInventory original = new SellBoxInventory(() -> dirty[0]++);
        equal(27, original.getContainerSize());
        ItemStack tagged = new ItemStack(Items.OAK_LOG, 13);
        CompoundTag tag = new CompoundTag();
        tag.putString("qa", "retained");
        tagged.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        var rule = new PriceRule("minecraft:oak_log", tag, 3, "coins", PriceRule.Kind.PRICE);
        ok(rule.matches(tagged), "price rule matches native custom_data");
        ok(!rule.matches(new ItemStack(Items.OAK_LOG)), "price rule rejects plain stack");
        original.setItem(26, tagged);
        original.setItem(0, new ItemStack(Items.STICK, 2));
        equal(2, dirty[0]);
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        original.write(out);
        var encoded = out.buildResult();
        equal(27, encoded.getIntOr("Size", -1));
        SellBoxInventory restored = new SellBoxInventory(() -> dirty[0]++);
        restored.setItem(7, new ItemStack(Items.COPPER_INGOT));
        restored.read(TagValueInput.create(ProblemReporter.DISCARDING, registries, encoded));
        equal(3, dirty[0]);
        ok(ItemStack.matches(tagged, restored.getItem(26)), "end-slot item and NBT persist");
        equal(2, restored.getItem(0).getCount());
        ok(restored.getItem(7).isEmpty(), "load clears prior contents");
        equal(1, SellInterval.clamp(0));
        equal(1, SellInterval.clamp(Long.MIN_VALUE));
        equal(SellInterval.MAX_TICKS, SellInterval.clamp(Long.MAX_VALUE));
        equal("0.05", SellInterval.exactSeconds(1));
        ok(!SellIntervalText.showCountdown(1, 1, false), "Jade avoids one-tick countdown flicker");
        ok(SellIntervalText.showCountdown(40, 19, false), "long active interval has a countdown");
        ok(!SellIntervalText.showCountdown(40, 19, true), "powered box has no countdown");
    }

    private static void configuration(Path directory) throws Exception {
        Files.createDirectories(directory);
        Path path = directory.resolve("qshop_sellbox.json");
        Files.writeString(path, """
                {"defaultCurrency":"fixture","sellSound":false,"priceRules":[
                    "minecraft:oak_log|3", "invalid", "minecraft:stick|1.5|other"],
                 "nbtMultipliers":["minecraft:oak_log|{qa:1b}|2"],
                 "priceTooltipCurrencies":["fixture","other"]}
                """);
        SellBoxConfig.refresh(path);
        equal("fixture", SellBoxConfig.defaultCurrency());
        equal(false, SellBoxConfig.sellSoundEnabled());
        equal(3, SellBoxConfig.rules().size());
        equal("fixture", SellBoxConfig.rules().get(0).currency());
        equal("other", SellBoxConfig.rules().get(1).currency());
        equal(PriceRule.Kind.MULTIPLIER, SellBoxConfig.rules().get(2).kind());
        equal(List.of("fixture", "other"), SellBoxConfig.priceTooltipCurrencies());
        Files.writeString(path, "{");
        SellBoxConfig.refresh(path);
        equal("{", Files.readString(path));
        equal("fixture", SellBoxConfig.defaultCurrency());
        equal(3, SellBoxConfig.rules().size());

        Files.writeString(path, """
                {"defaultCurrency":"fixture","markets":[{"marketId":"qa:iron","referenceItems":8,"dropPercent":5}],
                 "marketRules":["minecraft:iron_ingot|100||qa:iron","minecraft:apple|3|coins|qa:missing|{qa:1b}"],
                 "priceRules":["minecraft:iron_ingot|10|fixed","minecraft:stick|3|fixture"]}
                """);
        SellBoxConfig.refresh(path);
        var previous = SellBoxConfig.rules();
        equal(4, previous.size());
        equal("fixture", previous.get(0).currency());
        equal("qa:iron", previous.get(0).marketId());
        equal("qa:missing", previous.get(1).marketId());
        equal("fixed", previous.get(2).currency());
        for (String bad : List.of(
                "{\"markets\":[{\"marketId\":\"qa:iron\",\"referenceItems\":0}]}",
                "{\"markets\":[{\"marketId\":\"qa:iron\"},{\"marketId\":\"qa:iron\"}]}",
                "{\"marketRules\":[null]}",
                "{\"marketRules\":[\"minecraft:apple|2|fixture|not-namespaced\"]}",
                "{\"marketRules\":{}}",
                "{\"marketRules\":[\"minecraft:stick|1||qa:iron\"],\"priceRules\":["
                        + String.join(",", java.util.Collections.nCopies(1024, "\"minecraft:stone|2\""))
                        + "],\"nbtMultipliers\":["
                        + String.join(",", java.util.Collections.nCopies(1024, "\"minecraft:apple|{}|2\"")) + "]}")) {
            Files.writeString(path, bad);
            SellBoxConfig.refresh(path);
            equal(previous, SellBoxConfig.rules());
            equal("fixture", SellBoxConfig.defaultCurrency());
        }
    }

    private static void pricingAndRecovery() {
        MutableWallet exact = new MutableWallet(40, 15, true);
        equal(SellBoxCredit.Status.CREDITED, SellBoxCredit.settle(exact, 15, 0).status());
        equal(55D, exact.balance);
        equal(1, exact.deposits);

        MutableWallet refused = new MutableWallet(40, 0, false);
        equal(SellBoxCredit.Status.REJECTED, SellBoxCredit.settle(refused, 15, 0).status());
        equal(40D, refused.balance);

        MutableWallet precision = new MutableWallet(40, 1, false);
        equal(SellBoxCredit.Status.REJECTED, SellBoxCredit.settle(precision, 0.11, 0).status());
        equal(0, precision.deposits);

        MutableWallet recovered = new MutableWallet(40, 3, true);
        equal(SellBoxCredit.Status.REJECTED, SellBoxCredit.settle(recovered, 15, 0).status());
        equal(40D, recovered.balance);
        equal(1, recovered.restores);

        MutableWallet ambiguous = new MutableWallet(40, 3, false);
        equal(SellBoxCredit.Status.UNCONFIRMED, SellBoxCredit.settle(ambiguous, 15, 0).status());
        equal(43D, ambiguous.balance);
        equal(1, ambiguous.deposits);

        SellBoxSavedData data = new SellBoxSavedData();
        data.recordPlayer(OWNER, "SellBoxQA");
        data.addPending(OWNER, "coins", 15, true, false);
        data.addPending(OWNER, "other", 2.5, false, true);
        SellBoxSavedData restored = SellBoxSavedData.load(data.saveTag());
        equal("SellBoxQA", restored.player(OWNER).name());
        equal(Map.of("coins", 15D, "other", 2.5D), restored.peekPending(OWNER).earnings());
        equal(true, restored.peekPending(OWNER).showActionBarNotification());
        equal(true, restored.peekPending(OWNER).showChatNotification());
        restored.markPendingPaid(OWNER, "other");
        equal(Map.of("coins", 15D), restored.peekPending(OWNER).earnings());
        restored.suspendPending(OWNER);
        SellBoxSavedData paused = SellBoxSavedData.load(restored.saveTag());
        ok(paused.hasPending(OWNER), "indeterminate payout retained durably");
        ok(paused.peekPending(OWNER).earnings().isEmpty(), "indeterminate payout never auto-replays");
    }

    private static void channels() {
        BlockPos p = new BlockPos(-82, 48, 512);
        equal("qshop_sellbox:fabric/v4/settings", SellBoxNetwork.SetSettingsPacket.TYPE.id().toString());
        var packet = new SellBoxNetwork.SetSettingsPacket(3, p, SellMode.INTERVAL, 1, true, false, true);
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            SellBoxNetwork.SetSettingsPacket.CODEC.encode(wire, packet);
            equal(packet, SellBoxNetwork.SetSettingsPacket.CODEC.decode(wire));
            ok(!wire.isReadable(), "settings body leaves no trailing bytes");
            wire.clear();
            SellBoxNetwork.SetSettingsPacket.CODEC.encode(wire, packet);
            wire.writeByte(0);
            try {
                SellBoxNetwork.SetSettingsPacket.CODEC.decode(wire);
                throw new AssertionError("settings accepted trailing bytes");
            } catch (IllegalArgumentException expected) {
                checks++;
            }
            wire.clear();
            var ownerPacket = new SellBoxNetwork.SyncOwnersPacket(12, p, OWNER, "SellBoxQA",
                    SellMode.CLOSED_GUI, 1, false, true, false);
            SellBoxNetwork.SyncOwnersPacket.CODEC.encode(wire, ownerPacket);
            equal(ownerPacket, SellBoxNetwork.SyncOwnersPacket.CODEC.decode(wire));
            ok(!wire.isReadable(), "owner body leaves no trailing bytes");
            wire.clear();
            var prices = new SellBoxNetwork.SyncPricesPacket("coins", List.of(), true,
                    Map.of("coins", "Coins"), List.of(), List.of("coins"));
            SellBoxNetwork.SyncPricesPacket.CODEC.encode(wire, prices);
            equal(prices, SellBoxNetwork.SyncPricesPacket.CODEC.decode(wire));
            ok(!wire.isReadable(), "price snapshot leaves no trailing bytes");
            wire.clear();
            wire.writeUtf("coins", 64).writeBoolean(true);
            wire.writeVarInt(1025);
            try {
                SellBoxNetwork.SyncPricesPacket.CODEC.decode(wire);
                throw new AssertionError("oversize snapshot was accepted");
            } catch (IllegalArgumentException expected) {
                checks++;
            }
        } finally {
            wire.release();
        }
    }

    private static final class MutableWallet implements SellBoxCredit.Wallet {
        double balance;
        final double effects;
        final boolean recoverable;
        int deposits;
        int restores;

        private MutableWallet(double balance, double effects, boolean recoverable) {
            this.balance = balance;
            this.effects = effects;
            this.recoverable = recoverable;
        }
        @Override public double balance() { return balance; }
        @Override public double deposit(double ignoredAmount) { deposits++; return balance += effects; }
        @Override public double restore(double prior) {
            restores++;
            if (recoverable) balance = prior;
            return balance;
        }
    }

    private static void equal(Object expected, Object actual) {
        ok(expected.equals(actual), "Expected " + expected + " but got " + actual);
    }

    private static void ok(boolean value, String description) {
        if (!value) throw new AssertionError(description);
        checks++;
    }
}
