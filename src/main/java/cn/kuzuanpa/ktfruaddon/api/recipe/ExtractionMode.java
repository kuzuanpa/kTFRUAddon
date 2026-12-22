/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.api.recipe;

import gregapi.code.TagData;
import gregapi.data.TD;

/** Each plate selects one constant output packet. Research must take whole samples. */
public enum ExtractionMode {
    COPPER       (65_536, 1_048_576, false),
    GOLD         (65_536,    65_536, true),
    ETCHED_GOLD  (262_144, 4_194_304, false),
    STRONG_MATTER(262_144,   262_144, true);

    public static final int DURATION = 2400;
    public static final int WARMUP = 200;
    public final int drive, packet;
    private final boolean time;

    ExtractionMode(int drive, int packet, boolean time) {
        this.drive = drive;
        this.packet = packet;
        this.time = time;
    }

    public TagData energy() {return time ? TD.Energy.TU : TD.Energy.QU;}
    public long perBatch() {return (long) packet * DURATION;}

    // GT persists mMinEnergy and pending products, not mCurrentRecipe.
    public static ExtractionMode forPacket(long packet) {
        for (ExtractionMode mode : values()) if (mode.packet == packet) return mode;
        return null;
    }
}
