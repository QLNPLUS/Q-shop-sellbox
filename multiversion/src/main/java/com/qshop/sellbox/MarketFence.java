package com.qshop.sellbox;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
//? if legacy {
import java.io.DataInputStream;
import java.io.BufferedInputStream;
import java.util.zip.GZIPInputStream;
//?}
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Offline wallet files can be written before chunk and market saves. A marker is forced
 * BEFORE a market's first wallet write and is removed only on an orderly server stop after
 * comparing the persisted market snapshot. This is a retry fence, not an atomic transaction
 * across QShop player data, world chunks, and SavedData. Never infer that an unpaid item is
 * safe to retry after a crash. Only an administrator can acknowledge that reconciliation.
 */
final class MarketFence {
    private static final Logger LOG = LoggerFactory.getLogger(MarketFence.class);
    private static final Map<String, Flag> flags = new HashMap<>();
    private static boolean stopping;
    private static SellBoxMarketData live;
    private static Path root;
    private enum Flag { READY, OWNED, BLOCKED }
    private MarketFence() {}

    static void start(MinecraftServer server) {
        flags.clear();
        live = null;
        stopping = false;
        //? if modern {
        /*root = server.getWorldPath(LevelResource.ROOT).normalize();
        *///?} else {
        root = server.getWorldPath(LevelResource.ROOT).resolve("data").normalize();
        //?}
    }

    private static Path path(String id) {
        var key = UUID.nameUUIDFromBytes(id.getBytes(StandardCharsets.UTF_8));
        //? if modern {
        /*return root.resolve("data/qshop_sellbox_guard").resolve(key + ".dirty");
        *///?} else {
        return root.resolve("qshop_sellbox_guard").resolve(key + ".dirty");
        //?}
    }

    static boolean paused(String id) {
        if (root == null) return true;
        return flags.computeIfAbsent(id, key -> {
            if (Files.notExists(path(key), LinkOption.NOFOLLOW_LINKS)) return Flag.READY;
            LOG.error("Market {} is paused after an interrupted session. Reconcile the world, inventory and wallets before /sellbox market {} acknowledge", key, key);
            return Flag.BLOCKED;
        }) == Flag.BLOCKED;
    }

    static boolean arm(String id, SellBoxMarketData data) {
        if (paused(id)) return false;
        if (flags.get(id) == Flag.OWNED) return true;
        Path file = path(id);
        try {
            Files.createDirectories(file.getParent());
            try (var output = FileChannel.open(file, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                ByteBuffer bytes = StandardCharsets.UTF_8.encode(id + "\n");
                while (bytes.hasRemaining()) output.write(bytes);
                output.force(true);
            }
            live = data;
            flags.put(id, Flag.OWNED);
            return true;
        } catch (IOException | SecurityException ex) {
            flags.put(id, Flag.BLOCKED);
            LOG.error("Market {} paused: cannot persist the pre-payment guard", id, ex);
            return false;
        }
    }

    static void uncertain(String id) {
        flags.put(id, Flag.BLOCKED);
        LOG.error("Market {} paused after an ambiguous wallet write; manual reconciliation required", id);
    }

    static boolean acknowledge(String id) {
        if (!SellBoxMarkets.validId(id) || root == null || !paused(id)) return false;
        try {
            Files.deleteIfExists(path(id));
            flags.put(id, Flag.READY);
            LOG.warn("Administrator acknowledged market {} after reconciliation; no wallet, inventory or market adjustment was applied", id);
            return true;
        } catch (IOException | SecurityException ex) {
            LOG.error("Failed to remove the market guard for {}", id, ex);
            return false;
        }
    }

    static void stopping() { stopping = true; }

    static void stopped() {
        try {
            if (!stopping || live == null) return;
            //? if legacy {
            CompoundTag disk;
            try (var raw = Files.newInputStream(root.resolve("qshop_sellbox_markets.dat"));
                 var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw)))) {
                disk = NbtIo.read(in, new NbtAccounter(64L * 1024 * 1024)).getCompound("data");
            }
            if (!live.save(new CompoundTag()).equals(disk)) {
            //?} else if modern {
            /*CompoundTag disk = NbtIo.readCompressed(root.resolve("dimensions/minecraft/overworld/data/qshop_sellbox/qshop_sellbox_markets.dat"),
                    NbtAccounter.create(64L * 1024 * 1024)).getCompoundOrEmpty("data");
            if (!live.saveTag().equals(disk)) {
            *///?} else {
            /*CompoundTag disk = NbtIo.readCompressed(root.resolve("qshop_sellbox_markets.dat"),
                    NbtAccounter.create(64L * 1024 * 1024)).getCompound("data");
            if (!live.save(new CompoundTag(), null).equals(disk)) {
            *///?}
                LOG.error("Saved Sell Box market data differs from memory; leaving guard markers in place");
                return;
            }
            for (var flag : flags.entrySet()) {
                if (flag.getValue() == Flag.OWNED) Files.deleteIfExists(path(flag.getKey()));
            }
        } catch (IOException | RuntimeException ex) {
            LOG.error("Failed to validate the saved market state; guards remain in place", ex);
        } finally {
            live = null;
            root = null;
            stopping = false;
            flags.clear();
        }
    }
}
