package com.qshop.sellbox;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** All dimensions use exactly the same SavedData owned by the overworld. */
final class SellBoxMarketData extends SavedData {
    private static final Factory<SellBoxMarketData> FACTORY =
            new Factory<>(SellBoxMarketData::new, SellBoxMarketData::load, null);
    private final Map<String, MarketTerms.State> records = new HashMap<>();
    private final CompoundTag invalid = new CompoundTag();
    private long salt;

    private SellBoxMarketData() {
        salt = UUID.randomUUID().getLeastSignificantBits();
        setDirty();
    }

    static SellBoxMarketData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "qshop_sellbox_markets");
    }

    long salt() { return salt; }

    MarketTerms.State get(String id, MarketTerms terms, long now) {
        if (invalid.contains(id)) return null;
        MarketTerms.State old = records.getOrDefault(id, MarketTerms.State.EMPTY);
        MarketTerms.State current = old.at(terms, now);
        if (current != old) put(id, current);
        return current;
    }

    void put(String id, MarketTerms.State value) {
        records.put(id, value);
        setDirty();
    }

    private static SellBoxMarketData load(CompoundTag in, HolderLookup.Provider registries) {
        var data = new SellBoxMarketData();
        if (in.contains("salt", Tag.TAG_LONG)) data.salt = in.getLong("salt");
        CompoundTag entries = in.getCompound("markets");
        for (String id : entries.getAllKeys()) {
            var entry = entries.getCompound(id);
            try {
                if (!entry.contains("total", Tag.TAG_LONG) || !entry.contains("progress", Tag.TAG_INT)
                        || !entry.contains("trend", Tag.TAG_INT) || !entry.contains("anchor", Tag.TAG_LONG))
                    throw new IllegalArgumentException("Malformed state");
                data.records.put(id, new MarketTerms.State(entry.getLong("total"), entry.getInt("progress"),
                        entry.getInt("trend"), entry.getLong("anchor")));
            } catch (IllegalArgumentException badState) {
                data.invalid.put(id, entries.get(id).copy());
                org.slf4j.LoggerFactory.getLogger(SellBoxMarketData.class).error("Market {} paused: invalid state", id);
            }
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag out, HolderLookup.Provider registries) {
        out.putLong("salt", salt);
        CompoundTag entries = invalid.copy();
        records.forEach((id, s) -> {
            CompoundTag entry = new CompoundTag();
            entry.putLong("total", s.total());
            entry.putInt("progress", s.progress());
            entry.putInt("trend", s.trend());
            entry.putLong("anchor", s.anchor());
            entries.put(id, entry);
        });
        out.put("markets", entries);
        return out;
    }
}
