package cn.kuzuanpa.ktfruaddon.api.tile.storage;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** A util to store materials. No ItemStacks are stored here. */
public final class MaterialStorage {
    public static final int TYPES_PER_LAYER = 16, MAX_LAYERS = 32, MAX_TYPES = TYPES_PER_LAYER * MAX_LAYERS;
    private final Map<Short, Long> amounts = new LinkedHashMap<>();
    private final short[] slots = new short[MAX_TYPES];

    public MaterialStorage() { Arrays.fill(slots, (short)-1); }

    public Map<Short, Long> contents() { return Collections.unmodifiableMap(amounts); }
    public int size() { return amounts.size(); }
    public long amount(short material) { return amounts.getOrDefault(material, 0L); }
    public short materialAt(int slot) { return slot < 0 || slot >= slots.length ? -1 : slots[slot]; }
    public void clear() { amounts.clear(); Arrays.fill(slots, (short)-1); }

    public long insert(short material, long unit, long count, int capacity, boolean simulate) {
        if (material < 0 || unit <= 0 || count <= 0) return 0;
        long stored = amount(material);
        if (stored == 0 && size() >= Math.min(MAX_TYPES, Math.max(0, capacity))) return 0;
        long accepted = Math.min(count, (Long.MAX_VALUE - stored) / unit);
        if (!simulate && accepted > 0) {
            if (stored == 0) for (int i = 0; i < slots.length; i++) if (slots[i] < 0) { slots[i] = material; break; }
            amounts.put(material, stored + accepted * unit);
        }
        return accepted;
    }

    public long extract(short material, long unit, long count, boolean simulate) {
        if (unit <= 0 || count <= 0) return 0;
        long stored = amount(material), extracted = Math.min(count, stored / unit);
        if (!simulate && extracted > 0) {
            long remaining = stored - extracted * unit;
            if (remaining > 0) amounts.put(material, remaining);
            else {
                amounts.remove(material);
                for (int i = 0; i < slots.length; i++) if (slots[i] == material) slots[i] = -1;
            }
        }
        return extracted;
    }
}
