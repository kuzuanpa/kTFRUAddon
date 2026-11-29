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
        checkIndependentCloud();
        checkFlightPermissionsAndSurvey();
        checkOrbitalConstructionCargo();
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
                DysonFlights.SAIL, 4, 4, 64, 0, 5, 80, 5, 220);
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
                DysonFlights.PROBE, 1, 1, 64, 0, 5, 80, 5, 220);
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

    private static void checkIndependentCloud() throws IOException {
        int sector = DysonOrbit.index(7, DysonOrbit.DEFAULT_ROW);
        DysonOrbit coast = new DysonOrbit();
        coast.launch(sector, 1000, 400);
        coast.resolve(sector, 1000, 1000, 600, 740);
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
                steady.launch(sector, 128, tick);
                steady.resolve(sector, 128, 128, tick, tick);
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
        int sector = DysonOrbit.index(1, 2);
        ledger.orbit.launch(sector, 128, 200);
        ledger.orbit.resolve(sector, 128, 128, 300, 300);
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
                DysonFlights.STRUCTURE, 4, 4, 72, 0, 5, 80, 5, 200);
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
                DysonFlights.PREFAB, 1, 1, 72, 0, 5, 80, 5, 200);
        id = ledger.reserve(kit, 401).id;
        check(ledger.launch(station, id, 601), "Prefab could not depart");
        ledger.settle(id, 801, false);
        DysonFlights.Handoff refund = ledger.output(station, operator, 0, 5, 80, 5);
        check(ledger.prefabs == 0 && refund != null && refund.cargo == DysonFlights.PREFAB && refund.count == 1,
                "Lost target did not return the prefab");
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
        int sector = DysonOrbit.index(7, 4); // The centre just west of the node on the half-turn.
        check(DysonLayout.sectorOwner(sphere, sector) == index
                && DysonLayout.sectorOwner(sphere, DysonOrbit.index(15, 4)) == 4 * width,
                "Sector centres did not use the compact index or longitude seam");
        loaded.updateCoverage(sphere);
        check(loaded.coverage[sector] == -1, "Unaccepted work collected sails");
        DysonOrbit orbit = new DysonOrbit();
        orbit.resolve(sector, 100, 100, 10, 10);
        check(orbit.takeDirectLight(10, 500, loaded) == 500, "Independent sector could not send before acceptance");
        node.accepted = node.healthy = node.running = true;
        loaded.updateCoverage(sphere);
        check(loaded.coverage[sector] == index && orbit.collected(10, loaded.coverage, index) == 100
                && orbit.takeDirectLight(10, 10000, loaded) == 1100, "Mid-tick topology change duplicated light");
        check(orbit.takeDirectLight(11, 10000, loaded) == DysonOrbit.DIRECT_CAPACITY, "Node did not own its capped combined budget");
        node.running = false;
        loaded.updateCoverage(sphere);
        check(orbit.takeDirectLight(11, 10000, loaded) == 0, "Stopped node handed out a second budget in one tick");
        check(Math.abs(orbit.takeDirectLight(12, 10000, loaded) - orbit.active(12) * DysonOrbit.LIGHT_PER_SAIL) < 1e-8
                && loaded.coverage[sector] == -1, "Stopping the node lost its independent cloud supply");
    }

    private static NBTTagCompound serialize(NBTTagCompound tag) throws IOException {
        return CompressedStreamTools.func_152457_a(CompressedStreamTools.compress(tag), net.minecraft.nbt.NBTSizeTracker.field_152451_a);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
