package com.qshop.sellbox;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** Independent test-only filesystem guard/parse probe against the actual native classes. */
public final class MarketFenceChecks {
    private MarketFenceChecks() {}
    private static int checks;

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Expected disposable root and market path ABI");
        Path parent = Path.of(args[0]).toAbsolutePath().normalize();
        Files.createDirectories(parent);
        Path root = Files.createTempDirectory(parent, "fence-");
        boolean modern = Boolean.parseBoolean(args[1]);
        Path marker = root.resolve(modern ? "data/qshop_sellbox_guard" : "qshop_sellbox_guard")
                .resolve(UUID.nameUUIDFromBytes("qa:iron".getBytes(StandardCharsets.UTF_8)) + ".dirty");
        Field worldRoot = MarketFence.class.getDeclaredField("root");
        worldRoot.setAccessible(true);
        try {
            // This test does not create a fake wallet or alter any real server.
            // Set only the test path otherwise obtained from MinecraftServer.start().
            MarketFence.stopped();
            worldRoot.set(null, root);
            require(!MarketFence.paused("qa:iron"), "fresh market not paused");
            require(MarketFence.arm("qa:iron", null), "first guard armed");
            require(Files.readString(marker, StandardCharsets.UTF_8).equals("qa:iron\n"), "exact durable marker");
            byte[] original = Files.readAllBytes(marker);
            require(MarketFence.arm("qa:iron", null), "reattempt in same owned session is idempotent");
            require(java.util.Arrays.equals(original, Files.readAllBytes(marker)), "marker not replaced");
            MarketFence.uncertain("qa:iron");
            require(MarketFence.paused("qa:iron") && !MarketFence.arm("qa:iron", null), "uncertain credit cannot repeat");
            MarketFence.stopped(); // No confirmed live snapshot: never delete the marker.
            require(Files.isRegularFile(marker), "unconfirmed marker persists");
            worldRoot.set(null, root);
            require(MarketFence.paused("qa:iron") && !MarketFence.arm("qa:iron", null), "restart discovers marker and refuses retry");
            require(!MarketFence.acknowledge("invalid id"), "invalid acknowledgment rejected");
            require(MarketFence.acknowledge("qa:iron"), "explicit reconciliation acknowledgment");
            require(!Files.exists(marker) && !MarketFence.paused("qa:iron"), "acknowledgment clears fence only");
            require(!MarketFence.acknowledge("qa:iron"), "second acknowledgment is not another transition");

            CompoundTag a = NbtStrings.parse("{qa:1b,nested:{name:\"iron\"}}");
            CompoundTag clone = NbtStrings.parse(a);
            require(a.equals(clone) && a != clone, "native compound copied");
            require(NbtStrings.parse(null).isEmpty() && NbtStrings.parse("").isEmpty(), "empty tag inputs");
            require(NbtStrings.parse(com.google.gson.JsonParser.parseString("{\"qa\":1,\"nested\":{\"name\":\"iron\"}}")).toString().contains("iron"), "JSON-shaped nested tag");
            try { NbtStrings.parse("not valid SNBT or JSON tag"); throw new AssertionError("invalid tag accepted"); }
            catch (IllegalArgumentException expected) { checks++; }
        } finally {
            MarketFence.stopped();
            // Only the isolated test's marker and known child directories are removed.
            Files.deleteIfExists(marker);
            Files.deleteIfExists(marker.getParent());
            if (modern) Files.deleteIfExists(root.resolve("data"));
            Files.deleteIfExists(root);
        }
        System.out.println("SELLBOX_MARKET_FENCE_PASS checks=" + checks + " modernPath=" + modern);
    }

    private static void require(boolean ok, String explanation) {
        if (!ok) throw new AssertionError(explanation);
        checks++;
    }
}
