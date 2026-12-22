/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.tile.multiblock.machine;

import cn.kuzuanpa.ktfruaddon.api.recipe.ExtractionMode;
import cn.kuzuanpa.ktfruaddon.api.recipe.FieldProcess;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import net.minecraft.util.ChunkCoordinates;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static cn.kuzuanpa.ktfruaddon.api.recipe.ExtractionMode.*;
import static cn.kuzuanpa.ktfruaddon.api.recipe.FieldProcess.*;
import static gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart.*;

/** Check projector coordinates and real part modes without starting Forge or creating a world. */
public final class FieldProcessRegression {
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void checkLayout(FieldProcess machine, byte face) {
        String label = machine.title + " facing " + face;
        StructureContext ctx = new StructureContext(null, StructureContext.StringBaseMode.CHECK, null, 0, 80, 0, face);
        Map<ChunkCoordinates, Character> parts = new HashMap<>();
        EndgameLayouts.forMachine(machine.id).visitLayout(ctx, Collections.emptyMap(), (symbol, predicate, x, y, z) -> {
            require(parts.put(new ChunkCoordinates(x, y, z), symbol) == null, label + ": overlapping positions");
            if ("QIOT".indexOf(symbol) < 0) return;
            TileDesc part = ((PartPredicate) predicate).getPartOptions()[0];
            int expectedId = symbol == 'T' ? 31129 : symbol == 'O' ? 31128 : 31000;
            int usage = symbol == 'I' ? ONLY_ITEM : symbol == 'O' ? ONLY_ENERGY_OUT : ONLY_ENERGY_IN;
            require(part.aRegistryMeta == expectedId && part.aUsage == usage, label + ": invalid " + symbol + " port");
        });
        require(Collections.frequency(parts.values(), 'C') == machine.compute.size(), label + ": wrong socket count");
        for (char symbol : "KIQOT".toCharArray()) {
            boolean present = symbol == 'T' ? machine.tu > 0 : symbol != 'O' || machine == EXTRACT;
            require(Collections.frequency(parts.values(), symbol) == (present ? 1 : 0), label + ": count " + symbol);
            if (!present) continue;
            int dx = symbol == 'Q' ? -2 : symbol == 'I' ? 2 : 0;
            int dy = symbol == 'O' || symbol == 'T' ? 1 : 0;
            int[] p = StructureContext.convertCoord(face, 0, 80, 0, dx, dy, 0);
            require(Character.valueOf(symbol).equals(parts.get(new ChunkCoordinates(p[0], p[1], p[2]))),
                    label + ": misplaced " + symbol);
            if (dx != 0) require(!parts.containsKey(new ChunkCoordinates(p[0], p[1] - 1, p[2])),
                    label + ": bottom access blocked when TU ports touch");
        }
    }

    public static void main(String[] args) {
        for (FieldProcess machine : FieldProcess.values()) {
            require(FieldProcess.forId(machine.id) == machine, "duplicate machine ID");
            for (byte face = 2; face <= 5; face++) checkLayout(machine, face);
        }
        for (ExtractionMode mode : ExtractionMode.values()) {
            require(ExtractionMode.forPacket(mode.packet) == mode, "ambiguous saved setting");
            require(mode.drive == EXTRACT.qu || mode.drive == HIGH_DRIVE, "unsupported drive");
        }
        require(GOLD.packet == COMPILE.tu && STRONG_MATTER.packet == SYNTHESIZE.tu, "TU supply mismatch");
        require(COPPER.packet == GENERATE.qu && ETCHED_GOLD.packet == SYNTHESIZE.qu, "QU supply mismatch");
        require(GOLD.perBatch() * 4 == STRONG_MATTER.perBatch(), "high TU setting must finish whole batches");
    }
}
