package cn.kuzuanpa.ktfruaddon.api.research;

import cn.kuzuanpa.ktfruaddon.api.research.task.ComputeTask;
import cn.kuzuanpa.ktfruaddon.api.research.task.ItemConsumeTaskSimple;
import cn.kuzuanpa.ktfruaddon.api.research.task.minigame.MiniGameCurrentControlTask;
import cn.kuzuanpa.ktfruaddon.api.research.task.minigame.MiniGameFillTask;
import cn.kuzuanpa.ktfruaddon.api.research.task.minigame.MiniGameIdentifyTask;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputePower;
import gregapi.util.UT;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTSizeTracker;

import java.io.IOException;

public final class ResearchProgressRegression {
    // A world-free template with both historical task orders and every compute/minigame pair.
    private static class Tree extends ResearchTree {
        @Override public void init() {}

        @Override public boolean applyTemplate(byte id) {
            new ResearchProject(this, "early", "", 14)
                    .addTask(new MiniGameFillTask(16))
                    .addTask(new ComputeTask(ComputePower.Normal, 512)).isUnlocked = true;
            new ResearchProject(this, "mixed", "", 67)
                    .addTask(new ComputeTask(ComputePower.Normal, 1L << 42))
                    .addTask(new ComputeTask(ComputePower.Biology, 65536))
                    .addTask(new ComputeTask(ComputePower.Quantum, 1L << 33))
                    .addTask(new ComputeTask(ComputePower.Spacetime, 1L << 34))
                    .addTask(new MiniGameFillTask(8192))
                    .addTask(new MiniGameIdentifyTask(8192))
                    .addTask(new MiniGameCurrentControlTask(8192)).isUnlocked = true;
            return true;
        }
    }

    public static void main(String[] args) throws IOException {
        Tree server = new Tree();
        server.applyTemplate((byte) 0);
        ResearchProject mixed = server.allResearch.get("mixed");
        server.setCurrentProject(mixed);
        long[] values = {1L << 35, 32767, 32768, 1L << 32, 127, 128, 5};
        for (int i = 0; i < values.length; i++) mixed.tasks.get(i).setProgress(values[i]);

        Tree loaded = roundTrip(server);
        check(loaded.getCurrentProject(), values);
        Tree client = new Tree();
        client.loadFromArray(loaded.saveToArray());
        check(client.getCurrentProject(), values);
        loaded.getCurrentProject().tasks.get(4).setProgress(0);
        values[4] = 0;
        client.loadFromArray(loaded.saveToArray());
        check(client.getCurrentProject(), values);
        check(roundTrip(loaded).getCurrentProject(), values);
        ResearchTree.allTreeUUIDsClient.remove(client.uuid);

        NBTTagCompound legacy = new NBTTagCompound();
        NBTTagCompound early = new NBTTagCompound();
        early.setShort("0", (short) 512); // Normal was written after fill, not before it.
        legacy.setTag("early", early);
        NBTTagCompound late = new NBTTagCompound();
        late.setByte("0", (byte) 9);
        late.setShort("1", (short) 200);
        late.setLong("2", 1L << 32);
        UT.NBT.setNumber(late, "2", 0); // Last writer (current control) erased Quantum.
        late.setLong("3", 1L << 33);
        legacy.setTag("mixed", late);
        Tree migrated = new Tree();
        migrated.load(legacy);
        check(migrated.allResearch.get("early"), 0, 512);
        check(migrated.allResearch.get("mixed"), 0, 0, 0, 1L << 33, 9, 200, 0);
        late.setShort("2", (short) 1024);
        legacy.setBoolean("early.c", true);
        migrated = new Tree();
        migrated.load(legacy);
        Tree resaved = roundTrip(migrated);
        if (!resaved.allResearch.get("early").isCompleted) throw new AssertionError("Lost completed project");
        check(resaved.allResearch.get("mixed"), 0, 0, 0, 1L << 33, 9, 200, 1024);
        appendedRecord();
        System.out.println("Research progress regressions passed");
    }

    private static void appendedRecord() {
        Tree old = new Tree();
        old.applyTemplate((byte) 0);
        old.allResearch.get("mixed").onCompleted();
        ResearchProject pending = old.allResearch.get("early");
        pending.tasks.get(0).setProgress(16);
        pending.tasks.get(1).setProgress(384);

        Item records = new Item();
        Tree upgraded = new Tree() {
            @Override public boolean applyTemplate(byte id) {
                super.applyTemplate(id);
                for (ResearchProject project : allResearch.values()) {
                    project.addTask(new ItemConsumeTaskSimple(new ItemStack(records, 1, 1042)) {
                        // This world-free fixture has no Forge registry or GT metadata accessor.
                        @Override public String getIdentifier() {return "record.1042";}
                    });
                }
                return true;
            }
        };
        upgraded.load(old.save());
        if (!upgraded.allResearch.get("mixed").isCompleted) throw new AssertionError("Record relocked a completed project");
        pending = upgraded.allResearch.get("early");
        check(pending, 16, 384, 0);
        pending.tasks.get(1).setProgress(512);
        pending.tryPromoteResearchProgress(ItemConsumeTaskSimple.class, new ItemStack(records, 1, 1043), false);
        check(pending, 16, 512, 0);
        long used = pending.tryPromoteResearchProgress(ItemConsumeTaskSimple.class, new ItemStack(records, 4, 1042), false);
        if (used != 1 || !pending.isCompleted) throw new AssertionError("Expected exactly one matching record");
    }

    private static Tree roundTrip(Tree source) throws IOException {
        Tree target = new Tree();
        target.load(CompressedStreamTools.func_152457_a(CompressedStreamTools.compress(source.save()), NBTSizeTracker.field_152451_a));
        return target;
    }

    private static void check(ResearchProject project, long... expected) {
        if (project == null || project.isCompleted || project.tasks.size() != expected.length)
            throw new AssertionError("Missing or incorrectly completed project");
        for (int i = 0; i < expected.length; i++) {
            long actual = project.tasks.get(i).getProgress();
            if (actual != expected[i]) throw new AssertionError(project.getId() + " task " + i + ": " + actual + " != " + expected[i]);
        }
    }
}
