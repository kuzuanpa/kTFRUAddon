package cn.kuzuanpa.ktfruaddon.api.tile.structure.managed;

import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureLayout.Cell;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureLayout.PartEntry;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureManager.EditFailure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureManager.Status;
import net.minecraft.world.ChunkPosition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The request persists. The plan can be rebuilt against the partially committed manifest after a reload. */
final class ManagedStructureJob {
    static final int CELLS_PER_TICK = 32;
    private static final int PLAN_STEPS_PER_TICK = 2048;

    final boolean dismantle;
    final Map<Character, Integer> settings;
    int returned;
    Status stopped;

    private ManagedStructureLayout layout;
    private Iterator<ChunkPosition> oldPositions;
    private final List<ChunkPosition> removals = new ArrayList<>();
    private int removalIndex;
    private Iterator<Map.Entry<ChunkPosition, Cell>> targets;
    private boolean planned;
    private Batch batch;

    ManagedStructureJob(boolean dismantle, Map<Character, Integer> settings, ManagedStructureLayout layout) {
        this.dismantle = dismantle;
        this.settings = Collections.unmodifiableMap(settings);
        this.layout = layout;
    }

    boolean prepare(ManagedStructureManager manager, IManagedStructureController controller,
                    Map<ChunkPosition, PartEntry> parts) {
        if (layout != null && layout.context.controller != controller) resetPlan();
        if (planned) return true;
        if (!dismantle) {
            try {
                if (layout == null) layout = ManagedStructureLayout.open(manager, controller, settings, parts);
                if (!layout.advance(PLAN_STEPS_PER_TICK)) return false;
            } catch (RuntimeException failure) {
                resetPlan();
                throw failure;
            }
        }
        if (oldPositions == null) oldPositions = parts.keySet().iterator();
        for (int checked = 0; checked < PLAN_STEPS_PER_TICK && oldPositions.hasNext(); checked++) {
            ChunkPosition pos = oldPositions.next();
            if (dismantle || !layout.cells.containsKey(pos)) removals.add(pos);
        }
        if (oldPositions.hasNext()) return false;
        oldPositions = null;
        targets = dismantle ? Collections.emptyIterator() : layout.cells.entrySet().iterator();
        planned = true;
        return true;
    }

    private void resetPlan() {
        layout = null;
        oldPositions = null;
        removals.clear();
        removalIndex = 0;
        targets = null;
        planned = false;
        batch = null;
    }

    Batch nextBatch(ManagedStructureManager manager, IManagedStructureController controller,
                    Map<ChunkPosition, PartEntry> parts) {
        if (batch != null) return batch;
        Batch next = new Batch(dismantle ? null : new ManagedStructureLayout(manager, controller));
        for (int scanned = 0; scanned < PLAN_STEPS_PER_TICK && next.size < CELLS_PER_TICK; scanned++) {
            if (removalIndex < removals.size()) {
                ChunkPosition pos = removals.get(removalIndex++);
                next.previous.put(pos, parts.get(pos));
            } else {
                if (!targets.hasNext()) break;
                Map.Entry<ChunkPosition, Cell> target = targets.next();
                ChunkPosition pos = target.getKey();
                Cell cell = target.getValue();
                PartEntry installed = parts.get(pos);
                if (installed != null && installed.samePlacement(cell) && manager.hasInstalledPart(pos, controller, cell.chosen)) continue;
                if (installed != null) next.previous.put(pos, installed);
                next.layout.cells.put(pos, cell);
            }
            next.size++;
        }
        if (next.size > 0) batch = next;
        return batch;
    }

    void committed(int refundCount) {
        returned += refundCount;
        batch = null;
    }

    boolean finished() {return planned && batch == null && removalIndex == removals.size() && !targets.hasNext();}

    void checkFormation(IManagedStructureController controller) {
        if (dismantle) return;
        layout.checkConditions();
        if (!controller.afterManagedStructureCheck(settings)) throw new EditFailure(Status.CONDITION, controller.getCoords());
    }

    static final class Batch {
        final ManagedStructureLayout layout;
        final Map<ChunkPosition, PartEntry> previous = new LinkedHashMap<>();
        int size;

        Batch(ManagedStructureLayout layout) {this.layout = layout;}
    }
}
