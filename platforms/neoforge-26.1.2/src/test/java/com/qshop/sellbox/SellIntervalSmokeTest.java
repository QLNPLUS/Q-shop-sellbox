package com.qshop.sellbox;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.Locale;
import java.util.Random;
import java.util.UUID;

/** Runs through the existing native Sell Box smokeTest task. */
public final class SellIntervalSmokeTest {
    private SellIntervalSmokeTest() {}

    public static void run() {
        equal(1, SellInterval.clamp(Long.MIN_VALUE), "min bound cannot underflow");
        equal(1, SellInterval.clamp(0), "zero becomes one tick");
        equal(1, SellInterval.clamp(1), "true one-tick interval");
        equal(20, SellInterval.clamp(20), "one second is still twenty ticks");
        equal(21, SellInterval.clamp(21), "no integral-second rounding");
        equal(12096000, SellInterval.clamp(Long.MAX_VALUE), "existing upper bound");
        equal(1200, SellInterval.DEFAULT_TICKS, "existing default");
        equal(1, SellInterval.remainingTicks(1, 100L, 101L), "next eligible server tick");
        equal(21, SellInterval.remainingTicks(21, -1L, Long.MAX_VALUE), "no initialized clock");
        equal(21, SellInterval.remainingTicks(21, 100L, Long.MAX_VALUE), "countdown delta stays bounded");
        equal(19, SellInterval.remainingTicks(21, 100L, 119L), "countdown exact");
        equal(21, SellInterval.remainingTicks(21, 100L, 100L), "due interval rolls to next sale");

        SellInterval.Editor edit = new SellInterval.Editor(1200);
        equal(SellInterval.Unit.SECONDS, edit.unit(), "existing default editor");
        for (int i = 0; i < 4; i++) edit.cycle();
        equal(SellInterval.Unit.TICKS, edit.unit(), "ticks configurable via normal editor");
        edit.edit("1");
        equal(1, edit.ticks(), "one tick typed directly");
        edit.cycle();
        equal("0.05", edit.text(), "one tick projected to seconds");
        equal(1, edit.ticks(), "one tick survives projection");
        edit.refresh(1200);
        equal(1, edit.ticks(), "delayed server sync cannot clobber an edit");
        edit.edit(".");
        equal(1, edit.ticks(), "incomplete entry retains draft");
        edit.edit("1.05");
        equal(21, edit.ticks(), "exact tick equivalent from seconds");
        edit.edit("9999999999999999");
        equal(SellInterval.MAX_TICKS, edit.ticks(), "typed upper clamp");
        edit.edit("0");
        equal(1, edit.ticks(), "typed zero lower clamp");
        equal(false, SellInterval.Unit.TICKS.accepts("1t"), "unit suffix is not part of numeric field");
        equal(false, SellInterval.Unit.TICKS.accepts("1.05"), "ticks require whole numbers");
        equal(false, SellInterval.Unit.SECONDS.accepts("-1"), "negative input is not accepted");

        edit = new SellInterval.Editor(21);
        equal(SellInterval.Unit.TICKS, edit.unit(), "non-multiple reopens in ticks");
        equal("21", edit.text(), "exact reopening");
        for (int i = 0; i < 5; i++) {
            edit.cycle();
            equal(21, edit.ticks(), "unit changes do not change exact pending ticks");
        }
        edit.refresh(40);
        equal(40, edit.ticks(), "untouched draft follows authoritative update");

        Random r = new Random(21);
        for (int i = 0; i < 2048; i++) {
            int interval = i < 31 ? i + 1 : r.nextInt(SellInterval.MAX_TICKS) + 1;
            SellInterval.Editor e = new SellInterval.Editor(interval);
            for (int j = 0; j < 5; j++) {
                e.cycle();
                equal(interval, e.ticks(), "projection round trip");
                equal(interval, e.unit().read(e.text(), -1), "explicit precision still resolves to exact tick");
            }
        }

        CompoundTag persisted = new CompoundTag();
        equal(1200, read(persisted), "legacy missing key");
        persisted.putString("saleIntervalTicks", "invalid");
        equal(1200, read(persisted), "wrong NBT type");
        for (int ticks : new int[]{1, 20, 21, 1200, SellInterval.MAX_TICKS}) {
            persisted.putInt("saleIntervalTicks", ticks);
            equal(ticks, read(persisted.copy()), "native tag exact round trip");
            packet(ticks);
        }
        persisted.putLong("saleIntervalTicks", Long.MAX_VALUE);
        equal(SellInterval.MAX_TICKS, read(persisted), "oversized migrated numeric tag clamped");
        persisted.putLong("saleIntervalTicks", Long.MIN_VALUE);
        equal(1, read(persisted), "underflowed migrated numeric tag clamped");

        duration(Integer.MIN_VALUE, 0);
        duration(0, 0);
        duration(1, 1);
        duration(19, 1);
        duration(20, 1);
        duration(21, 2);
        duration(39, 2);
        duration(40, 2);
        duration(41, 3);
        duration(1200, 60);
        duration(SellInterval.MAX_TICKS, 604800);
        duration(Integer.MAX_VALUE, 107374183);
        fastConfigured(1, "execution_interval_tick");
        fastConfigured(19, "execution_interval_ticks");
        secondConfigured(20, 1);
        secondConfigured(21, 2);
        equal(false, SellIntervalText.showCountdown(1, 1, false), "hide one-tick countdown");
        equal(false, SellIntervalText.showCountdown(19, 19, false), "hide configured sub-second countdown");
        equal(true, SellIntervalText.showCountdown(20, 1, false), "keep final tick of a one-second countdown");
        equal(true, SellIntervalText.showCountdown(21, 1, false), "threshold is configured interval, not remainder");
        equal(false, SellIntervalText.showCountdown(21, 0, false), "no elapsed countdown");
        equal(false, SellIntervalText.showCountdown(21, 21, true), "paused countdown not known");
        legacyPending();
        System.out.println("Sell Box tick smoke: exact editor, 2048×5 projections, bounds, native tag and packet, and Jade durations passed");
    }

    private static void legacyPending() {
        UUID owner = new UUID(10L, 20L);
        CompoundTag entry = new CompoundTag();
        entry.store("uuid", UUIDUtil.CODEC, owner);
        CompoundTag currencies = new CompoundTag();
        currencies.putDouble("coins", 12);
        currencies.putDouble("tokens", 7);
        entry.put("currencies", currencies);
        ListTag pending = new ListTag();
        pending.add(entry);
        CompoundTag prior = new CompoundTag();
        prior.put("pending", pending);
        SellBoxSavedData data = SellBoxSavedData.load(prior);
        equal(12D, data.pendingSnapshot(owner).earnings().get("coins"), "legacy claim loaded");
        equal(true, data.pendingSnapshot(owner).showChatNotification(), "legacy default messaging");
        data.commitPending(owner, "coins", 11D);
        equal(12D, data.pendingSnapshot(owner).earnings().get("coins"), "partial claim retained");
        data.commitPending(owner, "coins", 12D);
        data.fencePending(owner, "tokens");
        SellBoxSavedData saved = SellBoxSavedData.load(data.saveTag());
        equal(true, saved.pendingSnapshot(owner).earnings().isEmpty(), "neither paid nor fenced claims retried");
        equal(true, saved.hasPending(owner), "ambiguous claim remains durable");
    }

    private static int read(CompoundTag tag) {
        return SellBoxIntervalData.read(
                TagValueInput.create(ProblemReporter.DISCARDING, RegistryAccess.EMPTY, tag));
    }

    private static void fastConfigured(int ticks, String key) {
        TranslatableContents text = (TranslatableContents) SellIntervalText.configuredLine(ticks).getContents();
        equal("qshop_sellbox.jade." + key, text.getKey(), "Jade fixed tick label");
        equal(ticks, text.getArgs()[0], "Jade exact configured ticks, not the remainder");
    }

    private static void secondConfigured(int ticks, int seconds) {
        TranslatableContents text = (TranslatableContents) SellIntervalText.configuredLine(ticks).getContents();
        equal("qshop_sellbox.jade.interval", text.getKey(), "Jade configured seconds label");
        TranslatableContents duration = (TranslatableContents)
                ((net.minecraft.network.chat.Component) text.getArgs()[0]).getContents();
        equal(seconds, duration.getArgs()[0], "Jade configured interval uses whole seconds");
    }

    private static void duration(int ticks, int seconds) {
        TranslatableContents text = (TranslatableContents) SellIntervalText.duration(ticks).getContents();
        equal("qshop_sellbox.duration." + (seconds == 1 ? "second" : "seconds"), text.getKey(), "Jade duration key");
        equal(seconds, text.getArgs()[0], "Jade whole seconds");
    }

    private static void packet(int ticks) {
        SellBoxNetwork.SetSettingsPacket outgoing = new SellBoxNetwork.SetSettingsPacket(
                BlockPos.ZERO, SellMode.INTERVAL, ticks, true, false, true);
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            SellBoxNetwork.SetSettingsPacket.encode(outgoing, buffer);
            equal(outgoing, SellBoxNetwork.SetSettingsPacket.decode(buffer), "native settings packet round trip");
            equal(0, buffer.readableBytes(), "no extra protocol fields");
        } finally {
            buffer.release();
        }
    }

    private static void equal(Object expected, Object actual, String what) {
        if (!expected.equals(actual)) {
            throw new AssertionError(String.format(Locale.ROOT, "%s: expected %s, got %s", what, expected, actual));
        }
    }
}
