package com.qshop.sellbox;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** All dimensions use exactly the same SavedData owned by the overworld. */
final class SellBoxMarketData extends SavedData {
    private static final Codec<SellBoxMarketData> CODEC = CompoundTag.CODEC.xmap(
            SellBoxMarketData::load, SellBoxMarketData::saveTag);
    private static final SavedDataType<SellBoxMarketData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(SellBoxMod.MODID, "qshop_sellbox_markets"),
            SellBoxMarketData::new, CODEC, net.minecraft.util.datafix.DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    private final Map<String, MarketTerms.State> records = new HashMap<>();
    private final CompoundTag invalid = new CompoundTag();
    private long salt;

    private SellBoxMarketData() {
        salt = UUID.randomUUID().getLeastSignificantBits();
        setDirty();
    }

    static SellBoxMarketData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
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

    private static SellBoxMarketData load(CompoundTag in) {
        var data = new SellBoxMarketData();
        data.salt = in.getLongOr("salt", data.salt);
        CompoundTag entries = in.getCompoundOrEmpty("markets");
        for (String id : entries.keySet()) {
            var entry = entries.getCompoundOrEmpty(id);
            try {
                if (!(entry.get("total") instanceof net.minecraft.nbt.LongTag)
                        || !(entry.get("progress") instanceof net.minecraft.nbt.IntTag)
                        || !(entry.get("trend") instanceof net.minecraft.nbt.IntTag)
                        || !(entry.get("anchor") instanceof net.minecraft.nbt.LongTag))
                    throw new IllegalArgumentException("Malformed state");
                data.records.put(id, new MarketTerms.State(entry.getLongOr("total", -1),
                        entry.getIntOr("progress", -1), entry.getIntOr("trend", -1), entry.getLongOr("anchor", -1)));
            } catch (IllegalArgumentException badState) {
                data.invalid.put(id, entries.get(id).copy());
                org.slf4j.LoggerFactory.getLogger(SellBoxMarketData.class).error("Market {} paused: invalid state", id);
            }
        }
        return data;
    }

    CompoundTag saveTag() {
        CompoundTag out = new CompoundTag();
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
