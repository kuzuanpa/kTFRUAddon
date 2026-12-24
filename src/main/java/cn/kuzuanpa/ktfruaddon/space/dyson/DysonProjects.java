package cn.kuzuanpa.ktfruaddon.space.dyson;

import cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere.DysonDockingStation;
import cpw.mods.fml.common.FMLLog;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.function.LongSupplier;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.util.Constants.NBT;
import zmaster587.advancedRocketry.api.IAtmosphere;
import zmaster587.advancedRocketry.api.dimension.solar.StellarBody;
import zmaster587.advancedRocketry.api.stations.DysonCloud;
import zmaster587.advancedRocketry.api.stations.DysonSphere;
import zmaster587.advancedRocketry.atmosphere.AtmosphereHandler;
import zmaster587.advancedRocketry.atmosphere.AtmosphereTypes;
import zmaster587.advancedRocketry.dimension.DimensionManager;
import zmaster587.advancedRocketry.network.PacketStellarInfo;
import zmaster587.libVulpes.network.PacketHandler;

/** Server-side ledger shared by every dimension. AR receives detached display snapshots. */
public final class DysonProjects extends WorldSavedData {
    private static final String NAME = "ktfru_dyson_projects";
    private static final int FORMAT = 1;
    public static final byte FIRST_SIZE = 0;
    // Matches AR's DysonSphereGeometry.fillFraction: 512 sails per level make the panel opaque.
    public static final int SAILS_PER_LEVEL = 512;

    public enum Operation {SELECT, CREATE, SET_NODE, CLEAR_NODE, ARM_RETIRE, RETIRE, BIND, QUEUE, CANCEL, COLLECT, CONFIGURE, RESUME_ASSEMBLY, TOGGLE_NODE, DEPART, REPAIR,
        CANCEL_REPAIR, SET_PRIORITY, ARM_RETIRE_NODE, RETIRE_NODE}
    public enum Result {OK, NO_STAR, NO_RESEARCH, NO_PERMISSION, STALE, INVALID, HAS_CONSTRUCTION, CONFIRM, CAPACITY, BUSY, NO_CARGO, NO_FUEL, NO_OUTPUT, HANDOFF, NO_LANDING, NO_ENERGY,
        OCCUPIED, NOT_EMPTY, NO_WORLD}

    private final Map<Integer, Project> projects = new TreeMap<>();
    private int lastFlightStar = Integer.MIN_VALUE;
    private final Map<Integer, StellarBody> publishedStars = new HashMap<>();
    private final Set<Integer> changedBlueprints = new HashSet<>();
    private final Map<UUID, Integer> telemetryTargets = new HashMap<>();
    private final DysonDocking docking = new DysonDocking();
    private final LongSupplier sailClock;
    private long clock;
    private boolean initialized;

    public DysonProjects(String name) {this(name, System::currentTimeMillis);}

    DysonProjects(String name, LongSupplier sailClock) {
        super(name);
        this.sailClock = sailClock;
    }

    public static DysonProjects get() {
        MinecraftServer server = MinecraftServer.getServer();
        WorldServer overworld = server == null ? null : server.worldServerForDimension(0);
        if (overworld == null) return null;
        DysonProjects data = (DysonProjects) overworld.loadItemData(DysonProjects.class, NAME);
        if (data == null) {
            data = new DysonProjects(NAME);
            overworld.setItemData(NAME, data);
        }
        return data;
    }

    public static void configure(Configuration config) {
        DysonOrbit.configure(config); DysonThermal.configure(config); DysonLightBudget.configure(config);
    }
    public static void registerConstruction() {
        DysonNodeBlock.register();
        DysonWorkChunks.register();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new DysonProtection());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new DysonLifeSupport());
    }

    public static void unregisterStellarDimensions() {DysonLayout.unregisterDimensions();}

    public void restoreStellarDimensions() {
        for (Map.Entry<Integer, Project> entry : projects.entrySet()) {
            DysonLayout layout = entry.getValue().construction.layout;
            if (layout != null) DysonLayout.restoreDimension(entry.getKey(), layout.dimension);
        }
    }

    public boolean isReady() {return initialized;}
    public long clock() {return clock;}
    public long activeSails(int star) {
        Project project = projects.get(star);
        return project == null ? 0 : Math.round(project.flights.orbit.active(sailClock.getAsLong()) + project.construction.absorbedSails());
    }
    public long revision(int starId) {
        Project project = projects.get(starId);
        return project == null ? 0 : project.revision;
    }

    public boolean canPlan(int starId, UUID player) {
        Project project = projects.get(starId);
        return project == null || project.owner == null || project.owner.equals(player) || project.planners.contains(player);
    }

    public boolean canRetire(int starId, UUID player) {
        Project project = projects.get(starId);
        return project != null && project.construction.sphere != null && (project.owner == null || project.owner.equals(player));
    }

    public boolean grantPlanning(int starId, UUID owner, UUID player, boolean grant) {
        Project project = projects.get(starId);
        if (project == null || !owner.equals(project.owner) || owner.equals(player)) return false;
        boolean changed = grant ? project.planners.add(player) : project.planners.remove(player);
        if (changed) {
            ++project.revision;
            markDirty();
        }
        return true;
    }

    public boolean canLaunch(int starId, UUID player) {
        Project project = projects.get(starId);
        return player != null && (project == null || project.owner == null || project.owner.equals(player)
                || project.launchers.contains(player));
    }

    public boolean grantLaunch(int starId, UUID owner, UUID player, boolean grant) {
        Project project = projects.get(starId);
        if (project == null || !owner.equals(project.owner) || owner.equals(player)) return false;
        if (grant ? project.launchers.add(player) : project.launchers.remove(player)) changed(project);
        return true;
    }

    public Result bind(int starId, UUID player, long revision) {
        if (!canLaunch(starId, player)) return Result.NO_PERMISSION;
        if (revision != revision(starId)) return Result.STALE;
        Project project = projects.computeIfAbsent(starId, key -> new Project());
        if (project.owner == null) {
            project.owner = player;
            changed(project);
        }
        return Result.OK;
    }

    void setTelemetryTarget(UUID tree, int starId) {
        if (telemetryTargets.putIfAbsent(tree, starId) == null) markDirty();
    }

    boolean matchesTelemetryStar(UUID tree, int starId) {return telemetryTargets.getOrDefault(tree, starId) == starId;}

    public DysonFlights flights(int starId) {
        Project project = projects.get(starId);
        return project == null ? null : project.flights;
    }

    public DysonFlights.Handoff handoff(int starId, UUID station) {
        DysonFlights flights = flights(starId);
        return flights == null ? null : flights.handoffs.get(station);
    }

    public Result reserve(int starId, UUID station, UUID operator, int cargo, int count, int fuel,
                          int dimension, int x, int y, int z, int travel) {
        return reserve(starId, station, operator, cargo, count, fuel, dimension, x, y, z, travel, DysonOrbit.DEFAULT_SECTOR);
    }

    public Result reserve(int starId, UUID station, UUID operator, int cargo, int count, int fuel,
                          int dimension, int x, int y, int z, int travel, int sector) {
        if (sector < 0 || sector >= DysonOrbit.SECTORS) return Result.INVALID;
        if (!canLaunch(starId, operator)) return Result.NO_PERMISSION;
        if (count < 1 || travel < 1
                || (cargo != DysonFlights.PROBE && cargo != DysonFlights.SAIL && !DysonFlights.constructionCargo(cargo))
                || count > (cargo == DysonFlights.PROBE ? 1 : DysonFlights.CRATES) || fuel != count) return Result.INVALID;
        Project project = projects.get(starId);
        if (project == null || project.owner == null) return Result.INVALID;
        DysonFlights flights = project.flights;
        if (flights.handoffs.containsKey(station) || flights.pendingOrder(station)) return Result.BUSY;
        if (flights.full()) return Result.CAPACITY;
        DysonFlights.Handoff batch = new DysonFlights.Handoff(UUID.randomUUID(), station, operator, project.owner, 0,
                cargo, count, fuel, dimension, x, y, z, travel);
        batch.sector = sector;
        return startHandoff(project, batch);
    }

    public Result collect(int starId, UUID station, UUID operator, boolean canCollectAcceptance, int dimension, int x, int y, int z) {
        if (!canLaunch(starId, operator)) return Result.NO_PERMISSION;
        Project project = projects.get(starId);
        if (project == null) return Result.INVALID;
        if (project.flights.handoffs.containsKey(station)) return Result.BUSY;
        DysonFlights.Handoff batch = project.flights.output(station, operator, dimension, x, y, z);
        if (batch == null && canCollectAcceptance) {
            for (DysonConstruction.Node node : project.construction.nodes.values()) {
                if (!node.accepted || node.retiring || node.receipt != null || project.flights.hasNodeHandoff(node.index)) continue;
                batch = new DysonFlights.Handoff(UUID.randomUUID(), station, operator, node.research,
                        DysonFlights.nodeReceiptId(node.index), DysonFlights.ACCEPTANCE, 1, 0, dimension, x, y, z, 0);
                break;
            }
        }
        if (batch == null && canCollectAcceptance) {
            for (DysonConstruction.Node node : project.construction.nodes.values()) {
                if (!node.open() || node.type != 2 || !node.residence.ready() || node.residence.receipt != null
                        || project.flights.hasNodeHandoff(node.index)) continue;
                batch = new DysonFlights.Handoff(UUID.randomUUID(), station, operator, node.research,
                        DysonFlights.nodeReceiptId(node.index), DysonFlights.RESIDENCE, 1, 0, dimension, x, y, z, 0);
                break;
            }
        }
        return batch == null ? Result.NO_OUTPUT : startHandoff(project, batch);
    }

    private Result startHandoff(Project project, DysonFlights.Handoff batch) {
        project.flights.startHandoff(batch);
        if (!checkpoint()) {
            project.flights.clearHandoff(batch);
            return Result.HANDOFF;
        }
        changed(project);
        return Result.OK;
    }

    public boolean finishHandoff(int starId, DysonFlights.Handoff batch) {
        Project project = projects.get(starId);
        if (project == null || project.flights.handoffs.get(batch.station) != batch) return false;
        if (batch.cargo == DysonFlights.RESIDENCE) project.construction.nodes.get(batch.acceptanceNode()).residence.receipt = batch.id;
        else if (batch.cargo == DysonFlights.ACCEPTANCE) project.construction.nodes.get(batch.acceptanceNode()).receipt = batch.id;
        else if (batch.output()) project.flights.collect(batch);
        else project.flights.reserve(batch, clock);
        project.flights.clearHandoff(batch);
        changed(project);
        return checkpoint();
    }

    public boolean confirmHandoffSave() {return checkpoint();}

    /** Write-ahead checkpoint using the same storage file and envelope as MapStorage. */
    private boolean checkpoint() {
        WorldServer overworld = MinecraftServer.getServer().worldServerForDimension(0);
        File target = overworld.getSaveHandler().getMapFileFromName(NAME);
        File temporary = new File(target.getParentFile(), target.getName() + ".pending");
        NBTTagCompound data = new NBTTagCompound(), root = new NBTTagCompound();
        writeToNBT(data);
        root.setTag("data", data);
        try {
            overworld.checkSessionLock();
            try (FileOutputStream out = new FileOutputStream(temporary)) {
                CompressedStreamTools.writeCompressed(root, new FilterOutputStream(out) {
                    @Override public void close() throws IOException {flush();}
                });
                out.getFD().sync();
            }
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (Exception e) {
            FMLLog.warning("Cannot checkpoint Dyson project handoff: %s", e.toString());
            return false;
        }
    }

    public void updateStationSettings(int starId) {
        Project project = projects.get(starId);
        if (project != null) changed(project);
    }

    public boolean launch(int starId, UUID station, long id) {
        Project project = projects.get(starId);
        if (project == null || !project.flights.launch(station, id, clock)) return false;
        changed(project);
        return true;
    }

    public Result cancel(int starId, UUID requester, UUID station, long revision, long id) {
        if (!canLaunch(starId, requester)) return Result.NO_PERMISSION;
        if (revision != revision(starId)) return Result.STALE;
        Project project = projects.get(starId);
        DysonFlights.Flight flight = project == null ? null : project.flights.get(id);
        if (flight == null || !flight.station.equals(station) || !project.flights.cancel(flight, clock)) return Result.INVALID;
        changed(project);
        return Result.OK;
    }

    public void removeStation(int starId, UUID station) {
        Project project = projects.get(starId);
        DysonFlights.Flight flight = project == null ? null : project.flights.preparing(station);
        if (flight != null && project.flights.cancel(flight, clock)) changed(project);
    }

    public DysonFlights.Flight receipt(int starId, long id) {
        DysonFlights flights = flights(starId);
        DysonFlights.Flight flight = flights == null ? null : flights.get(id);
        return flight != null && flight.state() == DysonFlights.State.DELIVERED ? flight : null;
    }

    public void recordSurvey(int starId, double light, long receivedEu) {
        Project project = projects.get(starId);
        if (project != null && project.owner != null && project.flights.recordSurvey(project.owner, clock, sailClock.getAsLong(),
                project.construction.absorbedSails(), light, receivedEu)) changed(project);
    }

    public boolean hasSurvey(int starId, UUID batch) {
        DysonFlights flights = flights(starId);
        return flights != null && flights.hasSurvey(batch);
    }

    public double takeLight(int starId, int distance, double receivedCapacity) {
        DysonFlights flights = flights(starId);
        if (flights == null || receivedCapacity <= 0) return 0;
        double link = DysonOrbit.linkEfficiency(distance);
        if (link <= 0) return 0;
        Project project = projects.get(starId);
        return project.light.remote(clock, sailClock.getAsLong(), flights.orbit, project.construction, receivedCapacity, distance);
    }

    public static long sailLifetimeMillis() {return DysonOrbit.sailLifetimeMillis();}
    public static double conversionEfficiency() {return DysonOrbit.conversion();}
    public static double receiverLightLimit(int distance) {return DysonOrbit.directCapacity() * DysonOrbit.linkEfficiency(distance);}

    public NBTTagCompound snapshot(int starId) {
        Project project = projects.get(starId);
        NBTTagCompound tag = new NBTTagCompound();
        if (project != null) {
            DysonConstruction construction = project.construction;
            updateAbsorbedSails(project);
            if (construction.sphere != null) {
                tag.setTag("sphere", construction.sphere.writeToNBT());
                tag.setTag("nodeTypes", nodeTypes(construction));
            }
            long sailTime = sailClock.getAsLong();
            DysonCloud cloud = displayCloud(project, sailTime);
            if (cloud != null) tag.setTag("cloud", cloud.writeToNBT());
            if (construction.sphere != null || project.flights.structureParts > 0 || project.flights.prefabs > 0) summarizeConstruction(project, tag);
            if (construction.sphere != null || project.flights.deployedSails() > 0) {
                double light = project.flights.orbit.active(sailTime) * DysonOrbit.lightPerSail(), storedHeat = 0;
                for (DysonConstruction.Node node : construction.nodes.values()) {
                    light += construction.lightProduction(node);
                    storedHeat += node.thermal.stored();
                }
                tag.setDouble("totalLight", light);
                tag.setDouble("storedHeat", storedHeat);
                project.summarizePower(clock, tag);
                project.light.summarize(clock, tag);
            }
        }
        return tag;
    }

    public Result edit(int starId, UUID player, boolean researched, long expectedRevision, Operation operation,
                       int x, int y, int level, int type, boolean confirmed) {
        if (!researched) return Result.NO_RESEARCH;
        if (!canPlan(starId, player)) return Result.NO_PERMISSION;
        if (expectedRevision != revision(starId)) return Result.STALE;
        Project project = projects.get(starId);
        DysonSphere sphere = project == null ? null : project.construction.sphere;

        switch (operation) {
            case CREATE:
                if (sphere != null || !DysonSphere.isValidSize(level)) return Result.INVALID;
                if (project == null) {
                    project = new Project();
                    projects.put(starId, project);
                }
                project.replaceBlueprint(new DysonSphere((byte) level));
                break;
            case SET_NODE:
            case CLEAR_NODE:
                if (sphere == null || DysonSphere.getMinimumDysonSphereNodeLevel(sphere.size, x, y) < 1) return Result.INVALID;
                if (project.construction.nodes.containsKey(DysonSphere.gridIndex(sphere.size, x, y)) || sphere.getNodeBuildingProgress(x, y) > 0) return Result.HAS_CONSTRUCTION;
                if (operation == Operation.CLEAR_NODE) {
                    level = type = 0;
                } else if (!DysonSphere.isValidBlueprint(sphere.size, x, y, level, type)) {
                    return Result.INVALID;
                }
                if (sphere.getNodeLevel(x, y) == level && sphere.getNodeType(x, y) == type) return Result.OK;
                sphere.updateNode(x, y, level, type, 0);
                break;
            case ARM_RETIRE:
            case RETIRE:
                if (sphere == null) return Result.INVALID;
                if (!canRetire(starId, player)) return Result.NO_PERMISSION;
                if (!project.construction.nodes.isEmpty()) return Result.HAS_CONSTRUCTION;
                for (int[] row : sphere.nodesBuildingProgress) {
                    for (int progress : row) if (progress > 0) return Result.HAS_CONSTRUCTION;
                }
                if (operation == Operation.ARM_RETIRE || !confirmed) return Result.CONFIRM;
                project.replaceBlueprint(null);
                break;
            default:
                return Result.INVALID;
        }

        if (project.owner == null) project.owner = player;
        changedBlueprints.add(starId);
        changed(project);
        return Result.OK;
    }

    private void changed(Project project) {
        ++project.revision;
        markDirty();
    }

    private boolean commitService(Project project) {
        ++project.revision;
        if (checkpoint()) {
            markDirty();
            return true;
        }
        --project.revision;
        return false;
    }

    public void tick() {
        ++clock;
        if (!projects.isEmpty()) markDirty();
        DimensionManager dimensions = DimensionManager.getInstance();
        long sailTime = sailClock.getAsLong();
        boolean sailsArrived = tickFlights(dimensions, sailTime);
        for (Project project : projects.values()) {
            project.construction.expireWorkChunks(clock);
            for (DysonConstruction.Node node : project.construction.nodes.values()) {
                node.thermal.settleNode(clock, node.level, node.type, node.collecting());
            }
        }
        if (clock % 20 == 0) {
            for (Map.Entry<Integer, Project> entry : projects.entrySet()) {
                int star = entry.getKey();
                DysonConstruction construction = entry.getValue().construction;
                if (construction.layout == null) continue;
                WorldServer world = DysonLayout.world(star, construction.layout.dimension, false);
                if (world != null && world.provider.dimensionId == construction.layout.dimension) {
                    DysonConstruction.Node damaged = construction.audit(world);
                    if (damaged != null) damageNode(star, damaged);
                }
            }
        }
        MinecraftServer server = MinecraftServer.getServer();
        if (server != null) {
            for (Object entry : new ArrayList<>(server.getConfigurationManager().playerEntityList)) {
                docking.tick(this, (EntityPlayerMP) entry);
            }
        }
        if (initialized && !sailsArrived && clock % 20 != 0) return;
        initialized = true;
        publishedStars.keySet().retainAll(dimensions.getStarIds());
        for (StellarBody star : dimensions.getStars()) {
            int id = star.getId();
            boolean newStarObject = publishedStars.put(id, star) != star;
            if (newStarObject && !projects.containsKey(id)) importBlueprint(star);
            Project project = projects.get(id);
            boolean cloudChanged = project != null && project.flights.orbit.publish(sailTime);
            if (project != null) updateAbsorbedSails(project);
            DysonSphere sphere = project == null ? null : project.construction.sphere;
            boolean sailsChanged = sphere != null && (star.dysonSphere == null
                    || !Arrays.deepEquals(sphere.nodesAbsorbedSails, star.dysonSphere.nodesAbsorbedSails));
            if (!newStarObject && !changedBlueprints.contains(id) && !cloudChanged && !sailsChanged) continue;
            boolean hadSnapshot = star.dysonSphere != null || star.dysonCloud != null;
            star.dysonSphere = sphere == null ? null : new DysonSphere().readFromNBT(sphere.writeToNBT());
            star.dysonCloud = project == null ? null : displayCloud(project, sailTime);
            if (hadSnapshot || star.dysonSphere != null || star.dysonCloud != null) {
                PacketHandler.sendToAll(new PacketStellarInfo(id, star));
            }
        }
        changedBlueprints.clear();
    }

    private boolean tickFlights(DimensionManager dimensions, long sailTime) {
        if (projects.isEmpty()) return false;
        List<Integer> keys = new ArrayList<>(projects.keySet());
        int start = Collections.binarySearch(keys, lastFlightStar);
        start = start < 0 ? -start - 1 : start + 1;
        int budget = 64;
        boolean sailsArrived = false;
        for (int offset = 0; offset < keys.size() && budget > 0; offset++) {
            int id = keys.get((start + offset) % keys.size());
            Project project = projects.get(id);
            long deployed = project.flights.deployedSails();
            int remaining = project.flights.tick(clock, sailTime, dimensions.getStar(id) != null, budget);
            if (deployed != project.flights.deployedSails()) {
                project.construction.absorbSails(project.flights.orbit, sailTime);
                sailsArrived = true;
            }
            if (remaining != budget) changed(project);
            budget = remaining;
            lastFlightStar = id;
            if (clock % 20 == 0 && MinecraftServer.getServer() != null) {
                project.flights.cancelMissingStations(id, this);
            }
        }
        return sailsArrived;
    }

    private void updateAbsorbedSails(Project project) {
        DysonSphere sphere = project.construction.sphere;
        if (sphere == null) return;
        for (int y = 0; y < sphere.nodesAbsorbedSails.length; y++) for (int x = 0; x < sphere.nodesAbsorbedSails[y].length; x++) {
            DysonConstruction.Node node = project.construction.node(x, y);
            sphere.setAbsorbedSails(x, y, node == null ? 0 : Math.round(node.absorbedSails));
        }
    }

    private DysonCloud displayCloud(Project project, long sailTime) {
        long active = Math.round(project.flights.orbit.active(sailTime));
        if (active == 0 && project.cloud == null) return null;
        DysonCloud cloud = new DysonCloud();
        cloud.count = active;
        if (project.cloud != null) {
            cloud.yaw = project.cloud.yaw;
            cloud.pitch = project.cloud.pitch;
        }
        return cloud;
    }

    private void importBlueprint(StellarBody star) {
        if (star.dysonSphere == null && star.dysonCloud == null) return;
        Project project = new Project();
        if (star.dysonSphere != null) {
            DysonSphere sphere = new DysonSphere().readFromNBT(star.dysonSphere.writeToNBT());
            for (int[] row : sphere.nodesBuildingProgress) Arrays.fill(row, 0);
            project.construction = new DysonConstruction(sphere);
        }
        if (star.dysonCloud != null && (star.dysonCloud.yaw != 0 || star.dysonCloud.pitch != 0)) {
            project.cloud = new DysonCloud();
            project.cloud.count = 0;
            project.cloud.yaw = star.dysonCloud.yaw;
            project.cloud.pitch = star.dysonCloud.pitch;
        }
        if (project.construction.sphere == null && project.cloud == null) return;
        projects.put(star.getId(), project);
        changed(project);
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        int format = tag.getInteger("format");
        if (format != FORMAT) throw new IllegalArgumentException("Unsupported Dyson project format " + format);
        projects.clear();
        docking.load(tag);
        telemetryTargets.clear();
        NBTTagList research = tag.getTagList("research", NBT.TAG_COMPOUND);
        for (int i = 0; i < research.tagCount(); i++) {
            NBTTagCompound entry = research.getCompoundTagAt(i);
            UUID tree = readUuid(entry, "tree");
            if (tree == null) continue;
            if (entry.hasKey("telemetryStar")) telemetryTargets.put(tree, entry.getInteger("telemetryStar"));
        }
        clock = Math.max(0, tag.getLong("clock"));
        NBTTagList list = tag.getTagList("projects", NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            Project project = new Project();
            project.revision = Math.max(1, entry.getLong("revision"));
            project.owner = readUuid(entry, "owner");
            NBTTagList planners = entry.getTagList("planners", NBT.TAG_COMPOUND);
            for (int j = 0; j < planners.tagCount(); j++) {
                UUID planner = readUuid(planners.getCompoundTagAt(j), "player");
                if (planner != null) project.planners.add(planner);
            }
            if (entry.hasKey("sphere", NBT.TAG_COMPOUND)) {
                project.construction = new DysonConstruction(new DysonSphere().readFromNBT(entry.getCompoundTag("sphere")));
            }
            NBTTagList launchers = entry.getTagList("launchers", NBT.TAG_COMPOUND);
            for (int j = 0; j < launchers.tagCount(); j++) {
                UUID launcher = readUuid(launchers.getCompoundTagAt(j), "player");
                if (launcher != null) project.launchers.add(launcher);
            }
            if (entry.hasKey("cloud", NBT.TAG_COMPOUND)) {
                project.cloud = new DysonCloud().readFromNBT(entry.getCompoundTag("cloud"));
                project.cloud.count = 0;
            }
            project.flights.load(entry.getCompoundTag("flights"));
            project.construction.load(entry.getCompoundTag("construction"));
            project.construction.absorbSails(project.flights.orbit, sailClock.getAsLong());
            projects.put(entry.getInteger("star"), project);
        }
    }

    @Override public void writeToNBT(NBTTagCompound tag) {
        tag.setInteger("format", FORMAT);
        tag.setLong("clock", clock);
        docking.save(tag);
        NBTTagList list = new NBTTagList();
        for (Map.Entry<Integer, Project> record : projects.entrySet()) {
            int starId = record.getKey();
            Project project = record.getValue();
            NBTTagCompound entry = new NBTTagCompound();
            if (project.construction.sphere != null) entry.setTag("sphere", project.construction.sphere.writeToNBT());
            if (project.cloud != null) entry.setTag("cloud", project.cloud.writeToNBT());
            entry.setTag("flights", project.flights.save());
            entry.setTag("construction", project.construction.save());
            entry.setInteger("star", starId);
            entry.setLong("revision", project.revision);
            if (project.owner != null) writeUuid(entry, "owner", project.owner);
            NBTTagList planners = new NBTTagList();
            for (UUID planner : project.planners) {
                NBTTagCompound player = new NBTTagCompound();
                writeUuid(player, "player", planner);
                planners.appendTag(player);
            }
            entry.setTag("planners", planners);
            NBTTagList launchers = new NBTTagList();
            for (UUID launcher : project.launchers) {
                NBTTagCompound player = new NBTTagCompound();
                writeUuid(player, "player", launcher);
                launchers.appendTag(player);
            }
            entry.setTag("launchers", launchers);
            list.appendTag(entry);
        }
        tag.setTag("projects", list);
        NBTTagList research = new NBTTagList();
        telemetryTargets.forEach((tree, star) -> {
            NBTTagCompound entry = new NBTTagCompound();
            writeUuid(entry, "tree", tree);
            entry.setInteger("telemetryStar", star);
            research.appendTag(entry);
        });
        tag.setTag("research", research);
    }

    DysonDocking docking() {return docking;}

    DysonConstruction construction(int star) {
        Project project = projects.get(star);
        return project == null ? null : project.construction;
    }

    public static int nodeCount(byte size) {return DysonConstruction.nodeCount(size);}
    public static double lightPerLevel(byte size) {return DysonConstruction.lightPerLevel(size);}

    public static int assemblyBatchEnergy() {return DysonConstruction.EU_PER_BATCH;}
    public static int assemblyTotal() {return DysonSchematic.forType(0, DysonSchematic.CURRENT_VERSION, DysonLayout.EXPANDED_SPACING).parts.size();}
    public int assemblyTotal(int star, UUID station) {
        DysonConstruction construction = construction(star);
        DysonConstruction.Node node = construction == null ? null : construction.building;
        return node != null && station != null && station.equals(node.station) ? construction.parts(node).size() : assemblyTotal();
    }

    public int assemblyProgress(int star, UUID station) {
        DysonConstruction construction = construction(star);
        DysonConstruction.Node node = construction == null ? null : construction.building;
        return node != null && station != null && station.equals(node.station) ? node.cursor : -1;
    }

    public NBTTagCompound constructionView(int star) {
        NBTTagCompound tag = new NBTTagCompound();
        Project project = projects.get(star);
        if (project != null) summarizeConstruction(project, tag);
        return tag;
    }

    public void writeAssemblyStatus(int star, UUID assemblyStation, NBTTagCompound tag) {
        Project project = projects.get(star);
        if (project == null) return;
        DysonConstruction construction = project.construction;
        DysonConstruction.Node building = construction.building;
        if (building != null) {
            tag.setInteger("x", building.index % construction.width);
            tag.setInteger("y", building.index / construction.width);
            tag.setInteger("progress", building.cursor);
            tag.setInteger("total", construction.parts(building).size());
            tag.setBoolean("retiring", building.retiring);
            tag.setBoolean("canResume", assemblyStation != null && !assemblyStation.equals(building.station));
        } else {
            DysonConstruction.Node repair = construction.nextRepair();
            if (repair != null) {
                tag.setInteger("x", repair.index % construction.width);
                tag.setInteger("y", repair.index / construction.width);
                tag.setInteger("repairCost", DysonConstruction.REPAIR_PARTS);
                return;
            }
            int next = construction.nextNode();
            if (next >= 0) {
                int x = next % construction.width, y = next / construction.width;
                tag.setInteger("x", x);
                tag.setInteger("y", y);
                tag.setInteger("nextCost", DysonConstruction.cost(construction.sphere.getNodeLevel(x, y), construction.sphere.getNodeType(x, y)));
            }
        }
    }

    private static NBTTagList nodeTypes(DysonConstruction construction) {
        NBTTagList types = new NBTTagList();
        int version = DysonSchematic.CURRENT_VERSION;
        for (int type = 0; type < DysonSphere.NODE_TYPE_COUNT; type++) {
            NBTTagCompound spec = new NBTTagCompound();
            int blocks = DysonSchematic.forType(type, version, construction.spacing()).parts.size();
            int batch = DysonConstruction.batchSize(type, version);
            int[] costs = new int[6];
            for (int level = 1; level <= costs.length; level++) costs[level - 1] = DysonConstruction.cost(level, type);
            spec.setIntArray("structureCosts", costs);
            spec.setInteger("blocks", blocks);
            spec.setLong("buildEU", (long) ((blocks + batch - 1) / batch) * DysonConstruction.EU_PER_BATCH);
            spec.setDouble("lightPerLevel", construction.lightPerLevel);
            spec.setDouble("lightPerSail", construction.lightPerSail);
            spec.setDouble("coolingPerLevel", DysonThermal.ratedCooling(type));
            if (type == 1) spec.setDouble("relayPerLevel", DysonLightBudget.relayCapacityPerLevel());
            types.appendTag(spec);
        }
        return types;
    }

    private void summarizeConstruction(Project project, NBTTagCompound tag) {
        tag.setLong("structureParts", project.flights.structureParts);
        tag.setLong("prefabs", project.flights.prefabs);
        tag.setLong("maintenancePacks", project.flights.maintenancePacks);
        NBTTagList list = new NBTTagList();
        DysonConstruction construction = project.construction;
        tag.setBoolean("hasConstruction", !construction.nodes.isEmpty());
        DysonSphere sphere = construction.sphere;
        if (sphere != null) {
            for (int y = 0; y < construction.height; y++) {
                for (int x = 0; x < construction.width; x++) {
                    if (!DysonConstruction.hasBlueprint(sphere, x, y)) continue;
                    int index = DysonSphere.gridIndex(sphere.size, x, y);
                    int level = sphere.getNodeLevel(x, y), type = sphere.getNodeType(x, y);
                    DysonConstruction.Node node = construction.nodes.get(index);
                    NBTTagCompound view = new NBTTagCompound();
                    view.setInteger("index", index);
                    view.setInteger("x", x);
                    view.setInteger("y", y);
                    view.setInteger("level", level);
                    view.setInteger("type", type);
                    view.setInteger("cost", DysonConstruction.cost(level, type));
                    view.setInteger("total", node == null ? DysonSchematic.forType(type, DysonSchematic.CURRENT_VERSION,
                            construction.spacing()).parts.size() : construction.parts(node).size());
                    if (node != null) {
                        view.setBoolean("open", node.open());
                        view.setBoolean("running", node.collecting());
                        view.setBoolean("accepted", node.accepted);
                        view.setBoolean("repairing", node.repairing);
                        view.setBoolean("retiring", node.retiring);
                        view.setBoolean("repairQueued", node.repairQueued);
                        view.setInteger("priority", node.priority);
                        view.setInteger("progress", node.cursor);
                        view.setDouble("sails", node.absorbedSails);
                        view.setDouble("productionLU", construction.lightProduction(node));
                        view.setDouble("temperature", node.thermal.temperature(node.level));
                        view.setDouble("heat", node.thermal.stored());
                        view.setDouble("cooling", node.thermal.cooling(node.level, clock));
                        view.setBoolean("overheated", node.thermal.stopped());
                        view.setLong("suitTicks", node.residence.suitTicks);
                        view.setLong("sealedTicks", node.residence.sealedTicks);
                        view.setDouble("measuredHeat", node.residence.waste);
                        view.setInteger("pressure", node.residence.pressure);
                        view.setBoolean("residenceReady", node.residence.ready());
                    }
                    list.appendTag(view);
                }
            }
        }
        tag.setTag("nodes", list);
    }

    public Result resumeAssembly(int star, UUID player, UUID station) {
        Project project = projects.get(star);
        if (project == null || !canPlan(star, player)) return Result.NO_PERMISSION;
        DysonConstruction.Node node = project.construction.building;
        if (node == null) return Result.INVALID;
        if (station.equals(node.station)) return Result.OK;
        UUID previous = node.station;
        node.station = station;
        if (!checkpoint()) {
            node.station = previous;
            return Result.HANDOFF;
        }
        changed(project);
        return Result.OK;
    }

    private AssemblyState beginNextAssembly(int star, Project project, UUID station, int rotation) {
        DysonConstruction construction = project.construction;
        DysonConstruction.Node repair = construction.nextRepair();
        if (repair != null) {
            if (project.flights.maintenancePacks < 1 || project.flights.structureParts < DysonConstruction.REPAIR_PARTS)
                return AssemblyState.NO_CARGO;
            return construction.beginService(repair, station, false, project.flights, () -> commitService(project))
                    ? AssemblyState.WORKING : AssemblyState.SAVE_PENDING;
        }
        int index = construction.nextNode();
        if (index < 0) return AssemblyState.IDLE;
        int x = index % construction.width, y = index / construction.width;
        int level = construction.sphere.getNodeLevel(x, y);
        int type = construction.sphere.getNodeType(x, y);
        int cost = DysonConstruction.cost(level, type);
        if (project.flights.structureParts < cost || project.flights.prefabs < 1) return AssemblyState.NO_CARGO;
        WorldServer world = DysonLayout.world(star, construction.layout == null ? null : construction.layout.dimension, true);
        DysonLayout previous = construction.layout;
        if (world == null || previous != null && world.provider.dimensionId != previous.dimension) return AssemblyState.NO_WORLD;
        if (previous == null) construction.layout = DysonLayout.atSpawn(world, rotation);
        DysonConstruction.Node node = new DysonConstruction.Node(index, level, station, project.owner, UUID.randomUUID());
        node.type = type;
        node.builtParts = cost;
        node.templateVersion = DysonSchematic.CURRENT_VERSION;
        construction.building = node;
        construction.nodes.put(index, node);
        project.flights.structureParts -= cost;
        project.flights.prefabs--;
        if (!checkpoint()) {
            construction.nodes.remove(index);
            construction.building = null;
            construction.layout = previous;
            project.flights.structureParts += cost;
            project.flights.prefabs++;
            return AssemblyState.SAVE_PENDING;
        }
        changed(project);
        return AssemblyState.WORKING;
    }

    public enum AssemblyState {IDLE, WORKING, COMPLETE, NO_CARGO, NO_WORLD, NO_ENERGY, BLOCKED, UNAUTHORIZED, SAVE_PENDING}

    public AssemblyState work(int star, UUID station, int rotation, java.util.function.BiFunction<UUID, Integer, AssemblyState> payBatch) {
        Project project = projects.get(star);
        if (project == null) return AssemblyState.IDLE;
        DysonConstruction construction = project.construction;
        if (construction.building == null) return beginNextAssembly(star, project, station, rotation);
        DysonConstruction.Node node = construction.building;
        if (!station.equals(node.station)) return AssemblyState.IDLE;
        int start = node.cursor;
        int total = construction.parts(node).size();
        if (start < total && start >= node.paid * node.batchSize()) {
            AssemblyState payment = payBatch.apply(node.buildId, node.paid + 1);
            if (payment != AssemblyState.WORKING) return payment;
            node.paid++;
            if (!checkpoint()) {
                node.paid--;
                return AssemblyState.SAVE_PENDING;
            }
            markDirty();
        }
        WorldServer world = DysonLayout.world(star, construction.layout.dimension, true);
        if (world == null || world.provider.dimensionId != construction.layout.dimension) return AssemblyState.NO_WORLD;
        construction.holdWorkChunks(world, clock);
        if (node.retiring && construction.occupied(world, node)) return AssemblyState.BLOCKED;
        int result = construction.advance(world, node);
        int x = node.index % construction.width, y = node.index / construction.width;
        DysonSphere sphere = construction.sphere;
        int required = DysonSphere.eachNodeRequiredPart[sphere.size];
        if (start != node.cursor) {
            int display = (int) Math.min(required - 1, (long) node.cursor * required / total);
            int previous = sphere.getNodeBuildingProgress(x, y);
            display = node.retiring ? Math.min(previous, required - 1 - display) : Math.max(previous, display);
            sphere.updateNode(x, y, node.level, node.type, display);
            changedBlueprints.add(star);
            changed(project);
        }
        if (result == DysonConstruction.BLOCKED) return AssemblyState.BLOCKED;
        if (result != total) return AssemblyState.WORKING;
        if (!node.retiring && !construction.complete(world, node)) return AssemblyState.BLOCKED;
        if (!construction.saveBlocks(world, node)) return AssemblyState.SAVE_PENDING;
        if (node.retiring) {
            long now = sailClock.getAsLong();
            if (!construction.finishRetirement(node, project.flights, now, () -> commitService(project))) return AssemblyState.SAVE_PENDING;
            construction.releaseWorkChunks();
            construction.absorbSails(project.flights.orbit, now);
            changedBlueprints.add(star);
            return AssemblyState.COMPLETE;
        }
        node.accepted = node.running = node.healthy = true;
        boolean repairing = node.repairing;
        node.repairing = false;
        sphere.updateNode(x, y, node.level, node.type, required);
        construction.building = null;
        if (!checkpoint()) {
            construction.building = node;
            node.repairing = repairing;
            node.accepted = repairing;
            node.running = node.healthy = false;
            sphere.updateNode(x, y, node.level, node.type, required - 1);
            return AssemblyState.SAVE_PENDING;
        }
        construction.releaseWorkChunks();
        construction.absorbSails(project.flights.orbit, sailClock.getAsLong());
        markDirty();
        changedBlueprints.add(star);
        changed(project);
        return AssemblyState.COMPLETE;
    }

    public Result toggleNode(int star, int x, int y, UUID player) {
        if (!canPlan(star, player)) return Result.NO_PERMISSION;
        Project project = projects.get(star);
        if (project == null || !DysonConstruction.hasBlueprint(project.construction.sphere, x, y)) return Result.INVALID;
        DysonConstruction construction = project.construction;
        DysonConstruction.Node node = construction.node(x, y);
        if (node == null || !node.available() || node.repairQueued) return Result.INVALID;
        if (!node.open() || !node.running) {
            WorldServer world = DysonLayout.world(star, construction.layout.dimension, true);
            if (world == null || world.provider.dimensionId != construction.layout.dimension || !construction.complete(world, node)) {
                damageNode(star, node);
                return Result.NO_LANDING;
            }
            node.healthy = node.running = true;
        } else node.running = false;
        construction.absorbSails(project.flights.orbit, sailClock.getAsLong());
        changed(project);
        return Result.OK;
    }

    void damageNode(int star, DysonConstruction.Node node) {
        Project project = projects.get(star);
        if (!node.healthy) return;
        node.healthy = false;
        changed(project);
    }

    public Result manageNode(int star, UUID player, UUID station, boolean researched, long revision,
                             Operation operation, int x, int y, int priority, boolean confirmed) {
        if (!researched || station == null) return Result.NO_RESEARCH;
        if (!canPlan(star, player)) return Result.NO_PERMISSION;
        if (revision != revision(star)) return Result.STALE;
        Project project = projects.get(star);
        if (project == null || !DysonConstruction.hasBlueprint(project.construction.sphere, x, y)) return Result.INVALID;
        DysonConstruction construction = project.construction;
        DysonConstruction.Node node = construction.node(x, y);
        if (node == null || construction.layout == null || !node.available()
                || construction.sphere.getNodeLevel(x, y) != node.level || construction.sphere.getNodeType(x, y) != node.type)
            return Result.INVALID;
        switch (operation) {
            case SET_PRIORITY:
                if (priority < -1 || priority > 1) return Result.INVALID;
                if (priority == node.priority) return Result.OK;
                node.priority = priority;
                break;
            case REPAIR:
            case CANCEL_REPAIR:
                boolean queue = operation == Operation.REPAIR;
                if (node.healthy || node.repairQueued == queue) return Result.INVALID;
                node.repairQueued = queue;
                break;
            case ARM_RETIRE_NODE:
            case RETIRE_NODE:
                if (!player.equals(project.owner)) return Result.NO_PERMISSION;
                if (construction.building != null || node.repairQueued) return Result.BUSY;
                if (operation == Operation.ARM_RETIRE_NODE) return Result.CONFIRM;
                if (!confirmed) return Result.STALE;
                if (docking.passagesAt(star, node.index) != 0) return Result.OCCUPIED;
                if (project.flights.hasNodeHandoff(node.index)) return Result.HANDOFF;
                WorldServer world = DysonLayout.world(star, construction.layout.dimension, true);
                if (world == null || world.provider.dimensionId != construction.layout.dimension) return Result.NO_WORLD;
                construction.holdWorkChunks(world, clock);
                if (!construction.clearForRetirement(world, node)) {
                    construction.releaseWorkChunks();
                    return Result.NOT_EMPTY;
                }
                if (!construction.beginService(node, station, true, project.flights, () -> commitService(project))) {
                    construction.releaseWorkChunks();
                    return Result.HANDOFF;
                }
                return Result.OK;
            default:
                return Result.INVALID;
        }
        changed(project);
        return Result.OK;
    }

    public NBTTagCompound retirementView(int star, int x, int y) {
        NBTTagCompound view = new NBTTagCompound();
        Project project = projects.get(star);
        DysonConstruction.Node node = project == null ? null : project.construction.node(x, y);
        if (node == null || !node.available()) return view;
        view.setInteger("x", x);
        view.setInteger("y", y);
        view.setInteger("builtParts", node.builtParts);
        view.setInteger("repairs", node.repairs);
        view.setLong("repairParts", (long) node.repairs * DysonConstruction.REPAIR_PARTS);
        view.setInteger("salvage", node.salvage());
        view.setDouble("sails", node.absorbedSails);
        int batches = (project.construction.parts(node).size() + node.batchSize() - 1) / node.batchSize();
        view.setLong("dismantleEU", (long) batches * DysonConstruction.EU_PER_BATCH);
        view.setInteger("passages", docking.passagesAt(star, node.index));
        view.setBoolean("handoff", project.flights.hasNodeHandoff(node.index));
        view.setTag("flights", project.flights.activeOrders());
        return view;
    }

    public static int stellarStar(World world) {return DysonLayout.stellarId(world);}

    private DysonConstruction.Node core(World world, int x, int y, int z) {
        if (!DysonLayout.isStellar(world)) return null;
        Project project = projects.get(DysonLayout.stellarId(world));
        DysonConstruction construction = project == null ? null : project.construction;
        return construction != null && construction.layout != null && construction.layout.dimension == world.provider.dimensionId
                && construction.open(x, y, z) ? construction.nodeAt(x, z) : null;
    }

    public double localLight(World world, int x, int y, int z, double capacity, boolean commit) {
        DysonConstruction.Node node = core(world, x, y, z);
        if (node == null) return 0;
        Project project = projects.get(DysonLayout.stellarId(world));
        return project.light.local(clock, sailClock.getAsLong(), project.flights.orbit, project.construction, node.index, capacity, commit);
    }

    public long emitLocalLight(World world, int x, int y, int z, long size, long packets, java.util.function.LongUnaryOperator sink) {
        DysonConstruction.Node node = core(world, x, y, z);
        if (node == null || size <= 0 || packets <= 0) return 0;
        Project project = projects.get(DysonLayout.stellarId(world));
        return project.light.deliverLocal(clock, sailClock.getAsLong(), project.flights.orbit, project.construction, node.index, size, packets, sink);
    }

    public double conversionLimit(World world, int x, int y, int z, double light, boolean emergency) {
        if (!DysonLayout.isStellar(world)) return light;
        DysonConstruction.Node node = core(world, x, y, z);
        return node == null ? 0 : node.thermal.allowance(clock, node.level, light, emergency);
    }

    public void recordConversion(int sourceStar, World world, int x, int y, int z, double light, long eu) {
        DysonConstruction.Node node = core(world, x, y, z);
        if (light <= 0) return;
        if (node != null) {
            node.thermal.add(light, node.level);
            if (node.type == 2) node.residence.waste = Math.min(DysonResidence.REQUIRED_HEAT, node.residence.waste + light * (1 - DysonOrbit.conversion()));
            markDirty();
        }
        recordPower(sourceStar, eu, light * (1 - DysonOrbit.conversion()));
    }

    void recordPower(int star, long eu, double wasteHeat) {
        Project project = projects.get(star);
        if (project != null) project.recordPower(clock, eu, wasteHeat);
    }

    /** Retained for old machine IDs; cooling is owned by the node, never by placed devices. */
    public double cool(World world, int x, int y, int z) {return 0;}

    public NBTTagCompound thermalView(World world, int x, int y, int z) {
        NBTTagCompound tag = new NBTTagCompound();
        DysonConstruction.Node node = core(world, x, y, z);
        if (node != null) {
            tag.setDouble("temperature", node.thermal.temperature(node.level));
            tag.setDouble("heat", node.thermal.stored());
            tag.setBoolean("overheated", node.thermal.stopped());
        }
        return tag;
    }

    boolean safeEnvironment(EntityPlayerMP player) {
        if (player.capabilities.isCreativeMode) return true;
        DysonConstruction.Node node = core(player.worldObj, MathHelper.floor_double(player.posX),
                MathHelper.floor_double(player.posY), MathHelper.floor_double(player.posZ));
        if (node != null && node.thermal.hazardous(node.level)) return false;
        if (!zmaster587.advancedRocketry.api.Configuration.enableOxygen) return true;
        AtmosphereHandler handler =
                AtmosphereHandler.getOxygenHandler(player.dimension);
        IAtmosphere atmosphere = handler == null
                ? AtmosphereTypes.VACUUM : handler.getAtmosphereType(player);
        return atmosphere.isBreathable() || DysonResearch.hasSuit(player, atmosphere);
    }

    void observeResidence(EntityPlayerMP player) {
        if (clock % 20 != 0 || player.capabilities.isCreativeMode) return;
        int x = MathHelper.floor_double(player.posX), y = MathHelper.floor_double(player.posY), z = MathHelper.floor_double(player.posZ);
        DysonConstruction construction = construction(DysonLayout.stellarId(player.worldObj));
        if (construction == null || !construction.walkable(x, y, z)) return;
        DysonConstruction.Node node = construction.nodeAt(x, z);
        if (node == null || node.type != 2 || !node.collecting() || node.thermal.stopped()
                || node.templateVersion == 0 && !construction.open(x, y, z)) return;
        boolean sealed = construction.pressurized(x, MathHelper.ceiling_double_int(player.posY), z);
        AtmosphereHandler handler = AtmosphereHandler.getOxygenHandler(player.dimension);
        IAtmosphere atmosphere = handler == null ? AtmosphereTypes.VACUUM : handler.getAtmosphereType(player);
        int pressure = sealed ? DysonLifeSupport.CABIN_PRESSURE : handler == null ? -1 : handler.getAtmospherePressure(player);
        sealed |= atmosphere.isBreathable() && pressure > 0;
        boolean suited = !sealed && !atmosphere.isBreathable() && DysonResearch.hasSuit(player, atmosphere);
        node.residence.sample(clock, suited, sealed, pressure, node.thermal.temperature(node.level), construction.coreLight(node));
        markDirty();
    }

    NBTTagCompound residenceRecord(int star, int index) {
        DysonConstruction construction = construction(star);
        DysonConstruction.Node node = construction == null ? null : construction.nodes.get(index);
        return node == null ? new NBTTagCompound() : node.residence.save();
    }

    public boolean matchesResidence(int star, UUID tree, int index, UUID receipt) {
        DysonConstruction construction = construction(star);
        DysonConstruction.Node node = construction == null ? null : construction.nodes.get(index);
        return node != null && node.accepted && node.type == 2 && node.residence.ready() && matchesTelemetryStar(tree, star)
                && receipt != null && receipt.equals(node.residence.receipt);
    }

    public boolean fieldResearchAllowed(World world, int x, int y, int z, UUID tree) {
        DysonConstruction.Node node = core(world, x, y, z);
        return node != null && node.type == 5 && node.collecting() && !node.thermal.stopped()
                && matchesTelemetryStar(tree, DysonLayout.stellarId(world));
    }

    public double researchHeatLimit(World world, int x, int y, int z, double eu) {
        DysonConstruction.Node node = core(world, x, y, z);
        return node == null ? 0 : node.thermal.heatAllowance(node.level, eu, false);
    }

    public void recordResearchHeat(World world, int x, int y, int z, long eu) {
        DysonConstruction.Node node = core(world, x, y, z);
        if (node != null && eu > 0) {
            node.thermal.addHeat(eu, node.level);
            node.fieldEU += eu;
            node.fieldPeakTemperature = Math.max(node.fieldPeakTemperature, node.thermal.temperature(node.level));
            markDirty();
        }
    }

    public NBTTagCompound fieldReport(UUID tree) {
        NBTTagCompound tag = new NBTTagCompound();
        Integer star = telemetryTargets.get(tree);
        if (star == null) return tag;
        tag.setInteger("dysonStar", star);
        writeUuid(tag, "dysonResearch", tree);
        NBTTagList measurements = new NBTTagList();
        DysonConstruction construction = construction(star);
        if (construction != null) for (DysonConstruction.Node node : construction.nodes.values()) {
            if (node.type != 5 || node.fieldEU <= 0) continue;
            NBTTagCompound sample = new NBTTagCompound();
            sample.setInteger("node", node.index); sample.setInteger("level", node.level);
            sample.setLong("eu", node.fieldEU); sample.setDouble("peakTemperature", node.fieldPeakTemperature);
            sample.setDouble("coreLU", construction.coreLight(node));
            measurements.appendTag(sample);
        }
        tag.setTag("dysonFieldData", measurements);
        return tag;
    }

    public int assemblyRequirement(int star) {
        Project project = projects.get(star);
        if (project == null) return DysonResearch.STRUCTURE;
        DysonConstruction construction = project.construction;
        DysonConstruction.Node building = construction.building;
        if (building != null) return building.repairing || building.retiring ? DysonResearch.OPERATIONS : DysonResearch.nodeRequirement(building.type);
        if (construction.nextRepair() != null) return DysonResearch.OPERATIONS;
        int next = construction.nextNode();
        return next < 0 ? DysonResearch.STRUCTURE : DysonResearch.nodeRequirement(construction.sphere.getNodeType(next % construction.width, next / construction.width));
    }

    public int assemblyInterval(int star) {
        Project project = projects.get(star);
        int engineering = 0;
        if (project != null) for (DysonConstruction.Node node : project.construction.nodes.values()) {
            if (node.collecting() && node.type == 2) engineering += node.level;
        }
        return Math.max(1, 10 / (1 + engineering));
    }

    public Result depart(int star, int x, int y, EntityPlayerMP player, DysonDockingStation station) {
        if (!canLaunch(star, player.getUniqueID())) return Result.NO_PERMISSION;
        DysonSphere sphere = sphere(star);
        if (!DysonConstruction.hasBlueprint(sphere, x, y)) return Result.INVALID;
        return docking.depart(this, player, star, DysonSphere.gridIndex(sphere.size, x, y), station);
    }

    public boolean matchesAcceptance(int star, UUID research, int index, UUID receipt) {
        DysonConstruction construction = construction(star);
        DysonConstruction.Node node = construction == null ? null : construction.nodes.get(index);
        return node != null && node.accepted && matchesTelemetryStar(research, star) && receipt != null && receipt.equals(node.receipt);
    }

    DysonSphere sphere(int star) {
        Project project = projects.get(star);
        return project == null ? null : project.construction.sphere;
    }

    static void useHatch(EntityPlayerMP player, int x, int y, int z) {
        DysonProjects projects = get();
        int star = DysonLayout.stellarId(player.worldObj);
        if (projects == null || !projects.canLaunch(star, player.getUniqueID())) return;
        DysonConstruction construction = projects.construction(star);
        if (construction != null && construction.layout != null && construction.layout.dimension == player.dimension) {
            construction.useHatch(player, x, y, z);
        }
    }

    public static boolean permitsStellarEdit(World world, int x, int y, int z) {
        if (!DysonMonitorNetwork.isAvailable() || world.isRemote || !DysonLayout.isStellar(world)) return true;
        int star = DysonLayout.stellarId(world);
        if (star < 0) return false;
        DysonProjects projects = get();
        DysonConstruction construction = projects == null ? null : projects.construction(star);
        return construction != null && construction.layout != null && construction.layout.dimension == world.provider.dimensionId
                && construction.editable(x, y, z) && !DysonNodeBlock.isStructure(world.getBlock(x, y, z));
    }

    public static UUID readUuid(NBTTagCompound tag, String key) {
        return tag.hasKey(key + "Most", NBT.TAG_LONG) && tag.hasKey(key + "Least", NBT.TAG_LONG)
                ? new UUID(tag.getLong(key + "Most"), tag.getLong(key + "Least")) : null;
    }

    public static void writeUuid(NBTTagCompound tag, String key, UUID uuid) {
        tag.setLong(key + "Most", uuid.getMostSignificantBits());
        tag.setLong(key + "Least", uuid.getLeastSignificantBits());
    }

    private static final class Project {
        private static final int POWER_WINDOW_TICKS = 20;
        private final long[] powerTicks = new long[POWER_WINDOW_TICKS], generatedEU = new long[POWER_WINDOW_TICKS];
        private final double[] wasteHeat = new double[POWER_WINDOW_TICKS];
        private long revision;
        private UUID owner;
        private final Set<UUID> planners = new HashSet<>();
        private final Set<UUID> launchers = new HashSet<>();
        private final DysonFlights flights = new DysonFlights();
        private DysonConstruction construction = new DysonConstruction(null);
        private final DysonLightBudget light = new DysonLightBudget();
        private DysonCloud cloud;

        private void replaceBlueprint(DysonSphere sphere) {
            // Once a star has a dimension, clearing its last plan must not orphan it and allocate another.
            DysonLayout layout = construction.layout;
            construction = new DysonConstruction(sphere);
            construction.layout = layout;
        }

        private void recordPower(long tick, long eu, double heat) {
            int index = (int) (tick % POWER_WINDOW_TICKS);
            if (powerTicks[index] != tick) {
                powerTicks[index] = tick;
                generatedEU[index] = 0;
                wasteHeat[index] = 0;
            }
            generatedEU[index] += eu;
            wasteHeat[index] += heat;
        }

        private void summarizePower(long tick, NBTTagCompound tag) {
            double eu = 0, heat = 0;
            for (int index = 0; index < POWER_WINDOW_TICKS; index++) {
                if (powerTicks[index] <= tick - POWER_WINDOW_TICKS) continue;
                eu += generatedEU[index];
                heat += wasteHeat[index];
            }
            tag.setDouble("generatedEU", eu / POWER_WINDOW_TICKS);
            tag.setDouble("wasteHeat", heat / POWER_WINDOW_TICKS);
        }
    }
}
