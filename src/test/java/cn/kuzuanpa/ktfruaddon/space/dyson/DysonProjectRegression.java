package cn.kuzuanpa.ktfruaddon.space.dyson;

import cn.kuzuanpa.ktfruaddon.ForgeRegression;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.IChunkProvider;
import zmaster587.advancedRocketry.api.dimension.solar.StellarBody;
import zmaster587.advancedRocketry.api.stations.DysonCloud;
import zmaster587.advancedRocketry.api.stations.DysonSphere;
import zmaster587.advancedRocketry.api.stations.DysonSphereGeometry;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.FIRST_SIZE;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.Operation.*;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.Result.*;

public final class DysonProjectRegression {
    private static final int FIRST_WIDTH = DysonSphere.lengthXFromSize[FIRST_SIZE];

    private static DysonConstruction firstConstruction() {return new DysonConstruction(new DysonSphere(FIRST_SIZE));}

    public static void main(String[] args) throws Exception {
        ForgeRegression.launch(DysonProjectRegression.class);
    }

    public static void run() throws IOException {
        checkAllSizes();
        checkMigration();
        checkStellarSnapshot();
        checkProjectEdits();
        checkSizedProjects();
        checkFullShellPower();
        checkFlightRecovery();
        checkParallelSailArrivals();
        checkIndependentCloud();
        checkFlightPermissionsAndSurvey();
        checkOrbitalConstructionCargo();
        checkAssemblyOrder();
        checkStellarLayoutAndCollection();
        checkRandomAbsorption();
        checkSchematicNodes();
        checkExpandedNodes();
        checkIndoorNodes();
        checkArmoredNodeJoints();
        checkOperationsPower();
        checkIntegratedThermalControl();
        checkOperationsPersistence();
        checkResidenceAndFieldNodes();
        checkFieldPower();
        checkAbsorbedSailSnapshots();
        checkConsoleOverview();
        checkRepairQueue();
        checkNodeRetirement();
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
        for (int invalid : new int[]{-1, 5, 256}) {
            check(projects.edit(4, owner, true, 0, CREATE, 0, 0, invalid, 0, false) == INVALID, "Invalid size accepted");
        }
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
        reloaded.construction(4).layout = new DysonLayout(7, 0, 128, 0, 0);
        check(reloaded.edit(4, owner, true, 5, RETIRE, 0, 0, 0, 0, true) == OK, "Confirmed retirement failed");
        check(reloaded.snapshot(4).hasNoTags() && reloaded.revision(4) == 6, "Retirement did not retain version history");
        reloaded = reload(reloaded);
        check(reloaded.edit(4, owner, true, 6, CREATE, 0, 0, 4, 0, false) == OK && reloaded.construction(4).width == 48,
                "Recreating an empty blueprint retained the previous grid");
        check(reloaded.construction(4).layout.dimension == 7, "Replanning orphaned the stellar dimension");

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

    private static void checkSizedProjects() throws IOException {
        UUID owner = UUID.randomUUID();
        DysonProjects projects = new DysonProjects("sizes");
        for (byte size = 0; size < 5; size++) {
            int star = size + 1, width = DysonSphere.lengthXFromSize[size], x = width - 1, y = DysonSphere.lengthYFromSize[size] / 2;
            int level = size == 0 ? 2 : 1, index = y * width + x;
            check(projects.edit(star, owner, true, 0, CREATE, 0, 0, size, 0, false) == OK, "Could not create size " + size);
            check(projects.edit(star, owner, true, 1, CREATE, 0, 0, 0, 0, false) == INVALID, "Existing blueprint was resized");
            check(projects.edit(star, owner, true, 1, SET_NODE, x, y, level - 1, 5, false) == INVALID
                    && projects.edit(star, owner, true, 1, SET_NODE, width / 2, 0, 3, 0, false) == INVALID
                    && projects.edit(star, owner, true, 1, SET_NODE, width, y, 6, 0, false) == INVALID,
                    "Invalid coordinate or level accepted for size " + size);
            check(projects.edit(star, owner, true, 1, SET_NODE, x, y, level, 5, false) == OK, "Valid equator node rejected");
            DysonConstruction construction = projects.construction(star);
            NBTTagCompound status = new NBTTagCompound();
            projects.writeAssemblyStatus(star, owner, status);
            check(construction.nextNode() == index && projects.assemblyRequirement(star) == DysonResearch.RESIDENCE
                    && status.getInteger("x") == x && status.getInteger("y") == y && status.getInteger("nextCost") == 310 * level,
                    "Wrong next blueprint, research or price at the far edge of size " + size);
            check(projects.edit(star, owner, true, 2, SET_NODE, 0, y, level, 1, false) == OK, "Could not plan a seam relay");
            check(DysonConnections.next(construction.sphere, index, 1, 0) == y * width
                    && DysonLightBudget.adjacent(size, index, y * width), "Seam link or relay crossed the wrong row");
            construction.layout = new DysonLayout(100 + star, 0, 128, 0, 1, DysonLayout.EXPANDED_SPACING);
            online(construction, y * width, level, 1);
            DysonConstruction.Node node = online(construction, index, level, 5);
            node.fieldEU = 100;
            double light = construction.lightPerLevel * level;
            near(projects.takeLight(star, 0, 1e9), 2 * light * .995, "Seam relay used the wrong light budget");
            UUID tree = UUID.randomUUID();
            projects.setTelemetryTarget(tree, star);
            near(projects.fieldReport(tree).getTagList("dysonFieldData", 10).getCompoundTagAt(0).getDouble("coreLU"),
                    light, "Field report lost the core's rated light");
        }
        NBTTagCompound data = new NBTTagCompound();
        projects.writeToNBT(data);
        DysonProjects loaded = new DysonProjects("sizes");
        loaded.readFromNBT(serialize(data));
        for (byte size = 0; size < 5; size++) {
            int star = size + 1, x = DysonSphere.lengthXFromSize[size] - 1, y = DysonSphere.lengthYFromSize[size] / 2;
            DysonConstruction construction = loaded.construction(star);
            DysonConstruction.Node node = construction.node(x, y);
            check(construction.sphere.size == size && node != null && node.type == 5 && construction.node(x + 1, y - 1) == null,
                    "Restored coordinates aliased another row");
            ChunkCoordinates pad = construction.landing(node);
            check(construction.nodeAt(pad.posX, pad.posZ) == node && pad.posZ == x * DysonLayout.EXPANDED_SPACING,
                    "Landing and protection used another sphere's grid");
            NBTTagCompound view = loaded.constructionView(star).getTagList("nodes", 10).getCompoundTagAt(1);
            check(view.getInteger("index") == node.index && view.getInteger("x") == x && view.getInteger("y") == y,
                    "Docking station cannot select a wide grid node");
            near(view.getDouble("productionLU"), construction.coreLight(node), "Incorrect restored output");
            check(loaded.toggleNode(star, x, y, owner) == OK && !node.running, "Wide grid node could not pause");
            near(loaded.snapshot(star).getDouble("totalLight"), construction.coreLight(node), "Stopped node still generated light");
        }
    }

    private static void checkFullShellPower() {
        int[] counts = {100, 228, 388, 620, 938};
        for (byte size = 0; size < counts.length; size++) {
            DysonProjects projects = new DysonProjects("full", () -> 0);
            check(projects.edit(1, UUID.randomUUID(), true, 0, CREATE, 0, 0, size, 0, false) == OK, "Missing sphere");
            DysonConstruction construction = projects.construction(1);
            DysonSphere sphere = construction.sphere;
            for (int y = 0; y < construction.height; y++) for (int x = 0; x < construction.width; x++) {
                if (DysonSphere.getMinimumDysonSphereNodeLevel(size, x, y) < 1) continue;
                int index = DysonSphere.gridIndex(size, x, y);
                sphere.updateNode(x, y, 4, index % 6, DysonSphere.eachNodeRequiredPart[size]);
                online(construction, index, 4, index % 6);
            }
            check(construction.nodes.size() == counts[size] && construction.nextNode() == -1, "Missing valid node");
            near(projects.snapshot(1).getDouble("totalLight"), 4 * 409600, "Equal-level shells differed in base light");
            DysonOrbit orbit = projects.flights(1).orbit;
            int capacity = counts[size] * 4 * 512;
            orbit.resolve(capacity + 64, capacity + 64, 0, 0, 0);
            construction.absorbSails(orbit, 0);
            near(construction.absorbedSails(), capacity, "Full shell did not stop at its sail capacity");
            near(orbit.active(0), 64, "Excess sails disappeared from the free cloud");

            double unit = 4096.0 * 100 / counts[size];
            NBTTagCompound snapshot = projects.snapshot(1);
            for (int index : construction.nodes.keySet()) {
                near(DysonSphereGeometry.fillFraction(sphere, index % construction.width, index / construction.width), 1,
                        "A full shell left a hole in the rendered panels");
            }
            near(snapshot.getDouble("totalLight"), 4 * 409600 + (100 * 4 * 512 + 64) * 16, "Full shells differed in total light");
            NBTTagList types = snapshot.getTagList("nodeTypes", 10);
            check(types.tagCount() == 6 && java.util.Arrays.equals(types.getCompoundTagAt(0).getIntArray("structureCosts"),
                    new int[]{310, 620, 1240, 1860, 2480, 3100}), "Size changed the structural cargo price");
            for (int type = 0; type < 6; type++) {
                NBTTagCompound spec = types.getCompoundTagAt(type);
                near(spec.getDouble("lightPerLevel"), unit, "Blueprint did not show actual size-specific production");
                near(spec.getDouble("lightPerSail"), 16.0 * 100 / counts[size], "Absorbed sail light did not scale with node density");
                near(spec.getDouble("coolingPerLevel"), type == 3 ? 16448 : 4160, "Cooling scaled with sphere size");
            }
            near(types.getCompoundTagAt(1).getDouble("relayPerLevel"), 16384, "Relay capacity scaled with size");
            DysonLightBudget budget = new DysonLightBudget();
            double local = 0;
            for (int index : construction.nodes.keySet()) local += budget.local(0, 0, orbit, construction, index, 1e9, true);
            near(local, snapshot.getDouble("totalLight") - 64 * 16, "Local generation disagreed with the console");
            near(rawDirect(budget, orbit, construction, 0, 1e9), 64 * 16, "Free sail light was scaled or already spent");

            // Varied telemetry compresses much less than an idle shell full of identical cores.
            Random readings = new Random(42);
            for (DysonConstruction.Node node : construction.nodes.values()) {
                node.thermal.addHeat(readings.nextDouble() * 2000000, node.level);
                node.absorbedSails = readings.nextDouble() * 2048;
            }
            snapshot = projects.snapshot(1);
            ByteBuf wire = Unpooled.buffer();
            new DysonMonitorNetwork.Snapshot(1, 1, 1, 1, true, false, OK, 0, false, snapshot).toBytes(wire);
            int bytes = wire.readableBytes();
            DysonMonitorNetwork.Snapshot decoded = new DysonMonitorNetwork.Snapshot();
            decoded.fromBytes(wire);
            wire.release();
            check(snapshot.equals(decoded.project) && decoded.project.getTagList("nodes", 10).tagCount() == counts[size],
                    "Full size " + size + " console snapshot did not survive sync (" + bytes + " bytes)");
        }
    }

    private static void checkFlightRecovery() throws IOException {
        UUID station = UUID.randomUUID(), operator = UUID.randomUUID(), research = UUID.randomUUID();
        DysonFlights ledger = new DysonFlights();
        DysonFlights.Handoff batch = new DysonFlights.Handoff(UUID.randomUUID(), station, operator, research, 0,
                DysonFlights.SAIL, 4, 4, 0, 5, 80, 5, 220);
        ledger.startHandoff(batch);
        ledger = reloadFlights(ledger);
        check(ledger.handoffs.get(station).id.equals(batch.id), "The unfinished inventory transfer was dropped");
        ledger.clearHandoff(ledger.handoffs.get(station));
        DysonFlights.Flight flight = ledger.reserve(batch, 0);
        ledger = reloadFlights(ledger);
        flight = ledger.get(flight.id);
        check(ledger.preparing(station) == flight && ledger.cancel(flight, 20), "Pending cancellation failed after restart");
        DysonFlights.Handoff payload = ledger.output(station, operator, 0, 5, 80, 5);
        check(payload.cargo == DysonFlights.SAIL && payload.count == 4, "Pending cancellation lost its cargo");
        ledger.startHandoff(payload);
        ledger = reloadFlights(ledger);
        check(ledger.output(station, operator, 0, 5, 80, 5) == null, "An unresolved output custody transfer was offered twice");
        payload = ledger.handoffs.get(station);
        ledger.collect(payload);
        ledger.clearHandoff(payload);
        DysonFlights.Handoff propellant = ledger.output(station, operator, 0, 5, 80, 5);
        check(propellant.cargo == DysonFlights.FUEL && propellant.count == 4, "Pending cancellation spent propellant");
        ledger.collect(propellant);

        long id = ledger.reserve(batch, 0).id;
        check(ledger.launch(station, id, 200) && !ledger.launch(station, id, 200), "Launch retry was not idempotent");
        ledger = reloadFlights(ledger);
        check(ledger.settle(id, 419, 419, true).state() == DysonFlights.State.IN_FLIGHT, "Delivery beat scheduled arrival");
        check(ledger.settle(id, 420, 420, true).state() == DysonFlights.State.DELIVERED, "Restart lost a flight");
        check(ledger.settle(id, 420, 420, true) == ledger.get(id) && ledger.orbit.active(420) == 128, "Duplicate receipt deployed cargo twice");

        long returning = ledger.reserve(batch, 0).id;
        check(ledger.launch(station, returning, 450) && ledger.cancel(ledger.get(returning), 480), "In-flight return request failed");
        ledger = reloadFlights(ledger);
        check(ledger.settle(returning, 510, 510, true).state() == DysonFlights.State.RETURNED, "Return did not finish after restart");
        DysonFlights.Handoff refund = ledger.output(station, operator, 0, 5, 80, 5);
        check(refund.cargo == DysonFlights.SAIL && refund.count == 4, "Return lost cargo");
        ledger.collect(refund);
        check(ledger.output(station, operator, 0, 5, 80, 5) == null, "In-flight return refunded spent propellant");

        DysonFlights.Handoff probe = new DysonFlights.Handoff(UUID.randomUUID(), station, operator, research, 0,
                DysonFlights.PROBE, 1, 1, 0, 5, 80, 5, 220);
        long probeId = ledger.reserve(probe, 510).id;
        check(ledger.launch(station, probeId, 510), "Probe launch failed");
        ledger.settle(probeId, 730, 730, true);
        ledger = reloadFlights(ledger);
        DysonFlights.Handoff telemetry = ledger.output(UUID.randomUUID(), UUID.randomUUID(), 0, 5, 80, 5);
        check(telemetry != null && telemetry.cargo == DysonFlights.TELEMETRY && telemetry.flightId == probeId,
                "Saved telemetry was unavailable without the original station or research network");
        ledger.collect(telemetry);
        check(reloadFlights(ledger).get(probeId).matchesTelemetry(telemetry.id), "Telemetry lost its receipt after reload");
    }

    private static DysonFlights reloadFlights(DysonFlights original) throws IOException {
        DysonFlights restored = new DysonFlights();
        restored.load(serialize(original.save()));
        return restored;
    }

    private static void checkParallelSailArrivals() throws IOException {
        DysonProjects projects = new DysonProjects("test", () -> 1020);
        UUID owner = UUID.randomUUID(), station = UUID.randomUUID();
        int star = 4;
        check(projects.bind(star, owner, 0) == OK && projects.bind(9, owner, 0) == OK, "Stars could not be bound");
        DysonFlights flights = projects.flights(star);
        DysonFlights.Handoff batch = new DysonFlights.Handoff(UUID.randomUUID(), station, owner, owner, 0,
                DysonFlights.SAIL, 4, 4, 0, 5, 80, 5, 1000);
        long[] ids = new long[4];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = flights.reserve(batch, 0).id;
            check(flights.launch(station, ids[i], 20 + i * 200), "A flight was blocked by an earlier departure");
        }
        NBTTagCompound saved = new NBTTagCompound();
        projects.writeToNBT(saved);
        NBTTagList entries = saved.getTagList("projects", 10);
        for (int i = 0; i < entries.tagCount(); i++) {
            NBTTagCompound entry = entries.getCompoundTagAt(i);
            if (entry.getInteger("star") != star) continue;
            NBTTagList orders = entry.getCompoundTag("flights").getTagList("orders", 10);
            orders.getCompoundTagAt(0).setInteger("sector", -1);
            orders.getCompoundTagAt(1).setInteger("sector", 64);
        }
        saved.setLong("clock", 1020);
        projects.readFromNBT(serialize(saved));
        flights = projects.flights(star);
        check(flights.inTransit() == 4 && projects.activeSails(star) == 0, "Solar sails appeared before their flight arrived");
        check(flights.tick(1020, 1020, true, 64) == 63 && flights.orbit.publish(1020), "Arrival did not refresh the stellar cloud");
        DysonCloud cloud = new DysonCloud().readFromNBT(projects.snapshot(star).getCompoundTag("cloud"));
        check(cloud.count == 128 && !projects.snapshot(9).hasKey("cloud"), "The first batch did not appear around its own star");
        check(flights.tick(1620, 1620, true, 64) == 61 && flights.tick(1620, 1620, true, 64) == 64, "Remaining arrivals were lost or repeated");
        check(flights.inTransit() == 0 && flights.deployedSails() == 512, "Parallel flights did not settle exactly once");
        for (long id : ids) check(projects.receipt(star, id) != null, "A solar sail flight did not deliver");
    }

    private static void checkIndependentCloud() throws IOException {
        DysonOrbit coast = new DysonOrbit();
        coast.launch(1000, 400);
        coast.resolve(1000, 1000, 600, 740, DysonOrbit.DEFAULT_SECTOR);
        DysonLightBudget coastBudget = new DysonLightBudget();
        check(Math.abs(coast.active(600 + (long) DysonOrbit.LIFETIME) - 1000 / Math.E) < 1e-8, "Delayed settlement changed the batch's age");
        double first = rawDirect(coastBudget, coast, null, 740, 6000);
        double second = rawDirect(coastBudget, coast, null, 740, 6000);
        check(first == 6000 && first + second == DysonOrbit.DIRECT_CAPACITY, "Receivers spent the same light budget twice");
        check(rawDirect(coastBudget, coast, null, 740, 1) == 0 && rawDirect(coastBudget, coast, null, 741, 1) == 1, "Beam budget did not reset by tick");

        check(DysonOrbit.LIFETIME == 6 * 60 * 60 * 1000, "Free sail mean lifetime is not six real hours");
        DysonOrbit steady = new DysonOrbit();
        long interval = (long) DysonOrbit.LIFETIME / 80;
        long lastArrival = 800 * interval;
        for (long now = interval; now <= lastArrival; now += interval) {
            steady.launch(128, now);
            steady.resolve(128, 128, now, now);
        }
        double expected = 128.0 / interval * DysonOrbit.LIFETIME;
        near(steady.active(lastArrival), 128 * (1 - Math.exp(-10)) / (1 - Math.exp(-interval / DysonOrbit.LIFETIME)),
                "Successive arrivals did not preserve the age of earlier sails");
        check(Math.abs(steady.active(lastArrival + interval / 2) - expected) < expected * 0.02,
                "Sustained replenishment disagrees with F × lifetime");
        DysonOrbit restored = new DysonOrbit();
        restored.load(serialize(steady.save()));
        near(restored.active(lastArrival + interval), steady.active(lastArrival + interval), "Reload changed fractional sail inventory");
        NBTTagCompound summary = new NBTTagCompound();
        restored.summarize(summary, lastArrival + interval, lastArrival + interval, 0);
        check(summary.getDouble("rate") < 128 * 20.0 / interval && summary.getDouble("success") == 1,
                "Launch statistics did not account for time since the last launch");
    }

    private static void checkFlightPermissionsAndSurvey() throws IOException {
        UUID owner = UUID.randomUUID(), launcher = UUID.randomUUID(), observer = UUID.randomUUID();
        DysonProjects projects = new DysonProjects("test");
        check(projects.bind(1, owner, 0) == OK && !projects.canLaunch(1, observer), "A read-only player could launch");
        check(projects.grantLaunch(1, owner, launcher, true) && projects.canLaunch(1, launcher) && !projects.canPlan(1, launcher),
                "Flight and blueprint permissions were not independent");
        NBTTagCompound disk = new NBTTagCompound();
        projects.writeToNBT(disk);
        DysonProjects restored = new DysonProjects("test");
        restored.readFromNBT(serialize(disk));
        check(restored.canLaunch(1, launcher) && restored.grantLaunch(1, owner, launcher, false) && !restored.canLaunch(1, launcher),
                "Launch permission did not persist or could not be revoked");

        DysonFlights ledger = restored.flights(1);
        UUID research = UUID.randomUUID(), station = UUID.randomUUID();
        ledger.orbit.launch(128, 200);
        ledger.orbit.resolve(128, 128, 300, 300);
        check(!ledger.recordSurvey(research, 301, 301, 0, 100, 0), "A receiver with no usable output recorded field measurements");
        check(ledger.recordSurvey(research, 301, 301, 0, 100, 80), "Field measurements were not registered");
        DysonFlights.Handoff sample = ledger.output(station, observer, 0, 1, 64, 1);
        check(sample != null && sample.cargo == DysonFlights.SURVEY && research.equals(sample.research),
                "A saved survey could not be collected without the originating research network");
        ledger.startHandoff(sample);
        ledger = reloadFlights(ledger);
        check(ledger.output(station, owner, 0, 1, 64, 1) == null, "Measurements in handoff were offered twice");
        sample = ledger.handoffs.get(station);
        ledger.collect(sample);
        ledger.clearHandoff(sample);
        check(ledger.hasSurvey(sample.id) && !ledger.hasSurvey(UUID.randomUUID()),
                "The issued report lost its batch ID or a fabricated batch was accepted");
        check(!ledger.recordSurvey(research, 302, 302, 0, 100, 80) && ledger.recordSurvey(research, 1600, 1600, 0, 100, 80)
                && ledger.hasSurvey(sample.id), "A subsequent observation invalidated an existing report");
    }

    private static void checkOrbitalConstructionCargo() throws IOException {
        UUID station = UUID.randomUUID(), operator = UUID.randomUUID(), research = UUID.randomUUID();
        DysonFlights ledger = new DysonFlights();
        DysonFlights.Handoff structure = new DysonFlights.Handoff(UUID.randomUUID(), station, operator, research, 0,
                DysonFlights.STRUCTURE, 4, 4, 0, 5, 80, 5, 200);
        long id = ledger.reserve(structure, 0).id;
        check(ledger.launch(station, id, 200), "Structural cargo could not depart");
        ledger = reloadFlights(ledger);
        check(ledger.settle(id, 399, 399, true).state() == DysonFlights.State.IN_FLIGHT && ledger.structureParts == 0,
                "Structural parts credited before arrival");
        ledger.settle(id, 400, 400, true);
        ledger = reloadFlights(ledger);
        ledger.settle(id, 401, 401, true);
        check(ledger.structureParts == 128 && ledger.orbit.active(401) == 0, "Structural crates converted or credited twice");

        DysonFlights.Handoff kit = new DysonFlights.Handoff(UUID.randomUUID(), station, operator, research, 0,
                DysonFlights.PREFAB, 1, 1, 0, 5, 80, 5, 200);
        id = ledger.reserve(kit, 401).id;
        check(ledger.launch(station, id, 601), "Prefab could not depart");
        ledger.settle(id, 801, 801, false);
        DysonFlights.Handoff refund = ledger.output(station, operator, 0, 5, 80, 5);
        check(ledger.prefabs == 0 && refund != null && refund.cargo == DysonFlights.PREFAB && refund.count == 1,
                "Lost target did not return the prefab");
    }

    private static void checkAssemblyOrder() {
        DysonProjects projects = new DysonProjects("test");
        UUID owner = UUID.randomUUID(), station = UUID.randomUUID();
        int star = 4, width = FIRST_WIDTH;
        check(projects.edit(star, owner, true, 0, CREATE, 0, 0, 0, 0, false) == OK, "Missing construction sphere");
        check(projects.edit(star, owner, true, 1, SET_NODE, 8, 4, 2, 0, false) == OK
                && projects.edit(star, owner, true, 2, SET_NODE, 0, 4, 2, 0, false) == OK
                && projects.edit(star, owner, true, 3, SET_NODE, 8, 3, 3, 1, false) == OK, "Blueprint setup failed");
        NBTTagCompound status = new NBTTagCompound();
        projects.writeAssemblyStatus(star, station, status);
        check(status.getInteger("x") == 8 && status.getInteger("y") == 3,
                "The first eligible blueprint depended on editing order");
        check(projects.work(star, station, 0, (id, batch) -> DysonProjects.AssemblyState.NO_ENERGY) == DysonProjects.AssemblyState.NO_CARGO,
                "Automatic assembly did not wait for its orbital stock");
        DysonConstruction construction = projects.construction(star);
        DysonConstruction.Node first = new DysonConstruction.Node(3 * width + 8, 3, station, owner, UUID.randomUUID());
        construction.nodes.put(first.index, first);
        construction.building = first;
        UUID nextStation = UUID.randomUUID();
        status = new NBTTagCompound();
        projects.writeAssemblyStatus(star, nextStation, status);
        check(status.getBoolean("canResume")
                && projects.work(star, nextStation, 0, (id, batch) -> DysonProjects.AssemblyState.NO_ENERGY) == DysonProjects.AssemblyState.IDLE,
                "A second station skipped an active node");
        first.accepted = true;
        construction.building = null;
        status = new NBTTagCompound();
        projects.writeAssemblyStatus(star, station, status);
        check(status.getInteger("x") == 0 && status.getInteger("y") == 4,
                "Automatic assembly did not advance to the next planned node");
    }

    private static void checkStellarLayoutAndCollection() throws IOException {
        int width = FIRST_WIDTH;
        DysonLayout layout = new DysonLayout(7, -128, 128, 64, 1);
        for (int nodeZ = 3; nodeZ <= 4; nodeZ++) {
            for (int nodeX = 7; nodeX <= 8; nodeX++) {
                for (DysonLayout.Part part : DysonLayout.PARTS) {
                    net.minecraft.util.ChunkCoordinates pos = layout.at(nodeX, nodeZ, part.x, part.y, part.z);
                    DysonLayout.Cell back = layout.cell(pos.posX, pos.posZ);
                    check(back.column == nodeX && back.row == nodeZ && back.x == part.x && back.z == part.z,
                            "Rotated grid lost a blueprint block at a chunk or node edge");
                }
            }
        }
        check(DysonLayout.part(31, 0, 0).kind == DysonLayout.BEAM
                && DysonLayout.part(-32, 0, 0).kind == DysonLayout.BEAM
                && DysonLayout.part(0, 0, 31).kind == DysonLayout.BEAM
                && DysonLayout.part(0, 0, -32).kind == DysonLayout.BEAM
                && DysonLayout.part(31, 0, 31) == null, "Four beams did not meet along an empty square");

        int index = 4 * width + 8;
        UUID station = UUID.randomUUID(), research = UUID.randomUUID();
        DysonConstruction construction = firstConstruction();
        construction.layout = layout;
        DysonConstruction.Node node = new DysonConstruction.Node(index, 2, station, research, UUID.randomUUID());
        node.paid = 12;
        node.cursor = 192;
        construction.nodes.put(index, node);
        construction.building = node;
        DysonConstruction loaded = firstConstruction();
        loaded.load(serialize(construction.save()));
        node = loaded.building;
        check(node != null && node.paid == 12 && node.cursor == 0 && node.station.equals(station) && !node.open(),
                "Interrupted work lost its reserved batches or reopened before validation");

        DysonOrbit orbit = new DysonOrbit();
        orbit.resolve(100, 100, 10, 10);
        loaded.absorbSails(orbit, 10);
        near(node.absorbedSails, 0, "Unaccepted work collected sails");
        DysonLightBudget budget = new DysonLightBudget();
        check(rawDirect(budget, orbit, loaded, 10, 500) == 500, "The cloud could not send before acceptance");
        node.accepted = node.healthy = node.running = true;
        loaded.absorbSails(orbit, 10);
        near(node.absorbedSails, 100, "Accepted node could not collect from the entire cloud");
        near(rawDirect(budget, orbit, loaded, 10, 10000), 1100, "Mid-tick topology change duplicated light");
        near(rawDirect(budget, orbit, loaded, 11, 10000), DysonOrbit.DIRECT_CAPACITY, "Direct link cap was bypassed");
        node.running = false;
        check(rawDirect(budget, orbit, loaded, 11, 10000) == 0, "Stopped node handed out a second budget in one tick");
        orbit.resolve(50, 50, 12, 12);
        loaded.absorbSails(orbit, 12);
        near(rawDirect(budget, orbit, loaded, 12, 10000), 50 * DysonOrbit.LIGHT_PER_SAIL, "Stopped node absorbed new sails");
    }

    private static void checkRandomAbsorption() {
        DysonConstruction construction = new DysonConstruction(new DysonSphere((byte) 4));
        int equator = construction.width * 12;
        DysonConstruction.Node first = online(construction, equator, 1, 2);
        DysonConstruction.Node last = online(construction, equator + 47, 1, 0);
        DysonConstruction.Node repairing = online(construction, equator + 1, 1, 3);
        repairing.repairing = true;
        DysonOrbit orbit = new DysonOrbit();
        orbit.resolve(256, 256, 0, 0, 0);
        construction.absorbSails(orbit, 0, new Random(42));
        double share = first.absorbedSails;
        check(share > 0 && share < 256 && share != 128 && last.absorbedSails == 256 - share && repairing.absorbedSails == 0,
                "Sails were not randomly distributed among operating nodes");
        orbit.resolve(256, 256, 0, 0, 127);
        construction.absorbSails(orbit, 0, new Random(42));
        near(first.absorbedSails, 2 * share, "Changing the launch sector changed the eligible collectors");
        near(orbit.active(0), 0, "Absorbed sails still counted as free");
        first.absorbedSails = 511.75;
        double before = last.absorbedSails;
        orbit.resolve(64, 64, 0, 0, 10);
        construction.absorbSails(orbit, 0, new Random(42));
        near(first.absorbedSails, 512, "A fractional seat overfilled");
        near(last.absorbedSails, before + 63.75, "Filling one node discarded part of a delivery");
        double excess = 1000 - (512 - last.absorbedSails);
        orbit.resolve(1000, 1000, 0, 0, 11);
        construction.absorbSails(orbit, 0);
        near(construction.absorbedSails(), 1024, "A repairing or full node kept absorbing");
        near(orbit.active((long) DysonOrbit.LIFETIME), excess / Math.E, "Leftover cloud no longer decayed");
    }

    private static void checkSchematicNodes() throws IOException {
        for (int type : new int[] {0, 4}) {
            DysonSchematic schematic = DysonSchematic.forType(type, 1, DysonLayout.SPACING);
            Set<Integer> solid = new HashSet<>();
            int lowest = 256, highest = -1;
            for (DysonLayout.Part part : schematic.parts) {
                ChunkCoordinates local = new ChunkCoordinates(part.x, part.y, part.z);
                check(solid.add(blockKey(local.posX, local.posY, local.posZ)), "Duplicate schematic position");
                lowest = Math.min(lowest, part.y + DysonLayout.HEIGHT);
                highest = Math.max(highest, part.y + DysonLayout.HEIGHT);
                for (int rotation = 0; rotation < 4; rotation++) {
                    DysonLayout layout = new DysonLayout(7, -128, 128, 64, rotation);
                    ChunkCoordinates world = layout.at(7, 4, part.x, part.y, part.z);
                    DysonLayout.Cell cell = layout.cell(world.posX, world.posZ);
                    check(cell.column == 7 && cell.row == 4 && cell.x == part.x && cell.z == part.z, "Rotated schematic crosses a node boundary");
                }
            }
            check(lowest == 0 && highest == 255, "Collector does not fit the full 1.7.10 height");
            check(sealedCabin(solid), "Closed template leaks");
            for (ChunkCoordinates hatch : new ChunkCoordinates[] {schematic.innerHatch, schematic.outerHatch}) {
                solid.remove(blockKey(hatch.posX, hatch.posY, hatch.posZ));
                solid.remove(blockKey(hatch.posX, hatch.posY + 1, hatch.posZ));
                if (hatch == schematic.innerHatch) check(sealedCabin(solid), "Outer hatch did not seal the open inner hatch");
            }
            check(!sealedCabin(solid), "Airlock did not actually expose the cabin when both hatches were open");

            DysonConstruction construction = firstConstruction();
            construction.layout = new DysonLayout(7, 0, 128, 0, 0);
            DysonConstruction.Node node = online(construction, 0, 2, type);
            node.templateVersion = 1;
            int cabinLimit = type == 4 ? 17 : 2;
            int cabinHeight = type == 4 ? 14 : 3;
            check(construction.editable(cabinLimit, 128 + cabinHeight, cabinLimit)
                    && !construction.editable(cabinLimit + 1, 129, cabinLimit)
                    && !construction.editable(0, 129 + cabinHeight, 0), "Player building zone extends outside the cabin");
            ChunkCoordinates landing = construction.landing(node);
            check(construction.walkable(landing.posX, landing.posY, landing.posZ)
                    && !construction.editable(landing.posX, landing.posY, landing.posZ), "Landing area is unreachable or editable");
            check(construction.walkable(31, 129, 0) && construction.walkable(0, 129, -32), "Narrow bridges do not reach their seams");
            check(!construction.walkable(31, 129, 31), "Empty space became walkable");
            DysonConstruction.Node restored = new DysonConstruction.Node(serialize(node.save()));
            check(restored.templateVersion == 1 && construction.parts(restored) == schematic.parts && restored.batchSize() == node.batchSize(),
                    "Schematic identity or batch size changed on restart");
            NBTTagCompound legacy = node.save();
            legacy.removeTag("templateVersion");
            check(construction.parts(new DysonConstruction.Node(legacy)) == DysonLayout.parts(type), "Old nodes were moved to the new template");
            legacy.setBoolean("schematic", true);
            check(construction.parts(new DysonConstruction.Node(legacy)) == schematic.parts, "Previous schematic ID was lost");
            NBTTagCompound oldLayout = construction.save();
            oldLayout.removeTag("spacing");
            DysonConstruction restoredConstruction = firstConstruction();
            restoredConstruction.load(oldLayout);
            check(restoredConstruction.layout.spacing == 64, "A legacy save moved existing nodes");
        }
    }

    private static void checkExpandedNodes() throws IOException {
        int width = FIRST_WIDTH, stride = DysonLayout.EXPANDED_SPACING;
        for (int rotation = 0; rotation < 4; rotation++) {
            DysonLayout layout = new DysonLayout(8, -256, 128, 256, rotation, stride);
            ChunkCoordinates first = layout.at(4, 4, 127, 0, 0), second = layout.at(5, 4, -128, 0, 0);
            check(Math.abs(first.posX - second.posX) + Math.abs(first.posZ - second.posZ) == 1, "Neighbouring long beams have a gap or overlap");
            check(layout.cell(first.posX, first.posZ).column == 4 && layout.cell(second.posX, second.posZ).column == 5,
                    "A rotated long beam changed ownership at the seam");
        }
        DysonConstruction construction = firstConstruction();
        construction.layout = new DysonLayout(8, 0, 128, 0, 3, stride);
        DysonConstruction.Node node = online(construction, 4 * width + 8, 2, 4);
        node.templateVersion = 2;
        DysonSchematic template = construction.template(node);
        check(template.link != null && template.lifts.size() == 9, "Expanded residence is missing transport terminals");
        for (int z = 32; z <= 127; z++) {
            check(template.floor(0, z) != null && template.floor(0, -z - 1) != null
                    && template.floor(z, 0) != null && template.floor(-z - 1, 0) != null, "Walkway is discontinuous on a long beam");
        }
        Set<Integer> solid = new HashSet<>();
        for (DysonLayout.Part part : template.parts) {
            check(solid.add(blockKey(part.x, part.y, part.z)), "Tower has duplicate construction blocks");
        }
        for (int deck = 0; deck < template.lifts.size(); deck++) {
            ChunkCoordinates lift = template.lifts.get(deck), at = construction.position(node, lift);
            ChunkCoordinates pad = construction.position(node, lift.posX - 1, lift.posY, lift.posZ);
            check(sealedCabin(solid, new ChunkCoordinates(0, lift.posY, 0), lift.posY - 1, lift.posY + 22), "An expanded residence deck leaks");
            check(!construction.editable(pad.posX, pad.posY, pad.posZ)
                    && construction.open(pad.posX, pad.posY, pad.posZ), "Lift landing is not protected inside its cabin");
            ChunkCoordinates upper = construction.liftDestination(node, at.posX, at.posY, at.posZ, false);
            ChunkCoordinates lower = construction.liftDestination(node, at.posX, at.posY, at.posZ, true);
            check(deck == 0 ? lower == null : lower != null && lower.posY == at.posY - 26, "Lift picked the wrong lower deck");
            check(deck == 8 ? upper == null : upper != null && upper.posY == at.posY + 26, "Lift picked the wrong upper deck");
        }
        DysonConstruction restored = firstConstruction();
        restored.load(serialize(construction.save()));
        check(restored.layout.spacing == stride && restored.parts(restored.nodes.get(node.index)) == template.parts,
                "A reload changed the node stride or selected the wrong building template");

        DysonSphere ring = new DysonSphere(DysonProjects.FIRST_SIZE);
        ring.updateNode(0, 4, 2, 0, 0);
        ring.updateNode(8, 4, 2, 0, 0);
        ring.updateNode(15, 4, 2, 0, 0);
        ring.updateNode(8, 5, 3, 0, 0);
        check(DysonConnections.next(ring, 4 * width + 15, 1, 0) == 4 * width
                && DysonConnections.next(ring, 4 * width, -1, 0) == 4 * width + 15, "Longitude seam cannot be traversed in both directions");
        check(DysonConnections.next(ring, 4 * width, 1, 0) == 4 * width + 8
                && DysonConnections.next(ring, 4 * width + 8, -1, 0) == 4 * width, "A ring link could not skip empty cells");
        check(DysonConnections.next(ring, 4 * width + 8, 0, 1) == 5 * width + 8
                && DysonConnections.next(ring, 5 * width + 8, 0, -1) == 4 * width + 8, "Cross-ring links did not follow the sky topology");
    }

    private static void checkIndoorNodes() {
        for (int type : new int[] {0, 2, 4}) {
            DysonConstruction construction = firstConstruction();
            construction.layout = new DysonLayout(8, 0, 128, 0, 1, DysonLayout.EXPANDED_SPACING);
            DysonConstruction.Node node = online(construction, 4 * FIRST_WIDTH + 8, 2, type);
            node.templateVersion = DysonSchematic.CURRENT_VERSION;
            DysonSchematic template = construction.template(node);
            Set<Integer> solid = new HashSet<>();
            for (DysonLayout.Part part : template.parts) {
                check(solid.add(blockKey(part.x, part.y, part.z)), "Duplicate indoor structure block");
            }
            ChunkCoordinates pad = construction.landing(node);
            ChunkCoordinates returnTerminal = construction.terminal(node), bridge = construction.position(node, 0, 1, 90);
            check(template.indoorOnly && template.innerHatch == null && template.outerHatch == null, "Indoor template has an exterior hatch");
            check(construction.open(pad.posX, pad.posY, pad.posZ) && !construction.editable(pad.posX, pad.posY, pad.posZ)
                    && construction.open(returnTerminal.posX, returnTerminal.posY, returnTerminal.posZ), "Indoor transit facilities are inaccessible");
            check(construction.pressurized(pad.posX, pad.posY, pad.posZ)
                    && !construction.pressurized(bridge.posX, bridge.posY, bridge.posZ),
                    "Integrated life support did not cover the landing cabin or leaked onto the external bridge");
            node.running = false;
            check(construction.pressurized(pad.posX, pad.posY, pad.posZ), "Pausing collection disabled cabin life support");
            node.healthy = false;
            check(!construction.pressurized(pad.posX, pad.posY, pad.posZ), "Damaged node retained cabin life support");
            node.running = node.healthy = true;
            check(template.hasWallLinks() && template.link == null && DysonSchematic.forType(type, 5, construction.spacing()).link != null,
                    "Wall links did not replace the single terminal or changed the archived template");
            for (DysonLayout.Part part : template.parts) {
                if (part.kind < DysonLayout.FIRST_WALL_LINK || part.kind > DysonLayout.LAST_WALL_LINK) continue;
                int side = part.kind - DysonLayout.LINK_TERMINAL;
                int x = part.x - net.minecraft.util.Facing.offsetsXForSide[side];
                int z = part.z - net.minecraft.util.Facing.offsetsZForSide[side];
                ChunkCoordinates approach = construction.position(node, x, part.y - 1, z);
                check(template.linkDirection(part.x, part.y, part.z) == side && template.linkDirection(x, part.y, z) < 0,
                        "Wall terminal did not select its own direction");
                check(construction.walkable(approach.posX, approach.posY, approach.posZ)
                        && solid.contains(blockKey(x, part.y - 2, z))
                        && !solid.contains(blockKey(x, part.y - 1, z)) && !solid.contains(blockKey(x, part.y, z)),
                        "Cannot stand inside the cabin in front of a wall terminal");
            }
            check(!construction.walkable(bridge.posX, bridge.posY, bridge.posZ), "An indoor node admitted a visitor to its external bridge");
            check(!solid.contains(blockKey(template.landing.posX, template.landing.posY, template.landing.posZ))
                    && !solid.contains(blockKey(template.landing.posX, template.landing.posY + 1, template.landing.posZ)), "Indoor landing is obstructed");
            if (type == 4) {
                check(template.lifts.size() == 9, "The atrium lost its wall lift stops");
                for (int y = -103; y < 127; y++) {
                    for (int x = -10; x <= 10; x++) {
                        for (int z = -10; z <= 10; z++) {
                            if (y == -103 && z == 0 && (x == -3 || x == 3)) continue;
                            check(!solid.contains(blockKey(x, y, z)), "A floor crosses the atrium shaft");
                        }
                    }
                }
                check(sealedCabin(solid, new ChunkCoordinates(0, -103, 0), -104, 127), "The atrium shell leaks");
                for (int i = 1; i < template.lifts.size(); i++) {
                    ChunkCoordinates lift = template.lifts.get(i);
                    check(solid.contains(blockKey(lift.posX - 1, lift.posY - 1, lift.posZ))
                            && !solid.contains(blockKey(lift.posX - 1, lift.posY, lift.posZ))
                            && !solid.contains(blockKey(lift.posX - 1, lift.posY + 1, lift.posZ)), "A wall lift has nowhere safe to arrive");
                }
            } else {
                check(sealedCabin(solid), "The indoor station leaks");
                if (type == 2) {
                    check(template.lifts.size() == 2 && sealedCabin(solid, new ChunkCoordinates(0, -8, 0), -9, -4),
                            "The maintenance vacuum cell is missing or shares air with the lobby");
                    ChunkCoordinates vacuum = construction.position(node, 0, -8, 0);
                    check(construction.open(vacuum.posX, vacuum.posY, vacuum.posZ)
                            && !construction.pressurized(vacuum.posX, vacuum.posY, vacuum.posZ), "Vacuum test cell received cabin air");
                }
            }
        }
    }

    private static void checkArmoredNodeJoints() {
        for (int type : new int[] {0, 2}) {
            DysonSchematic archived = DysonSchematic.forType(type, 3, DysonLayout.EXPANDED_SPACING);
            DysonSchematic previousHull = DysonSchematic.forType(type, 4, DysonLayout.EXPANDED_SPACING);
            DysonSchematic armored = DysonSchematic.forType(type, DysonSchematic.CURRENT_VERSION, DysonLayout.EXPANDED_SPACING);
            check(armored.parts.size() < previousHull.parts.size(), "The slim hull did not reduce cladding");
            check(armored.landing.equals(archived.landing) && armored.terminal.equals(archived.terminal)
                    && armored.lifts.equals(archived.lifts), "Armored shell moved a landing, return terminal or lift");
            Set<Integer> blocks = new HashSet<>();
            for (DysonLayout.Part part : armored.parts) {
                if (part.y >= -38 && part.y <= 38 && Math.abs(part.x) < 34 && Math.abs(part.z) < 34) {
                    blocks.add(blockKey(part.x, part.y, part.z));
                }
            }

            ArrayDeque<ChunkCoordinates> next = new ArrayDeque<>();
            int start = blockKey(0, 0, 32);
            check(blocks.remove(start), "Missing beam continuation");
            next.add(new ChunkCoordinates(0, 0, 32));
            int[][] directions = {{1,0,0}, {-1,0,0}, {0,1,0}, {0,-1,0}, {0,0,1}, {0,0,-1}};
            while (!next.isEmpty()) {
                ChunkCoordinates pos = next.remove();
                for (int[] d : directions) {
                    int x = pos.posX + d[0], y = pos.posY + d[1], z = pos.posZ + d[2];
                    if (blocks.remove(blockKey(x, y, z))) next.add(new ChunkCoordinates(x, y, z));
                }
            }
            for (int[] joint : new int[][] {{32,0,0}, {-33,0,0}, {0,0,-33}, {0,32,-17}, {0,-35,-17}}) {
                int key = blockKey(joint[0], joint[1], joint[2]);
                check(!blocks.contains(key) && armored.parts.stream().anyMatch(part -> blockKey(part.x, part.y, part.z) == key),
                        "A beam or collector is disconnected from the armored core");
            }
        }
    }

    private static int blockKey(int x, int y, int z) {return ((x & 255) << 16) | ((y & 255) << 8) | (z & 255);}

    private static boolean sealedCabin(Set<Integer> solid) {
        return sealedCabin(solid, new ChunkCoordinates(0, 1, 0), 0, 16);
    }

    private static boolean sealedCabin(Set<Integer> solid, ChunkCoordinates start, int low, int high) {
        Set<Integer> seen = new HashSet<>();
        ArrayDeque<ChunkCoordinates> air = new ArrayDeque<>();
        air.add(start);
        int[][] directions = {{1,0,0}, {-1,0,0}, {0,1,0}, {0,-1,0}, {0,0,1}, {0,0,-1}};
        while (!air.isEmpty()) {
            ChunkCoordinates pos = air.remove();
            if (Math.abs(pos.posX) > 20 || pos.posY < low || pos.posY > high || Math.abs(pos.posZ) > 21) return false;
            for (int[] dir : directions) {
                int x = pos.posX + dir[0], y = pos.posY + dir[1], z = pos.posZ + dir[2];
                int key = blockKey(x, y, z);
                if (!solid.contains(key) && seen.add(key)) air.add(new ChunkCoordinates(x, y, z));
            }
        }
        return true;
    }

    private static double rawDirect(DysonLightBudget budget, DysonOrbit orbit, DysonConstruction construction, long now, double cap) {
        return budget.remote(now, now, orbit, construction, cap * DysonOrbit.linkEfficiency(0), 0) / DysonOrbit.linkEfficiency(0);
    }

    private static DysonConstruction.Node online(DysonConstruction construction, int index, int level, int type) {
        UUID owner = UUID.randomUUID();
        DysonConstruction.Node node = new DysonConstruction.Node(index, level, owner, owner, UUID.randomUUID());
        node.accepted = node.running = node.healthy = true;
        node.type = type;
        node.builtParts = DysonConstruction.cost(level, type);
        construction.nodes.put(index, node);
        return node;
    }

    private static void near(double actual, double expected, String message) {
        check(Math.abs(actual - expected) < 1e-6, message + ": " + actual + " != " + expected);
    }

    private static void checkOperationsPower() {
        int width = FIRST_WIDTH, source = 4 * width + 8, relay = source + 1;
        check(DysonLightBudget.adjacent(FIRST_SIZE, 3 * width, 4 * width), "Aligned adjacent latitude cells did not connect");
        check(!DysonLightBudget.adjacent(FIRST_SIZE, 3 * width + 8, 4 * width + 9), "A single boundary touch connected two latitude rows");
        check(DysonLightBudget.adjacent(FIRST_SIZE, 4 * width, 4 * width + 15), "Same-row longitude seam was disconnected");
        check(DysonLightBudget.adjacent(FIRST_SIZE, 4, width + 13) && DysonLightBudget.adjacent(FIRST_SIZE, 4, width + 3), "Unequal-row positive overlap or wrapped overlap was lost");
        check(!DysonLightBudget.adjacent(FIRST_SIZE, 4, width + 4) && !DysonLightBudget.adjacent(FIRST_SIZE, source, 6 * width + 8), "Non-neighbours connected");

        DysonConstruction construction = firstConstruction();
        DysonConstruction.Node collector = online(construction, source, 2, 0);
        DysonConstruction.Node device = online(construction, relay, 2, 1);
        DysonOrbit orbit = new DysonOrbit();
        collector.absorbedSails = 10000; // A legacy, over-cap source still exercises relay saturation.
        DysonLightBudget budget = new DysonLightBudget();
        near(budget.local(0, 0, orbit, construction, source, 10000, false), 10000, "Local preview found no available LU");
        check(budget.deliverLocal(0, 0, orbit, construction, source, 256, 20, packets -> 0) == 0, "Blocked output consumed LU");
        near(budget.local(0, 0, orbit, construction, source, 10000, true), 10000, "Blocked preview spent the source budget");
        double first = budget.remote(0, 0, orbit, construction, 20000, 100);
        near(first, 20000, "Receiver capacity was not checked before routing");
        double second = budget.remote(0, 0, orbit, construction, 1e9, 100);
        double transmitted = (32768 * .995 + 16384 * .98) * .9;
        near(first + second, transmitted, "Relay forwarding and own beam did not share throughput / path efficiency was applied twice");
        check(budget.remote(0, 0, orbit, construction, 1e9, 100) == 0, "Another receiver reused source throughput");
        double localRest = budget.local(0, 0, orbit, construction, source, 1e9, true);
        near(10000 + localRest + 32768 + 16384, 10000 * 16 + 2 * 8192, "Remote and local exports duplicated source LU");
        check(budget.local(0, 0, orbit, construction, source, 1, true) == 0, "Local converter consumed the same photons twice");
        check(budget.local(1, 1, orbit, construction, source, 1, true) == 1, "The shared budget failed to renew on the next tick");

        DysonLightBudget fallback = new DysonLightBudget();
        check(fallback.local(1, 1, orbit, construction, source, 1, false) == 1, "Fallback fixture did not freeze topology");
        device.running = false;
        near(fallback.remote(1, 1, orbit, construction, 1e9, 0), 8192 * .98, "Unavailable relay did not fall back to direct transmission");
        check(fallback.local(1, 1, orbit, construction, source, 1e9, false) > 8192, "Fallback discarded light available for local use");
        DysonLightBudget independent = new DysonLightBudget();
        collector.running = false;
        orbit.resolve(10000, 10000, 2, 2, DysonOrbit.DEFAULT_SECTOR);
        construction.absorbSails(orbit, 2);
        near(independent.remote(2, 2, orbit, construction, 1e9, 0), 8192 * .98, "Stopped node stole its independent sector's supply");
    }

    private static void checkIntegratedThermalControl() throws IOException {
        DysonThermal core = new DysonThermal();
        near(core.allowance(0, 2, 1000, false), 1000, "Cold core blocked conversion");
        near(core.stored(), 0, "Dry run generated waste heat");
        core.add(1000, 2); core.add(500, 2);
        near(core.stored(), 300, "Converters did not share waste heat");
        core.add(3998500, 2); // 800,000 heat at level 2: warning threshold.
        check(core.allowance(0, 2, 1000, false) <= 1000, "Warm core increased intake");
        core.add(2000000, 2);
        check(core.stopped() && core.allowance(0, 2, 1, false) == 0, "Overheating did not stop conversion");
        double temperature = core.temperature(2);
        DysonThermal reloaded = new DysonThermal(); reloaded.load(serialize(core.save()));
        near(reloaded.temperature(2), temperature, "Restart reset core temperature");
        check(reloaded.stopped(), "Restart bypassed thermal hysteresis");
        reloaded.settleNode(0, 2, 3, true);
        double beforeCooling = reloaded.stored();
        reloaded.settleNode(1, 2, 3, true);
        near(beforeCooling - reloaded.stored(), 32896, "Radiator node did not cool without placed machines");
        reloaded.settleNode(1, 2, 3, true);
        near(beforeCooling - reloaded.stored(), 32896, "Repeated settlement multiplied node cooling");
        reloaded.settleNode(1, 2, 3, false);
        check(reloaded.allowance(1000, 2, 1000, false) == 0, "Machine restarted above the recovery threshold");
        check(reloaded.allowance(5000, 2, 1000, false) > 0 && !reloaded.stopped(), "Passive cooling failed to restart conversion");
        near(new DysonThermal().stored(), 0, "Heat leaked to another node");

        DysonConversion conversion = new DysonConversion();
        long eu = 0;
        for (int i = 0; i < 7; i++) eu += conversion.convert(1);
        NBTTagCompound state = new NBTTagCompound(); conversion.save(state);
        DysonConversion afterRestart = new DysonConversion(); afterRestart.load(serialize(state));
        for (int i = 7; i < 100; i++) eu += afterRestart.convert(1);
        check(eu == 80 && afterRestart.remainder() == 0, "Fixed-point conversion lost fractional EU at restart");
    }

    private static void checkOperationsPersistence() throws IOException {
        check(gregapi.tileentity.multiblocks.IMultiBlockEnergy.class.isAssignableFrom(cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere.DysonLightConverter.class)
                && gregapi.tileentity.multiblocks.IMultiBlockEnergyDataCapacitor.class.isAssignableFrom(cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere.DysonLightConverter.class),
                "Converter ports lost their energy or capacitor interface");
        DysonConstruction construction = firstConstruction();
        construction.layout = new DysonLayout(7, 0, 128, 0, 0);
        for (int type = 0; type <= 3; type++) {
            DysonConstruction.Node node = online(construction, 64 + type, 2, type);
            node.absorbedSails = 1500; node.thermal.add(10000, 2);
        }
        DysonConstruction.Node repairing = construction.nodes.get(65);
        repairing.repairing = true; repairing.healthy = false; repairing.cursor = 32; repairing.paid = 2;
        repairing.receipt = UUID.randomUUID();
        construction.building = repairing;
        DysonConstruction restored = firstConstruction(); restored.load(serialize(construction.save()));
        check(restored.building != null && restored.building.accepted && restored.building.repairing && !restored.building.open()
                && restored.building.cursor == 0 && restored.building.paid == 2, "Repair restart opened an unverified node or lost prepaid batches");
        check(repairing.receipt.equals(restored.building.receipt), "Repair recovery lost acceptance receipt identity");
        DysonOrbit cloud = new DysonOrbit();
        cloud.resolve(128, 128, 0, 0);
        restored.absorbSails(cloud, 0);
        near(cloud.active(0), 128, "Legacy over-cap nodes absorbed more sails");
        for (int type = 0; type <= 3; type++) {
            DysonConstruction.Node node = restored.nodes.get(64 + type);
            check(node.type == type && node.absorbedSails == 1500, "Node type or absorbed sails did not survive restart");
            near(node.thermal.stored(), 2000, "Node heat did not survive construction save");
        }
        check(DysonResearch.nodeRequirement(0) == DysonResearch.STRUCTURE && DysonResearch.nodeRequirement(3) == DysonResearch.OPERATIONS
                && DysonResearch.nodeRequirement(4) == DysonResearch.RESIDENCE && DysonResearch.nodeRequirement(5) == DysonResearch.RESIDENCE
                && DysonResearch.nodeRequirement(6) == -1, "Residence or invalid node research gate is wrong");

        UUID station = UUID.randomUUID(), owner = UUID.randomUUID();
        DysonFlights ledger = new DysonFlights();
        DysonFlights.Handoff batch = new DysonFlights.Handoff(UUID.randomUUID(), station, owner, owner, 0, DysonFlights.MAINTENANCE, 4, 4, 0, 0, 80, 0, 100);
        long flight = ledger.reserve(batch, 0).id;
        check(ledger.launch(station, flight, 0), "Maintenance supplies could not launch");
        ledger = reloadFlights(ledger); ledger.settle(flight, 100, 100, true); ledger.settle(flight, 100, 100, true);
        check(ledger.maintenancePacks == 4 && reloadFlights(ledger).maintenancePacks == 4, "Maintenance receipts duplicated or lost delivered supplies");
    }

    private static void checkResidenceAndFieldNodes() throws IOException {
        int index = 4 * FIRST_WIDTH + 8, star = 4;
        DysonConstruction construction = firstConstruction();
        construction.layout = new DysonLayout(7, 0, 128, 0, 0);
        DysonOrbit orbit = new DysonOrbit();
        for (int type = 0; type < 6; type++) {
            DysonSphere sphere = new DysonSphere((byte) 0);
            sphere.updateNode(8, 4, 2, type, 0);
            check(DysonConstruction.hasBlueprint(sphere, 8, 4), "A residence-stage blueprint cannot be built");
            DysonConstruction.Node node = online(construction, index, 2, type);
            DysonLightBudget light = new DysonLightBudget();
            near(light.local(0, 0, orbit, construction, index, 1e9, true), 8192, "Node type changed equal-level base collection");
            near(light.local(0, 0, orbit, construction, index, 1e9, true), 0, "A node reused its base light budget");
            int x = 8 * 64;
            check(construction.open(x + 20, 168, 4 * 64) == (type == 4), "Life node did not provide extra build space exclusively");
            check(!construction.open(x + 25, 130, 4 * 64 + 25), "Expanded core opened the square's empty centre");
            check(!construction.editable(x, 129, 4 * 64), "Expanded area overwrote the return landing pad");
            node.repairing = true;
            check(!construction.open(x + 20, 168, 4 * 64), "Repair left a residence core open");
        }
        java.util.Set<String> positions = new java.util.HashSet<>();
        for (DysonLayout.Part part : DysonLayout.parts(4)) {
            check(positions.add(part.x + ":" + part.y + ":" + part.z), "Expanded construction writes a block twice");
            check(Math.abs(part.x) <= 32 && Math.abs(part.z) <= 32, "Residence geometry crosses the shared seam");
        }
        check(DysonLayout.parts(4).size() > DysonLayout.PARTS.size() * 2
                && DysonConstruction.cost(2, 4) > DysonConstruction.cost(2), "Expanded platform did not carry extra materials and batches");

        DysonThermal emergency = new DysonThermal();
        emergency.addHeat(1198000, 2); // Industrial ceiling: 899 K, 1 K held for essential loads.
        near(emergency.allowance(0, 2, 8192, false), 0, "Industrial conversion used emergency headroom");
        near(emergency.allowance(0, 2, 8192, true), 8192, "Emergency converter could not use reserved heat capacity");
        emergency.add(8192, 2);
        check(emergency.temperature(2) < 900 && emergency.allowance(0, 2, 8192, true) < 8192,
                "Emergency conversion ignored the absolute temperature limit");
        DysonThermal restart = new DysonThermal(); restart.load(serialize(emergency.save()));
        near(restart.stored(), emergency.stored(), "Restart lost reserved/emergency heat");
        restart.settleNode(0, 2, 0, true);
        restart.settleNode(100, 2, 0, true);
        check(!restart.stopped(), "Integrated base cooling did not recover without external EU");

        DysonResidence sensors = new DysonResidence();
        for (int now = 20; now <= 200; now += 20) {
            sensors.sample(now, true, true, 100, 310, 8192);
            sensors.sample(now, true, true, 100, 310, 8192);
        }
        check(sensors.suitTicks == 200 && sensors.sealedTicks == 200 && !sensors.ready(), "Multiple visitors inflated residence time or fabricated heat flow");
        sensors.waste = 4096;
        sensors.receipt = UUID.randomUUID();
        DysonResidence saved = new DysonResidence(); saved.load(serialize(sensors.save()));
        check(saved.ready() && sensors.receipt.equals(saved.receipt), "Residence data or issued receipt was lost at restart");
        DysonResidence legacy = new DysonResidence();
        NBTTagCompound rig = new NBTTagCompound(); rig.setLong("trialTicks", 999999); rig.setLong("trialGas", 16000);
        legacy.load(rig);
        check(!legacy.ready(), "Legacy optional gas rigs unlocked residence");

        DysonProjects projects = new DysonProjects("test");
        UUID owner = UUID.randomUUID(), tree = UUID.randomUUID();
        projects.edit(star, owner, true, 0, CREATE, 0, 0, 0, 0, false);
        projects.edit(star, owner, true, 1, SET_NODE, 8, 4, 2, 2, false);
        projects.setTelemetryTarget(tree, star);
        DysonConstruction nodes = projects.construction(star);
        nodes.layout = construction.layout;
        DysonConstruction.Node platform = online(nodes, index, 2, 2);
        check(projects.assemblyInterval(star) == 3 && projects.flights(star).maintenancePacks == 0,
                "Engineering node required supplies to accelerate construction");
        platform.residence.load(sensors.save());
        check(projects.matchesResidence(star, tree, index, sensors.receipt), "Valid platform records were rejected");
        check(!projects.matchesResidence(star, tree, index, UUID.randomUUID())
                && !projects.matchesResidence(star + 1, tree, index, sensors.receipt), "Forged receipt or wrong star unlocked residence");
        UUID wrongTree = UUID.randomUUID(); projects.setTelemetryTarget(wrongTree, star + 1);
        check(!projects.matchesResidence(star, wrongTree, index, sensors.receipt), "Another telemetry target accepted the records");
        DysonConstruction.Node laboratory = online(nodes, index + 1, 2, 5);
        laboratory.fieldEU = 2097152; laboratory.fieldPeakTemperature = 512;
        NBTTagCompound state = new NBTTagCompound(); projects.writeToNBT(state);
        DysonProjects restored = new DysonProjects("test"); restored.readFromNBT(serialize(state));
        NBTTagCompound report = restored.fieldReport(tree);
        check(report.getInteger("dysonStar") == star && report.getTagList("dysonFieldData", 10).tagCount() == 1
                && report.getTagList("dysonFieldData", 10).getCompoundTagAt(0).getLong("eu") == 2097152,
                "Field report lost actual EU measurements or source star at restart");
        check(restored.matchesResidence(star, tree, index, sensors.receipt), "Project reload lost residence evidence");
        check(gregapi.tileentity.energy.ITileEntityEnergy.class.isAssignableFrom(cn.kuzuanpa.ktfruaddon.tile.research.ResearchTableCompute.class),
                "Existing research desk cannot accept field-experiment EU");
    }

    private static void checkFieldPower() {
        cn.kuzuanpa.ktfruaddon.api.research.ResearchTree tree = new cn.kuzuanpa.ktfruaddon.api.research.ResearchTree();
        cn.kuzuanpa.ktfruaddon.api.research.ResearchProject project = new cn.kuzuanpa.ktfruaddon.api.research.ResearchProject(tree, "field", "", DysonResearch.FIELD_RESEARCH);
        cn.kuzuanpa.ktfruaddon.api.research.task.EnergyTask task = new cn.kuzuanpa.ktfruaddon.api.research.task.EnergyTask(gregapi.data.TD.Energy.EU, 16384, 32);
        project.addTask(task); project.isUnlocked = true;
        DysonFieldExperiment experiment = new DysonFieldExperiment();
        check(experiment.offer(project, 0, gregapi.data.TD.Energy.LU, 512, 32, 8192, true) == 0, "Field research accepted LU as EU");
        check(experiment.offer(project, 0, gregapi.data.TD.Energy.EU, 16, 32, 8192, true) == 0, "Undervoltage powered the experiment");
        check(experiment.offer(project, 0, gregapi.data.TD.Energy.EU, 512, 32, 0, true) == 0, "Hot experiment accepted energy");
        check(experiment.offer(project, 0, gregapi.data.TD.Energy.EU, 512, 32, 4096, false) == 8 && task.getProgress() == 0 && !tree.needUpdate,
                "Preview consumed EU or changed research progress");
        check(experiment.offer(project, 0, gregapi.data.TD.Energy.EU, 512, 32, 4096, true) == 8 && task.getProgress() == 4096,
                "Heat limit and accepted field EU disagreed");
        check(experiment.offer(project, 0, gregapi.data.TD.Energy.EU, 512, 32, 8192, true) == 8,
                "Second field injection exceeded per-tick throughput");
        check(experiment.offer(project, 0, gregapi.data.TD.Energy.EU, 512, 32, 8192, true) == 0,
                "Repeated cable input bypassed experiment throughput");
        project.isUnlocked = false;
        check(experiment.offer(project, 1, gregapi.data.TD.Energy.EU, 512, 32, 8192, true) == 0, "Unfinished prerequisite powered field research");
        project.isUnlocked = true;
        check(experiment.offer(project, 1, gregapi.data.TD.Energy.EU, 512, 32, 8192, true) == 16 && project.isCompleted,
                "Paid field experiment could not finish on the next tick");
        check(experiment.offer(project, 2, gregapi.data.TD.Energy.EU, 512, 32, 8192, true) == 0,
                "Completed field experiment kept consuming power");
    }

    private static void checkAbsorbedSailSnapshots() throws IOException {
        AtomicLong time = new AtomicLong(1000);
        DysonProjects projects = new DysonProjects("test", time::get);
        UUID owner = UUID.randomUUID();
        int star = 4, index = 4 * FIRST_WIDTH + 8;
        projects.edit(star, owner, true, 0, CREATE, 0, 0, 0, 0, false);
        projects.edit(star, owner, true, 1, SET_NODE, 8, 4, 2, 0, false);
        DysonConstruction construction = projects.construction(star);
        construction.layout = new DysonLayout(7, 0, 128, 0, 0);
        DysonConstruction.Node node = online(construction, index, 2, 0);
        DysonOrbit orbit = projects.flights(star).orbit;
        orbit.resolve(1024, 1024, time.get(), time.get(), DysonOrbit.DEFAULT_SECTOR);
        orbit.resolve(512, 512, time.get(), time.get(), 0);
        construction.absorbSails(orbit, time.get());
        construction.absorbSails(orbit, time.get());
        NBTTagCompound view = projects.snapshot(star);
        DysonSphere snapshot = new DysonSphere().readFromNBT(view.getCompoundTag("sphere"));
        check(snapshot.getAbsorbedSails(8, 4) == 1024 && view.getCompoundTag("cloud").getLong("count") == 512,
                "Absorbed sails were missing or remained in the free cloud");

        check(projects.toggleNode(star, 8, 4, owner) == OK && !node.running, "Node could not pause collection");
        time.addAndGet((long) DysonOrbit.LIFETIME);
        check(projects.clock() == 0 && projects.snapshot(star).getCompoundTag("cloud").getLong("count") == Math.round(512 / Math.E),
                "Free sails did not decay while the project clock was paused");
        projects.damageNode(star, node);
        NBTTagCompound save = new NBTTagCompound();
        projects.writeToNBT(save);
        time.addAndGet((long) DysonOrbit.LIFETIME);
        DysonProjects restarted = new DysonProjects("test", time::get);
        restarted.readFromNBT(serialize(save));
        view = restarted.snapshot(star);
        snapshot.readFromNBT(view.getCompoundTag("sphere"));
        check(snapshot.getAbsorbedSails(8, 4) == 1024 && view.getCompoundTag("cloud").getLong("count") == Math.round(512 / (Math.E * Math.E)),
                "Paused node released its sails or a restart reset the cloud lifetime");
        near(restarted.construction(star).nodes.get(index).absorbedSails, 1024, "Permanent sails were not restored from node inventory");
        NBTTagCompound entry = save.getTagList("projects", 10).getCompoundTagAt(0);
        entry.getCompoundTag("construction").setTag("nodes", new NBTTagList());
        DysonProjects prototype = new DysonProjects("test", time::get);
        prototype.readFromNBT(serialize(save));
        check(new DysonSphere().readFromNBT(prototype.snapshot(star).getCompoundTag("sphere")).getAbsorbedSails(8, 4) == 0,
                "A display-only sail count became engineering authority");
    }

    private static void checkConsoleOverview() {
        DysonProjects projects = new DysonProjects("test", () -> 1000);
        UUID owner = UUID.randomUUID();
        int star = 4;
        projects.edit(star, owner, true, 0, CREATE, 0, 0, 0, 0, false);
        DysonConstruction construction = projects.construction(star);
        int index = 4 * FIRST_WIDTH + 8;
        DysonConstruction.Node collector = online(construction, index, 2, 0);
        DysonConstruction.Node radiator = online(construction, index + 1, 3, 3);
        collector.absorbedSails = 20;
        collector.thermal.addHeat(250, collector.level);
        radiator.thermal.addHeat(500, radiator.level);
        radiator.running = false;
        projects.flights(star).orbit.resolve(10, 10, 1000, 1000, 0);
        projects.recordPower(star, 8000, 2000);
        projects.recordPower(star, 2000, 500);
        NBTTagCompound snapshot = projects.snapshot(star);
        near(snapshot.getDouble("generatedEU"), 500, "Console did not combine sources over 20 ticks");
        near(snapshot.getDouble("wasteHeat"), 125, "Console omitted conversion waste");
        near(snapshot.getDouble("storedHeat"), 750, "Console omitted stored heat from a paused core");
        near(snapshot.getDouble("totalLight"), 8192 + 30 * DysonOrbit.LIGHT_PER_SAIL,
                "Console total light omitted the cloud or counted paused nodes");
        check(!snapshot.hasKey("orders") && !snapshot.hasKey("transit"), "Flight summaries returned to the console");
        check(DysonProjects.sailLifetimeMillis() == 6 * 60 * 60 * 1000, "Console reports the wrong default sail lifetime");
        near(projects.snapshot(9).getDouble("generatedEU"), 0, "Console included generation from another star");

        NBTTagList options = snapshot.getTagList("nodeTypes", 10);
        check(options.tagCount() == DysonSphere.NODE_TYPE_COUNT, "Console omitted a node type");
        for (int type = 0; type < options.tagCount(); type++) {
            NBTTagCompound spec = options.getCompoundTagAt(type);
            int blocks = DysonSchematic.forType(type, DysonSchematic.CURRENT_VERSION, construction.spacing()).parts.size();
            int batch = DysonConstruction.batchSize(type, DysonSchematic.CURRENT_VERSION);
            check(spec.getInteger("blocks") == blocks && spec.getLong("buildEU") == (long) ((blocks + batch - 1) / batch) * DysonConstruction.EU_PER_BATCH,
                    "Console build energy disagrees with paid construction batches");
            check(spec.getIntArray("structureCosts")[2] == DysonConstruction.cost(3, type), "Console displayed a different structure cost");
        }
        check(options.getCompoundTagAt(3).getDouble("coolingPerLevel") > options.getCompoundTagAt(0).getDouble("coolingPerLevel"),
                "Console omitted the radiator's enhanced cooling");
    }

    private static DysonProjects serviceProject(UUID owner) {
        DysonProjects projects = new DysonProjects("services", () -> 1000);
        projects.edit(4, owner, true, 0, CREATE, 0, 0, 0, 0, false);
        DysonConstruction construction = projects.construction(4);
        construction.layout = new DysonLayout(7, -256, 128, 0, 3, DysonLayout.EXPANDED_SPACING);
        for (int x = 8; x <= 9; x++) {
            projects.edit(4, owner, true, projects.revision(4), SET_NODE, x, 4, 2, 0, false);
            construction.sphere.updateNode(x, 4, 2, 0, DysonSphere.eachNodeRequiredPart[0]);
            online(construction, 4 * FIRST_WIDTH + x, 2, 0);
        }
        return projects;
    }

    private static DysonProjects reload(DysonProjects projects) throws IOException {
        NBTTagCompound tag = new NBTTagCompound();
        projects.writeToNBT(tag);
        DysonProjects restored = new DysonProjects("services", () -> 1000);
        restored.readFromNBT(serialize(tag));
        return restored;
    }

    private static void checkRepairQueue() throws IOException {
        UUID owner = UUID.randomUUID(), station = UUID.randomUUID(), planner = UUID.randomUUID();
        DysonProjects projects = serviceProject(owner);
        long revision = projects.revision(4);
        check(projects.manageNode(4, planner, station, true, revision, SET_PRIORITY, 9, 4, 1, false) == NO_PERMISSION
                && projects.manageNode(4, owner, station, false, revision, SET_PRIORITY, 9, 4, 1, false) == NO_RESEARCH
                && projects.manageNode(4, owner, station, true, revision, SET_PRIORITY, 9, 4, 2, false) == INVALID
                && projects.manageNode(4, owner, station, true, revision, SET_PRIORITY, 16, 3, 1, false) == INVALID,
                "Invalid maintenance request accepted");
        projects.grantPlanning(4, owner, planner, true);
        check(projects.manageNode(4, planner, station, true, revision, SET_PRIORITY, 9, 4, 1, false) == STALE,
                "Priority change ignored the expected revision");
        for (int x = 8; x <= 9; x++) {
            projects.damageNode(4, projects.construction(4).node(x, 4));
            check(projects.manageNode(4, planner, station, true, projects.revision(4), REPAIR, x, 4, 0, false) == OK,
                    "Damaged node could not join the queue");
        }
        check(projects.construction(4).nextRepair() == projects.construction(4).node(8, 4)
                && projects.manageNode(4, planner, station, true, projects.revision(4), SET_PRIORITY, 9, 4, 1, false) == OK,
                "Repair ordering or priority edit failed");
        projects = reload(projects);
        DysonConstruction c = projects.construction(4);
        DysonConstruction.Node high = c.node(9, 4);
        NBTTagCompound status = new NBTTagCompound();
        projects.writeAssemblyStatus(4, station, status);
        check(high.priority == 1 && c.nextRepair() == high && status.getInteger("x") == 9 && status.getInteger("repairCost") == 16
                && projects.assemblyRequirement(4) == DysonResearch.OPERATIONS, "Queued priority did not survive restart");
        check(projects.work(4, station, 0, (id, batch) -> {throw new AssertionError("Charged before reservation");})
                == DysonProjects.AssemblyState.NO_CARGO && high.repairQueued && c.building == null, "Unfunded repair started");
        DysonFlights stock = projects.flights(4);
        stock.structureParts = 21;
        stock.maintenancePacks = 1;
        check(!c.beginService(high, station, false, stock, () -> false) && stock.structureParts == 21 && stock.maintenancePacks == 1
                && high.repairQueued && high.repairs == 0 && c.building == null, "Failed checkpoint consumed repair stock");
        check(c.beginService(c.nextRepair(), station, false, stock, () -> true)
                && high.repairing && high.repairs == 1 && stock.structureParts == 5 && stock.maintenancePacks == 0,
                "High-priority repair did not reserve exactly one kit and 16 parts");
        check(projects.manageNode(4, owner, station, true, projects.revision(4), CANCEL_REPAIR, 8, 4, 0, false) == OK
                && c.nextRepair() == null && c.building == high
                && projects.manageNode(4, owner, station, true, projects.revision(4), RETIRE_NODE, 9, 4, 0, true) == INVALID,
                "Cancelling a waiting repair interrupted active work");
    }

    private static void checkNodeRetirement() throws IOException {
        UUID owner = UUID.randomUUID(), station = UUID.randomUUID(), planner = UUID.randomUUID();
        DysonProjects projects = serviceProject(owner);
        projects.grantPlanning(4, owner, planner, true);
        long revision = projects.revision(4);
        DysonConstruction c = projects.construction(4);
        DysonConstruction.Node node = c.node(8, 4);
        NBTTagCompound legacy = node.save();
        legacy.removeTag("builtParts");
        legacy.removeTag("priority");
        DysonConstruction.Node restored = new DysonConstruction.Node(legacy);
        check(restored.salvage() == 310 && restored.priority == 0 && restored.open(), "Legacy node cost or priority changed");
        node.templateVersion = DysonSchematic.CURRENT_VERSION;
        node.builtParts = 621; // Historical odd cost, not today's blueprint price.
        node.repairs = 2;
        c.node(9, 4).running = false;
        DysonFlights stock = projects.flights(4);
        stock.orbit.resolve(32, 32, 0, 0, DysonOrbit.DEFAULT_SECTOR);
        node.absorbedSails = stock.orbit.absorb(0, 30.5);
        double cloud = stock.orbit.active(1000);
        stock.structureParts = 7;
        stock.prefabs = 2;
        stock.maintenancePacks = 1;
        long id = stock.reserve(new DysonFlights.Handoff(UUID.randomUUID(), station, owner, owner, 0,
                DysonFlights.STRUCTURE, 3, 3, 0, 0, 64, 0, 100), 0).id;
        stock.launch(station, id, 0);
        check(projects.edit(4, owner, true, revision, RETIRE, -1, -1, 0, 0, true) == HAS_CONSTRUCTION
                && projects.manageNode(4, planner, station, true, revision, ARM_RETIRE_NODE, 8, 4, 0, false) == NO_PERMISSION
                && projects.manageNode(4, owner, station, true, revision, ARM_RETIRE_NODE, 8, 4, 0, false) == CONFIRM
                && projects.manageNode(4, owner, station, true, revision, RETIRE_NODE, 8, 4, 0, false) == STALE,
                "Node retirement bypassed permission, scope or confirmation");
        NBTTagCompound review = serialize(projects.retirementView(4, 8, 4));
        check(review.getInteger("builtParts") == 621 && review.getInteger("salvage") == 310 && review.getInteger("repairs") == 2
                && review.getLong("repairParts") == 32 && review.getDouble("sails") == 30.5 && review.getLong("dismantleEU") > 0
                && review.getTagList("flights", 10).getCompoundTagAt(0).getLong("id") == id && node.open() && stock.structureParts == 7,
                "Review changed inventory or reported the wrong materials or flights");
        DysonFlights.Handoff receipt = new DysonFlights.Handoff(UUID.randomUUID(), station, owner, owner, -2L - node.index,
                DysonFlights.RESIDENCE, 1, 0, 0, 0, 64, 0, 0);
        stock.startHandoff(receipt);
        check(projects.manageNode(4, owner, station, true, revision, RETIRE_NODE, 8, 4, 0, true) == HANDOFF,
                "Removed node during a station handoff");
        stock.clearHandoff(receipt);
        NBTTagCompound data = new NBTTagCompound(), passenger = new NBTTagCompound();
        NBTTagList passengers = new NBTTagList();
        DysonProjects.writeUuid(passenger, "player", planner);
        DysonProjects.writeUuid(passenger, "station", station);
        passenger.setInteger("star", 4);
        passenger.setInteger("node", node.index);
        passengers.appendTag(passenger);
        data.setTag("passages", passengers);
        projects.docking().load(data);
        check(projects.retirementView(4, 8, 4).getInteger("passages") == 1
                && projects.manageNode(4, owner, station, true, revision, RETIRE_NODE, 8, 4, 0, true) == OCCUPIED,
                "Removed node with an outstanding passenger");
        projects.docking().load(new NBTTagCompound());

        ForgeRegression.bootstrap();
        NodeWorld world = new NodeWorld();
        for (DysonLayout.Part part : c.parts(node)) world.blocks.put(c.position(node, part), part.kind);
        world.occupied = true;
        check(!c.clearForRetirement(world, node), "Physical occupant was not protected");
        world.occupied = false;
        ChunkCoordinates equipment = c.position(node, 2, 2, 2);
        world.blocks.put(equipment, -1);
        check(!c.clearForRetirement(world, node) && world.blocks.remove(equipment) == -1, "Cabin equipment was not protected");
        check(c.clearForRetirement(world, node), "Clear node failed removal preflight");
        check(!c.beginService(node, station, true, stock, () -> false) && node.collecting() && c.building == null,
                "Failed retirement checkpoint closed the platform");
        check(c.beginService(node, station, true, stock, () -> true) && !node.open() && !node.collecting()
                && projects.assemblyRequirement(4) == DysonResearch.OPERATIONS && projects.toggleNode(4, 8, 4, owner) == INVALID
                && c.advance(world, node) == 0, "Retirement left platform open or removed unpaid blocks");
        node.paid = 1;
        check(c.advance(world, node) == node.batchSize() && stock.structureParts == 7
                && !c.finishRetirement(node, stock, 1000, () -> true), "Incomplete removal released materials");
        int afterFirstBatch = world.blocks.size();
        projects = reload(projects);
        stock = projects.flights(4);
        c = projects.construction(4);
        node = c.building;
        check(node != null && node.retiring && node.paid == 1 && !node.open() && c.advance(world, node) == node.batchSize()
                && world.blocks.size() == afterFirstBatch, "Interrupted retirement duplicated work or reopened a node");
        ChunkCoordinates blocked = c.position(node, c.parts(node).get(node.cursor));
        int kind = world.blocks.put(blocked, -1);
        node.paid++;
        check(c.advance(world, node) == DysonConstruction.BLOCKED && world.blocks.put(blocked, kind) == -1,
                "Dismantling removed a foreign replacement");
        node.paid = (int) (review.getLong("dismantleEU") / DysonConstruction.EU_PER_BATCH);
        while (node.cursor < c.parts(node).size()) {
            int before = node.cursor;
            check(c.advance(world, node) > before, "Paid dismantling stalled");
        }
        check(world.blocks.isEmpty() && !c.finishRetirement(node, stock, 1000, () -> false)
                && c.building == node && stock.structureParts == 7 && stock.orbit.active(1000) == cloud, "Failed save leaked a refund");
        check(c.finishRetirement(node, stock, 1000, () -> true) && !c.finishRetirement(node, stock, 1000, () -> true)
                && stock.structureParts == 317 && stock.prefabs == 2 && stock.maintenancePacks == 1 && stock.deployedSails() == 32
                && stock.orbit.active(1000) == cloud + 30.5 && c.nextNode() == -1 && c.node(9, 4) != null, "Retirement settlement was not unique");
        projects = reload(projects);
        stock = projects.flights(4);
        check(projects.construction(4).node(8, 4) == null && projects.sphere(4).getNodeLevel(8, 4) == 0
                && projects.sphere(4).getAbsorbedSails(8, 4) == 0 && stock.structureParts == 317 && stock.orbit.active(1000) == cloud + 30.5,
                "Retired node or inventory changed on restart");
        stock.settle(id, 100, 1000, true);
        check(stock.structureParts == 317 + 3 * DysonFlights.PARTS_PER_CRATE, "Retirement cancelled unrelated star cargo");
    }

    private static final class NodeWorld extends World {
        final Map<ChunkCoordinates, Integer> blocks = new HashMap<>();
        boolean occupied;
        NodeWorld() {
            super(null, "node", new WorldProviderSurface(), new WorldSettings(1, WorldSettings.GameType.SURVIVAL, false, false, WorldType.DEFAULT), null);
        }
        @Override public Block getBlock(int x, int y, int z) {
            Integer kind = blocks.get(new ChunkCoordinates(x, y, z));
            if (kind == null) return Blocks.air;
            if (kind < 0) return Blocks.chest;
            return kind < DysonLayout.LINK_TERMINAL ? DysonNodeBlock.INSTANCE : DysonNodeBlock.TRANSIT;
        }
        @Override public int getBlockMetadata(int x, int y, int z) {return blocks.get(new ChunkCoordinates(x, y, z)) & 15;}
        @Override public boolean setBlockToAir(int x, int y, int z) {return blocks.remove(new ChunkCoordinates(x, y, z)) != null;}
        @Override public TileEntity getTileEntity(int x, int y, int z) {return null;}
        @Override public boolean blockExists(int x, int y, int z) {return true;}
        @Override public List getEntitiesWithinAABB(Class type, AxisAlignedBB box) {return occupied ? Collections.singletonList(null) : Collections.emptyList();}
        @Override public ChunkCoordinates getSpawnPoint() {return new ChunkCoordinates(0, 64, 0);}
        @Override protected IChunkProvider createChunkProvider() {return null;}
        @Override protected int func_152379_p() {return 0;}
        @Override public Entity getEntityByID(int id) {return null;}
    }

    private static NBTTagCompound serialize(NBTTagCompound tag) throws IOException {
        return CompressedStreamTools.func_152457_a(CompressedStreamTools.compress(tag), net.minecraft.nbt.NBTSizeTracker.field_152451_a);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
