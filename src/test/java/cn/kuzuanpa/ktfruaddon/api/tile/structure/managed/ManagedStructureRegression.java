package cn.kuzuanpa.ktfruaddon.api.tile.structure.managed;

import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure.LayoutCursor;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.layerType.ExpandableLayer;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.IStructurePredicate;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Run with a Forge/GT bootstrap, or pass --layout-only for the standalone layout checks. */
public final class ManagedStructureRegression {
    public static void main(String[] args) throws IOException {
        deterministicRepeats();
        allAxesAndFacings();
        largeLayoutCanPause();
        if (args.length == 1 && args[0].equals("--layout-only")) {
            System.out.println("Managed structure layout regressions passed");
            return;
        }
        ownershipSurvivesReload();
        managerSettingsSurviveReload();
        legacyJobBecomesMachineJob();
        largeManifestSurvivesReload();
        stockSurvivesUnbuiltManagerReload();
        System.out.println("Managed structure regressions passed");
    }

    private static void deterministicRepeats() {
        ExpandableLayer expandable = new ExpandableLayer(3).variation(" B").variation("C");
        expandable.setExtraData("3");
        LayerStructure structure = new LayerStructure(StructureContext.Axis.Y);
        structure.layerRule("FEF").fixedLayer('F', "A").layer('E', expandable);
        structure.where('A', new VisitOnly()).where('B', new VisitOnly()).where('C', new VisitOnly());

        check(visit(structure, (byte) 2, 'E', 2).equals(Arrays.asList(
                "A:10,20,30", "B:10,21,31", "C:10,22,30", "B:10,23,31", "C:10,24,30", "A:10,25,30")),
                "each repeat includes every variation and moves subsequent fixed layers");
        check(visit(structure, (byte) 2, 'E', 0).equals(Arrays.asList("A:10,20,30", "A:10,21,30")), "zero repeats skips the layer");
        check(visit(structure, (byte) 2, 'E', 1).equals(Arrays.asList("A:10,20,30", "B:10,21,31", "C:10,22,30", "A:10,23,30")),
                "different requests against the same blueprint remain independent");
        check(expandable.extraData == 3 && expandable.repeatCount == 0, "managed traversal leaves legacy expansion state alone");
        check(structure.getExpansionLimits().equals(Collections.singletonMap('E', 3)),
                "manager receives the declared repeat limit without inspecting layer internals");
        expectInvalid(() -> visit(structure, (byte) 2, 'E', -1));
        expectInvalid(() -> visit(structure, (byte) 2, 'E', 4));
        expectInvalid(() -> visit(structure, (byte) 2, 'F', 1));
    }

    private static void allAxesAndFacings() {
        for (StructureContext.Axis axis : StructureContext.Axis.values()) {
            LayerStructure structure = new LayerStructure(axis);
            structure.layerRule("FF").fixedLayer('F', " A", "B").where('A', new VisitOnly()).where('B', new VisitOnly());
            structure.setOffset(2, -1, 3);
            for (byte facing = 0; facing < 6; facing++) {
                List<String> cells = new ArrayList<>();
                for (int layer = 0; layer < 2; layer++) {
                    if (axis == StructureContext.Axis.X) {
                        cells.add(mapped('A', facing, 2 + layer, -1, 4));
                        cells.add(mapped('B', facing, 2 + layer, 0, 3));
                    } else if (axis == StructureContext.Axis.Y) {
                        cells.add(mapped('A', facing, 2, -1 + layer, 4));
                        cells.add(mapped('B', facing, 3, -1 + layer, 3));
                    } else {
                        cells.add(mapped('A', facing, 3, -1, 3 + layer));
                        cells.add(mapped('B', facing, 2, 0, 3 + layer));
                    }
                }
                List<String> actual = new ArrayList<>();
                structure.visitLayout(context(facing), Collections.emptyMap(), (symbol, predicate, x, y, z) ->
                        actual.add(cell(symbol, x, y, z)));
                check(actual.equals(cells), "layer geometry for " + axis + " and facing " + facing);
                actual.clear();
                LayoutCursor cursor = structure.openLayout(context(facing), Collections.emptyMap(), (symbol, predicate, x, y, z) ->
                        actual.add(cell(symbol, x, y, z)));
                while (cursor.advance()) {}
                check(actual.equals(cells), "bounded traversal geometry for " + axis + " and facing " + facing);
            }
        }
    }

    private static void largeLayoutCanPause() {
        char[] row = new char[500];
        Arrays.fill(row, 'A');
        LayerStructure structure = new LayerStructure(StructureContext.Axis.Y).layerRule("E")
                .layer('E', new ExpandableLayer(200).variation(new String(row))).where('A', new VisitOnly());
        int[] visited = {0};
        LayoutCursor cursor = structure.openLayout(context((byte) 2), Collections.singletonMap('E', 200),
                (symbol, predicate, x, y, z) -> {
                    int index = visited[0]++;
                    check(x == 10 && y == 20 + index / 500 && z == 30 + index % 500, "resumed layout coordinates");
                });
        check(visited[0] == 0, "opening a cursor is lazy");
        for (int step = 0; step < 32; step++) check(cursor.advance(), "budgeted cursor has work");
        check(visited[0] == 32, "one cursor step visits at most one cell");
        while (cursor.advance()) {}
        check(visited[0] == 100_000, "all 100,000 cells are visited exactly once");
    }

    private static void ownershipSurvivesReload() {
        NBTTagCompound managed = new NBTTagCompound();
        managed.setLong("most", 123);
        managed.setLong("least", 456);
        managed.setInteger("x", 40);
        managed.setInteger("y", 55);
        managed.setInteger("z", 60);
        managed.setBoolean("paid", true);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setTag("ktfru.managedPart", managed);
        ManagedStructurePart part = new ManagedStructurePart();
        part.readFromNBT2(tag);

        check(part.isManaged() && part.isInstalled() && part.wasPaid(), "ownership and paid state survive reload");
        check(!part.removedByPlayer(null, null, true) && !part.canEntityDestroy(null) && part.getBlockHardness() < 0,
                "world and player protection survives without a loaded manager");
        check(!part.prepareToMove() && part.getDrops(0, false).isEmpty(), "managed part cannot be moved or drop items directly");

        managed.setBoolean("pending", true);
        part.readFromNBT2(tag);
        check(part.isManaged() && !part.isInstalled() && !part.wasPaid(), "partial installations cannot refund materials");

        NBTTagCompound saved = new NBTTagCompound();
        part.writeToNBT2(saved);
        NBTTagCompound savedOwner = saved.getCompoundTag("ktfru.managedPart");
        check(savedOwner.getLong("least") == 456 && savedOwner.getInteger("z") == 60
                && savedOwner.getBoolean("pending"), "ownership record round trips");
    }

    private static void managerSettingsSurviveReload() {
        NBTTagCompound state = new NBTTagCompound();
        state.setLong("most", 5);
        state.setLong("least", 6);
        state.setString("controller", "reg/42");
        state.setByte("facing", (byte) 4);
        NBTTagCompound settings = new NBTTagCompound();
        settings.setInteger("E", 3);
        state.setTag("layers", settings);
        NBTTagList parts = new NBTTagList();
        NBTTagCompound port = new NBTTagCompound();
        port.setInteger("x", -15);
        port.setInteger("symbol", 'P');
        port.setString("registry", "parts");
        port.setShort("id", (short) 31127);
        port.setInteger("usage", 4);
        port.setInteger("design", 2);
        parts.appendTag(port);
        state.setTag("parts", parts);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setTag("ktfru.managedStructure", state);

        ManagedStructureManager manager = new ManagedStructureManager();
        manager.readFromNBT2(tag);
        check(manager.hasStructure() && manager.repeats('E') == 3 && manager.repeats('F') == 1, "saved repeat settings");
        check(!manager.removedByPlayer(null, null, true), "manager stays protected with no main block");
        NBTTagCompound written = new NBTTagCompound();
        manager.writeToNBT2(written);
        NBTTagCompound persisted = written.getCompoundTag("ktfru.managedStructure");
        NBTTagCompound savedPort = persisted.getTagList("parts", 10).getCompoundTagAt(0);
        check(savedPort.getInteger("x") == -15 && savedPort.getShort("id") == 31127
                && savedPort.getInteger("symbol") == 'P' && persisted.getByte("facing") == 4
                && savedPort.getInteger("usage") == 4 && savedPort.getInteger("design") == 2,
                "port choice, role and facing round trip without resolving the part world");
    }

    private static void largeManifestSurvivesReload() throws IOException {
        NBTTagList legacyParts = new NBTTagList();
        for (int i = 0; i < ManagedStructureLayout.MAX_CELLS; i++) {
            NBTTagCompound part = new NBTTagCompound();
            part.setInteger("x", i % 500 - 250);
            part.setInteger("y", i / 500);
            part.setInteger("z", -3);
            part.setInteger("symbol", i % 2 == 0 ? 'P' : 'W');
            part.setString("registry", i % 2 == 0 ? "ports" : "casing");
            part.setShort("id", (short) (31125 + i % 3));
            if (i % 2 == 0) {
                part.setInteger("usage", 4);
                part.setInteger("design", 7);
            }
            legacyParts.appendTag(part);
        }
        NBTTagCompound legacy = new NBTTagCompound();
        NBTTagCompound state = new NBTTagCompound();
        state.setTag("parts", legacyParts);
        legacy.setTag("ktfru.managedStructure", state);

        ManagedStructureManager manager = new ManagedStructureManager();
        manager.readFromNBT2(legacy);
        NBTTagCompound packed = new NBTTagCompound();
        manager.writeToNBT2(packed);
        NBTTagCompound reloaded = CompressedStreamTools.readCompressed(
                new ByteArrayInputStream(CompressedStreamTools.compress(packed)));
        manager.readFromNBT2(reloaded);
        NBTTagCompound savedAgain = new NBTTagCompound();
        manager.writeToNBT2(savedAgain);
        check(packed.getCompoundTag("ktfru.managedStructure").hasKey("packedParts", 11)
                && packed.equals(savedAgain), "100,000 manifest entries survive packed NBT serialization");
    }

    private static void legacyJobBecomesMachineJob() {
        NBTTagCompound job = new NBTTagCompound();
        job.setLong("playerMost", 123);
        job.setLong("playerLeast", 456);
        job.setBoolean("stock", false);
        job.setBoolean("dismantle", true);
        job.setInteger("returned", 32);
        NBTTagCompound layers = new NBTTagCompound();
        layers.setInteger("E", 2);
        job.setTag("layers", layers);
        NBTTagCompound state = new NBTTagCompound();
        state.setTag("job", job);
        NBTTagCompound saved = new NBTTagCompound();
        saved.setTag("ktfru.managedStructure", state);

        ManagedStructureManager manager = new ManagedStructureManager();
        manager.readFromNBT2(saved);
        check(manager.hasJob() && manager.jobResult().status == ManagedStructureManager.Status.QUEUED,
                "a legacy player-inventory job resumes as a machine job");
        NBTTagCompound updated = new NBTTagCompound();
        manager.writeToNBT2(updated);
        NBTTagCompound pending = updated.getCompoundTag("ktfru.managedStructure").getCompoundTag("job");
        check(!pending.hasKey("playerMost") && !pending.hasKey("playerLeast") && !pending.hasKey("stock"),
                "the pending job no longer stores a player or inventory mode");
        check(pending.getBoolean("dismantle") && pending.getInteger("returned") == 32
                && pending.getCompoundTag("layers").getInteger("E") == 2, "legacy work state survives migration");
    }

    private static void stockSurvivesUnbuiltManagerReload() {
        ManagedStructureManager manager = new ManagedStructureManager();
        ItemStack stored = new ItemStack(Items.iron_ingot, 12);
        stored.setStackDisplayName("Test inventory data");
        manager.stock().setInventorySlotContents(8, stored);
        NBTTagCompound saved = new NBTTagCompound();
        manager.writeToNBT2(saved);
        ManagedStructureManager restored = new ManagedStructureManager();
        restored.readFromNBT2(saved);
        check(!restored.hasStructure() && restored.stock().getSizeInventory() == 27
                && ItemStack.areItemStacksEqual(stored, restored.stock().getStackInSlot(8)), "unbuilt manager stock survives save and load");
        restored.readFromNBT2(new NBTTagCompound());
        check(restored.stock().getStackInSlot(8) == null, "old manager saves load with empty stock");
    }

    private static List<String> visit(LayerStructure structure, byte facing, char layer, int repeats) {
        List<String> cells = new ArrayList<>();
        structure.visitLayout(context(facing), Collections.singletonMap(layer, repeats), (symbol, predicate, x, y, z) ->
                cells.add(cell(symbol, x, y, z)));
        return cells;
    }

    private static StructureContext context(byte facing) {
        return new StructureContext(null, StructureContext.StringBaseMode.CHECK, null, 10, 20, 30, facing);
    }

    private static String mapped(char symbol, byte facing, int x, int y, int z) {
        int[] pos = StructureContext.convertCoord(facing, 10, 20, 30, x, y, z);
        return cell(symbol, pos[0], pos[1], pos[2]);
    }

    private static String cell(char symbol, int x, int y, int z) {return symbol + ":" + x + "," + y + "," + z;}

    private static void expectInvalid(Runnable action) {
        try {
            action.run();
            throw new AssertionError("invalid layer request was accepted");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }

    private static final class VisitOnly implements IStructurePredicate {
        @Override public void preCheck(StructureContext ctx, char symbol) {throw new AssertionError("legacy hook");}
        @Override public boolean check(StructureContext ctx, int x, int y, int z) {throw new AssertionError("world read");}
        @Override public boolean project(StructureContext ctx, int x, int y, int z) {throw new AssertionError("projection");}
        @Override public boolean set(StructureContext ctx, int x, int y, int z) {throw new AssertionError("placement");}
        @Override public boolean reset(StructureContext ctx, int x, int y, int z) {throw new AssertionError("removal");}
    }
}
