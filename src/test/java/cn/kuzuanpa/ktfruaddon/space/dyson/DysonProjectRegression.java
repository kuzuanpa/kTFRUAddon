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
        checkFlightRecovery();
        checkParallelSailArrivals();
        checkIndependentCloud();
        checkFlightPermissionsAndSurvey();
        checkOrbitalConstructionCargo();
        checkAssemblyOrder();
        checkStellarLayoutAndCoverage();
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
        check(ledger.settle(id, 419, true).state() == DysonFlights.State.IN_FLIGHT, "Delivery beat scheduled arrival");
        check(ledger.settle(id, 420, true).state() == DysonFlights.State.DELIVERED, "Restart lost a flight");
        check(ledger.settle(id, 420, true) == ledger.get(id) && ledger.orbit.active(420) == 128, "Duplicate receipt deployed cargo twice");

        long returning = ledger.reserve(batch, 0).id;
        check(ledger.launch(station, returning, 450) && ledger.cancel(ledger.get(returning), 480), "In-flight return request failed");
        ledger = reloadFlights(ledger);
        check(ledger.settle(returning, 510, true).state() == DysonFlights.State.RETURNED, "Return did not finish after restart");
        DysonFlights.Handoff refund = ledger.output(station, operator, 0, 5, 80, 5);
        check(refund.cargo == DysonFlights.SAIL && refund.count == 4, "Return lost cargo");
        ledger.collect(refund);
        check(ledger.output(station, operator, 0, 5, 80, 5) == null, "In-flight return refunded spent propellant");

        DysonFlights.Handoff probe = new DysonFlights.Handoff(UUID.randomUUID(), station, operator, research, 0,
                DysonFlights.PROBE, 1, 1, 0, 5, 80, 5, 220);
        long probeId = ledger.reserve(probe, 510).id;
        check(ledger.launch(station, probeId, 510), "Probe launch failed");
        ledger.settle(probeId, 730, true);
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
        DysonProjects projects = new DysonProjects("test");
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
        check(flights.inTransit() == 4 && flights.activeSails(1019) == 0, "Solar sails appeared before their flight arrived");
        check(flights.tick(1020, true, 64) == 63 && flights.orbit.publish(1020), "Arrival did not refresh the stellar cloud");
        DysonCloud cloud = new DysonCloud().readFromNBT(projects.snapshot(star).getCompoundTag("cloud"));
        check(cloud.count == 128 && !projects.snapshot(9).hasKey("cloud"), "The first batch did not appear around its own star");
        check(flights.tick(1620, true, 64) == 61 && flights.tick(1620, true, 64) == 64, "Remaining arrivals were lost or repeated");
        check(flights.inTransit() == 0 && flights.deployedSails() == 512, "Parallel flights did not settle exactly once");
        for (long id : ids) check(projects.receipt(star, id) != null, "A solar sail flight did not deliver");
    }

    private static void checkIndependentCloud() throws IOException {
        DysonOrbit coast = new DysonOrbit();
        coast.launch(1000, 400);
        coast.resolve(1000, 1000, 600, 740);
        check(Math.abs(coast.active(2200) - 1000 / Math.E) < 1e-8, "Delayed settlement changed the batch's age");
        double first = coast.takeDirectLight(740, 6000);
        double second = coast.takeDirectLight(740, 6000);
        check(first == 6000 && first + second == DysonOrbit.DIRECT_CAPACITY, "Receivers spent the same light budget twice");
        check(coast.takeDirectLight(740, 1) == 0 && coast.takeDirectLight(741, 1) == 1, "Beam budget did not reset by tick");

        DysonOrbit steady = new DysonOrbit();
        double total = 0;
        int arrivals = 8000;
        for (int tick = 200; tick <= 16000; tick++) {
            if (tick % 200 == 0) {
                steady.launch(128, tick);
                steady.resolve(128, 128, tick, tick);
            }
            if (tick > arrivals) total += steady.active(tick);
        }
        double expected = 128.0 / 200 * DysonOrbit.LIFETIME;
        check(Math.abs(total / 8000 - expected) < expected * 0.02, "Sustained replenishment disagrees with F × lifetime");
        DysonOrbit restored = new DysonOrbit();
        restored.load(serialize(steady.save()));
        check(restored.active(16000) == steady.active(16000), "Reload changed fractional sail inventory");
        NBTTagCompound summary = new NBTTagCompound();
        restored.summarize(summary, 16200);
        check(summary.getDouble("rate") < 12.8 && summary.getDouble("success") == 1.0, "Statistics ignored stopped time");

        NBTTagCompound legacy = new NBTTagCompound();
        legacy.setLong("deployed", 300);
        NBTTagList sectors = new NBTTagList();
        for (int i = 1; i <= 2; i++) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setInteger("index", i);
            entry.setLong("settled", i * 300);
            entry.setDouble("active", i * 100);
            sectors.appendTag(entry);
        }
        legacy.setTag("sectors", sectors);
        restored.load(serialize(legacy));
        double expectedLegacy = 100 * Math.exp(-600 / DysonOrbit.LIFETIME) + 200 * Math.exp(-300 / DysonOrbit.LIFETIME);
        check(Math.abs(restored.active(900) - expectedLegacy) < 1e-8 && restored.deployed() == 300,
                "Merging old sectors reset their age or lost their deployment totals");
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
        check(!ledger.recordSurvey(research, 301, 100, 0), "A receiver with no usable output recorded field measurements");
        check(ledger.recordSurvey(research, 301, 100, 80), "Field measurements were not registered");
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
        check(!ledger.recordSurvey(research, 302, 100, 80) && ledger.recordSurvey(research, 1600, 100, 80)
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
        check(ledger.settle(id, 399, true).state() == DysonFlights.State.IN_FLIGHT && ledger.structureParts == 0,
                "Structural parts credited before arrival");
        ledger.settle(id, 400, true);
        ledger = reloadFlights(ledger);
        ledger.settle(id, 401, true);
        check(ledger.structureParts == 128 && ledger.orbit.active(401) == 0, "Structural crates converted or credited twice");

        DysonFlights.Handoff kit = new DysonFlights.Handoff(UUID.randomUUID(), station, operator, research, 0,
                DysonFlights.PREFAB, 1, 1, 0, 5, 80, 5, 200);
        id = ledger.reserve(kit, 401).id;
        check(ledger.launch(station, id, 601), "Prefab could not depart");
        ledger.settle(id, 801, false);
        DysonFlights.Handoff refund = ledger.output(station, operator, 0, 5, 80, 5);
        check(ledger.prefabs == 0 && refund != null && refund.cargo == DysonFlights.PREFAB && refund.count == 1,
                "Lost target did not return the prefab");
    }

    private static void checkAssemblyOrder() {
        DysonProjects projects = new DysonProjects("test");
        UUID owner = UUID.randomUUID(), station = UUID.randomUUID();
        int star = 4, width = DysonConstruction.width();
        check(projects.edit(star, owner, true, 0, CREATE, 0, 0, 0, 0, false) == OK, "Missing construction sphere");
        check(projects.edit(star, owner, true, 1, SET_NODE, 8, 4, 2, 0, false) == OK
                && projects.edit(star, owner, true, 2, SET_NODE, 0, 4, 2, 0, false) == OK
                && projects.edit(star, owner, true, 3, SET_NODE, 8, 3, 3, 1, false) == OK, "Blueprint setup failed");
        check(projects.constructionView(star, station).getInteger("assemblyNode") == 4 * width,
                "The first eligible blueprint depended on editing order");
        check(projects.work(star, station, 0, (id, batch) -> DysonProjects.AssemblyState.NO_ENERGY) == DysonProjects.AssemblyState.NO_CARGO,
                "Automatic assembly did not wait for its orbital stock");
        DysonConstruction construction = projects.construction(star);
        DysonConstruction.Node first = new DysonConstruction.Node(4 * width, 2, station, owner, UUID.randomUUID());
        construction.nodes.put(first.index, first);
        construction.building = first;
        UUID nextStation = UUID.randomUUID();
        check(projects.constructionView(star, nextStation).getBoolean("canResume")
                && projects.work(star, nextStation, 0, (id, batch) -> DysonProjects.AssemblyState.NO_ENERGY) == DysonProjects.AssemblyState.IDLE,
                "A second station skipped an active node");
        first.accepted = true;
        construction.building = null;
        check(projects.constructionView(star, station).getInteger("assemblyNode") == 4 * width + 8,
                "Automatic assembly did not advance to the next planned node");
    }

    private static void checkStellarLayoutAndCoverage() throws IOException {
        int width = DysonConstruction.width();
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
        DysonConstruction construction = new DysonConstruction();
        construction.layout = layout;
        DysonConstruction.Node node = new DysonConstruction.Node(index, 2, station, research, UUID.randomUUID());
        node.paid = 12;
        node.cursor = 192;
        construction.nodes.put(index, node);
        construction.building = node;
        DysonConstruction loaded = new DysonConstruction();
        loaded.load(serialize(construction.save()));
        node = loaded.building;
        check(node != null && node.paid == 12 && node.cursor == 0 && node.station.equals(station) && !node.open(),
                "Interrupted work lost its reserved batches or reopened before validation");

        DysonSphere sphere = new DysonSphere((byte) 0);
        check(DysonLayout.coverageOwner(sphere, 4 * width + 7) == index
                && DysonLayout.coverageOwner(sphere, 4 * width + 15) == 4 * width,
                "Coverage samples did not use the compact index or longitude seam");
        loaded.updateCoverage(sphere);
        check(loaded.share(index) == 0, "Unaccepted work collected sails");
        DysonOrbit orbit = new DysonOrbit();
        orbit.resolve(100, 100, 10, 10);
        check(orbit.takeDirectLight(10, 500, loaded) == 500, "The cloud could not send before acceptance");
        node.accepted = node.healthy = node.running = true;
        loaded.updateCoverage(sphere);
        check(loaded.share(index) > 0 && loaded.uncoveredShare() + loaded.share(index) == 1
                && orbit.takeDirectLight(10, 10000, loaded) == 1100, "Mid-tick topology change duplicated light");
        double direct = orbit.active(11) * DysonOrbit.LIGHT_PER_SAIL * loaded.uncoveredShare();
        check(Math.abs(orbit.takeDirectLight(11, 10000, loaded) - direct - DysonOrbit.DIRECT_CAPACITY) < 1e-8,
                "The cloud and node did not use their shares and caps");
        node.running = false;
        loaded.updateCoverage(sphere);
        check(orbit.takeDirectLight(11, 10000, loaded) == 0, "Stopped node handed out a second budget in one tick");
        check(Math.abs(orbit.takeDirectLight(12, 10000, loaded) - orbit.active(12) * DysonOrbit.LIGHT_PER_SAIL) < 1e-8
                && loaded.share(index) == 0, "Stopping the node lost its independent cloud supply");
    }

    private static NBTTagCompound serialize(NBTTagCompound tag) throws IOException {
        return CompressedStreamTools.func_152457_a(CompressedStreamTools.compress(tag), net.minecraft.nbt.NBTSizeTracker.field_152451_a);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
