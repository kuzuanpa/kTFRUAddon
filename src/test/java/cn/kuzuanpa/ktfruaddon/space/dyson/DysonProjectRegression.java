package cn.kuzuanpa.ktfruaddon.space.dyson;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import zmaster587.advancedRocketry.api.dimension.solar.StellarBody;
import zmaster587.advancedRocketry.api.stations.DysonCloud;
import zmaster587.advancedRocketry.api.stations.DysonSphere;

import java.io.IOException;
import java.util.UUID;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.Operation.*;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.Result.*;

public final class DysonProjectRegression {
    public static void main(String[] args) throws IOException {
        checkAllSizes();
        checkMigration();
        checkStellarSnapshot();
        checkProjectEdits();
        System.out.println("Dyson project regressions passed");
    }

    private static void checkAllSizes() throws IOException {
        for (byte size = 0; size < 5; size++) {
            DysonSphere sphere = new DysonSphere(size);
            int width = DysonSphere.lengthXFromSize[size], height = DysonSphere.lengthYFromSize[size];
            for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
                check(DysonSphere.gridIndex(size, x, y) == y * width + x, "Row stride differs from the button stride");
                int min = DysonSphere.getMinimumDysonSphereNodeLevel(size, x, y);
                if (min > 0) sphere.updateNode(x, y, min + x % (7 - min), x % 6, 128 + y * width + x);
            }
            NBTTagCompound disk = serialize(sphere.writeToNBT());
            DysonSphere loaded = new DysonSphere().readFromNBT(disk);
            check(loaded != null && loaded.size == size, "Sphere size " + size + " did not load");
            for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
                check(loaded.getNodeLevel(x, y) == sphere.getNodeLevel(x, y), "Wrong level");
                check(loaded.getNodeType(x, y) == sphere.getNodeType(x, y), "Wrong type");
                check(loaded.getNodeBuildingProgress(x, y) == sphere.getNodeBuildingProgress(x, y), "Progress was truncated or aliased");
            }
        }
    }

    private static void checkMigration() {
        NBTTagCompound legacy = new NBTTagCompound();
        byte[] levels = new byte[128], types = new byte[128];
        int[] progress = new int[128];
        legacy.setInteger("size", 0);
        int collision = 3 * 8 + 8;
        check(collision == 4 * 8, "Fixture must be a legacy collision");
        levels[collision] = 5;
        types[collision] = 3;
        progress[collision] = 420;
        levels[5 * 8] = 6; // Last written at (0,5), an invalid grid cell.
        types[5 * 8] = 1;
        levels[4 * 8 + 2] = 1; // Below the minimum.
        types[4 * 8 + 2] = 2;
        levels[4 * 8 + 3] = 4;
        types[4 * 8 + 3] = 6; // Invalid type.
        legacy.setByteArray("nodesLevel", levels);
        legacy.setByteArray("nodesType", types);
        legacy.setIntArray("nodesBuildingProgress", progress);
        DysonSphere converted = new DysonSphere().readFromNBT(legacy);
        check(converted.getNodeLevel(8, 3) == 0, "An overwritten cell recovered stale data");
        check(converted.getNodeLevel(0, 4) == 5 && converted.getNodeType(0, 4) == 3, "Last valid writer was lost");
        check(converted.getNodeBuildingProgress(0, 4) == 0, "Legacy construction was trusted");
        check(converted.getNodeLevel(8, 4) == 0 && converted.getNodeLevel(2, 4) == 0 && converted.getNodeLevel(3, 4) == 0,
                "An invalid legacy blueprint was imported");
        check(DysonSphere.getNodeLongitude((byte) 0, 8, 3) == 180f
                && DysonSphere.getNodeLongitude((byte) 0, 0, 4) == 0f
                && DysonSphere.getNodeLongitude((byte) 0, 4, 0) == 0f, "Compact longitude does not match the selected coordinate");
    }

    private static void checkStellarSnapshot() throws IOException {
        StellarBody star = new StellarBody();
        star.setId(2);
        star.setName("Test Star");
        star.dysonSphere = new DysonSphere((byte) 0);
        NBTTagCompound legacyCloud = new NBTTagCompound();
        legacyCloud.setLong("count", 2048);
        legacyCloud.setShort("yaw", (short) 41);
        star.dysonCloud = new DysonCloud().readFromNBT(legacyCloud);
        check(star.dysonCloud.count == 0 && star.dysonCloud.yaw == 41, "Prototype sails were trusted or orientation was lost");
        star.dysonCloud.count = 900;
        star.dysonCloud.pitch = 17;
        NBTTagCompound data = new NBTTagCompound();
        star.writeToNBT(data);

        StellarBody viewer = new StellarBody();
        viewer.readFromNBT(serialize(data));
        check(viewer.dysonSphere != null && viewer.dysonCloud.count == 900 && viewer.dysonCloud.pitch == 17,
                "Stellar snapshot lost current fields");
        DysonCloud previous = viewer.dysonCloud;
        viewer.readFromNBT(serialize(data));
        check(viewer.dysonCloud != previous, "Cloud replacement reused stale render identity");
        data.removeTag("dysonSphere");
        data.removeTag("dysonCloud");
        viewer.readFromNBT(serialize(data));
        check(viewer.dysonSphere == null && viewer.dysonCloud == null, "An empty full snapshot retained old data");
    }

    private static void checkProjectEdits() throws IOException {
        DysonProjects projects = new DysonProjects("test");
        UUID owner = new UUID(0, 1), planner = new UUID(0, 2), observer = new UUID(0, 3);
        check(projects.edit(4, owner, false, 0, CREATE, 0, 0, 0, 0, false) == NO_RESEARCH, "Research gate bypass");
        check(projects.edit(4, owner, true, 0, CREATE, 0, 0, 1, 0, false) == INVALID, "Locked size accepted");
        check(projects.edit(4, owner, true, 0, CREATE, 0, 0, 0, 0, false) == OK, "Project creation failed");
        check(projects.edit(4, planner, true, 1, SET_NODE, 8, 3, 4, 2, false) == NO_PERMISSION, "Uninvited edit accepted");
        check(projects.grantPlanning(4, owner, planner, true), "Could not grant planning");
        check(projects.edit(4, planner, true, 1, SET_NODE, 8, 3, 4, 2, false) == STALE, "Old request accepted after grant");
        check(projects.edit(4, planner, true, 2, SET_NODE, 8, 3, 4, 2, false) == OK, "Planner edit denied");
        DysonSphere first = new DysonSphere().readFromNBT(projects.snapshot(4).getCompoundTag("sphere"));
        check(projects.edit(4, owner, true, 2, SET_NODE, 0, 4, 3, 1, false) == STALE, "Concurrent write did not require resync");
        check(projects.edit(4, owner, true, 3, SET_NODE, 0, 4, first.getNodeLevel(8, 3), first.getNodeType(8, 3), false) == OK,
                "Paste was rejected");
        check(projects.edit(4, planner, true, 4, SET_NODE, 8, 3, 6, 5, false) == OK, "Second blueprint update failed");
        check(projects.edit(9, observer, true, 0, CREATE, 0, 0, 0, 0, false) == OK, "Second star creation failed");

        DysonMonitorNetwork.Snapshot snapshot = new DysonMonitorNetwork.Snapshot(2, 7, 4, 5, true, false, OK, 0, true, projects.snapshot(4));
        ByteBuf wire = Unpooled.buffer();
        snapshot.toBytes(wire);
        DysonMonitorNetwork.Snapshot decoded = new DysonMonitorNetwork.Snapshot();
        decoded.fromBytes(wire);
        wire.release();
        DysonSphere second = new DysonSphere().readFromNBT(decoded.project.getCompoundTag("sphere"));
        check(decoded.session == 7 && decoded.revision == 5 && decoded.starId == 4, "Project snapshot lost session or star identity");
        check(second.getNodeLevel(8, 3) == 6 && second.getNodeType(8, 3) == 5, "Later edit missed the source coordinate");
        check(second.getNodeLevel(0, 4) == 4 && second.getNodeType(0, 4) == 2, "Paste target was aliased to source");
        check(!projects.snapshot(9).equals(projects.snapshot(4)), "Two stellar projects shared state");

        NBTTagCompound saved = new NBTTagCompound();
        projects.writeToNBT(saved);
        DysonProjects reloaded = new DysonProjects("test");
        reloaded.readFromNBT(serialize(saved));
        check(reloaded.revision(4) == 5 && reloaded.canPlan(4, planner) && !reloaded.canPlan(4, observer), "Revision or roles were lost");
        check(reloaded.edit(4, planner, true, 5, ARM_RETIRE, 0, 0, 0, 0, false) == NO_PERMISSION, "Planner could retire");
        check(reloaded.edit(4, owner, true, 5, RETIRE, 0, 0, 0, 0, false) == CONFIRM, "Retirement required no confirmation");
        check(reloaded.edit(4, owner, true, 5, RETIRE, 0, 0, 0, 0, true) == OK, "Confirmed retirement failed");
        check(reloaded.snapshot(4).hasNoTags() && reloaded.revision(4) == 6, "Retirement did not retain version history");

        NBTTagList list = saved.getTagList("projects", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound project = list.getCompoundTagAt(i);
            if (project.getInteger("star") != 4) continue;
            second.updateNode(8, 3, 6, 5, 712);
            project.setTag("sphere", second.writeToNBT());
        }
        reloaded.readFromNBT(serialize(saved));
        check(reloaded.edit(4, owner, true, 5, CLEAR_NODE, 8, 3, 0, 0, false) == HAS_CONSTRUCTION, "Construction was overwritten");
    }

    private static NBTTagCompound serialize(NBTTagCompound tag) throws IOException {
        return CompressedStreamTools.func_152457_a(CompressedStreamTools.compress(tag), net.minecraft.nbt.NBTSizeTracker.field_152451_a);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
