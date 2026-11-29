package cn.kuzuanpa.ktfruaddon.space.dyson;

import cpw.mods.fml.common.FMLLog;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.Constants.NBT;
import net.minecraftforge.common.config.Configuration;
import zmaster587.advancedRocketry.api.dimension.solar.StellarBody;
import zmaster587.advancedRocketry.api.stations.DysonCloud;
import zmaster587.advancedRocketry.api.stations.DysonSphere;
import zmaster587.advancedRocketry.dimension.DimensionManager;
import zmaster587.advancedRocketry.network.PacketStellarInfo;
import zmaster587.libVulpes.network.PacketHandler;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;

/** Server-side ledger shared by every dimension. AR receives detached display snapshots. */
public final class DysonProjects extends WorldSavedData {
    private static final String NAME = "ktfru_dyson_projects";
    private static final int FORMAT = 1;
    public static final byte FIRST_SIZE = 0;

    public enum Operation {SELECT, CREATE, SET_NODE, CLEAR_NODE, ARM_RETIRE, RETIRE, BIND, QUEUE, CANCEL, COLLECT, CONFIGURE}
    public enum Result {OK, NO_STAR, NO_RESEARCH, NO_PERMISSION, STALE, INVALID, HAS_CONSTRUCTION, CONFIRM, CAPACITY, BUSY, NO_CARGO, NO_FUEL, NO_OUTPUT, HANDOFF}

    private final Map<Integer, Project> projects = new TreeMap<>();
    private int lastFlightStar = Integer.MIN_VALUE;
    private final Map<Integer, StellarBody> publishedStars = new HashMap<>();
    private final Set<Integer> changedBlueprints = new HashSet<>();
    private final Map<UUID, Integer> certifiedResearch = new HashMap<>();
    private final Map<UUID, Integer> telemetryTargets = new HashMap<>();
    private long clock;
    private boolean initialized;

    public DysonProjects(String name) {super(name);}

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

    public static void configure(Configuration config) {DysonOrbit.configure(config);}

    public boolean isReady() {return initialized;}
    public long clock() {return clock;}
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
        return project != null && project.sphere != null && (project.owner == null || project.owner.equals(player));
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

    public static boolean validSector(int x, int y) {return DysonOrbit.valid(x, y);}
    public static int defaultOrbitRow() {return DysonOrbit.DEFAULT_ROW;}
    public static int orbitWidth() {return DysonOrbit.WIDTH;}
    public static int orbitHeight() {return DysonOrbit.HEIGHT;}

    void certifyResearch(UUID tree, int level) {
        if (certifiedResearch.getOrDefault(tree, 0) >= level) return;
        certifiedResearch.put(tree, level);
        markDirty();
    }

    boolean hasCertifiedResearch(UUID tree, int level) {return certifiedResearch.getOrDefault(tree, 0) >= level;}
    boolean isTelemetryTarget(UUID tree, int starId) {return Integer.valueOf(starId).equals(telemetryTargets.get(tree));}

    public DysonFlights flights(int starId) {
        Project project = projects.get(starId);
        return project == null ? null : project.flights;
    }

    public DysonFlights.Handoff handoff(int starId, UUID station) {
        DysonFlights flights = flights(starId);
        return flights == null ? null : flights.handoffs.get(station);
    }

    public Result reserve(int starId, UUID station, UUID operator, UUID research, int cargo, int count, int fuel,
                          int column, int row, int dimension, int x, int y, int z, int travel) {
        if (!canLaunch(starId, operator)) return Result.NO_PERMISSION;
        if (!DysonOrbit.valid(column, row) || count < 1 || travel < 1 || research == null
                || (cargo != DysonFlights.PROBE && cargo != DysonFlights.SAIL)
                || count > (cargo == DysonFlights.PROBE ? 1 : DysonFlights.CRATES) || fuel != count) return Result.INVALID;
        Project project = projects.get(starId);
        if (project == null) return Result.INVALID;
        DysonFlights flights = project.flights;
        if (flights.handoffs.containsKey(station) || flights.pendingOrder(station)) return Result.BUSY;
        if (flights.full()) return Result.CAPACITY;
        DysonFlights.Handoff batch = new DysonFlights.Handoff(UUID.randomUUID(), station, operator, research, 0,
                cargo, count, fuel, DysonOrbit.index(column, row), dimension, x, y, z, travel);
        boolean setsTarget = cargo == DysonFlights.PROBE && !telemetryTargets.containsKey(research);
        if (setsTarget) telemetryTargets.put(research, starId);
        Result result = startHandoff(project, batch);
        if (setsTarget && result != Result.OK) telemetryTargets.remove(research);
        return result;
    }

    public Result collect(int starId, UUID station, UUID operator, UUID research, int dimension, int x, int y, int z) {
        if (!canLaunch(starId, operator)) return Result.NO_PERMISSION;
        Project project = projects.get(starId);
        if (project == null) return Result.INVALID;
        if (project.flights.handoffs.containsKey(station)) return Result.BUSY;
        DysonFlights.Handoff batch = project.flights.output(station, operator, research, dimension, x, y, z);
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
        if (batch.output()) project.flights.collect(batch);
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

    public void recordSurvey(int starId, UUID research, double light, long receivedEu) {
        Project project = projects.get(starId);
        if (project != null && project.flights.recordSurvey(research, clock, light, receivedEu)) changed(project);
    }

    public boolean hasSurvey(int starId, UUID research, UUID batch) {
        DysonFlights flights = flights(starId);
        return flights != null && flights.hasSurvey(research, batch);
    }

    public double takeLight(int starId, int distance, double receivedCapacity) {
        DysonFlights flights = flights(starId);
        if (flights == null || receivedCapacity <= 0) return 0;
        double link = DysonOrbit.linkEfficiency(distance);
        if (link <= 0) return 0;
        return flights.orbit.takeDirectLight(clock, receivedCapacity / link) * link;
    }

    public static double conversionEfficiency() {return DysonOrbit.conversion();}
    public static double receiverLightLimit(int distance) {return DysonOrbit.directCapacity() * DysonOrbit.linkEfficiency(distance);}

    public NBTTagCompound snapshot(int starId) {
        Project project = projects.get(starId);
        NBTTagCompound tag = new NBTTagCompound();
        if (project != null) {
            if (project.sphere != null) tag.setTag("sphere", project.sphere.writeToNBT());
            DysonCloud cloud = displayCloud(project);
            if (cloud != null) tag.setTag("cloud", cloud.writeToNBT());
            if (project.flights.hasActivity()) project.flights.summarize(tag, clock);
        }
        return tag;
    }

    public Result edit(int starId, UUID player, boolean researched, long expectedRevision, Operation operation,
                       int x, int y, int level, int type, boolean confirmed) {
        if (!researched) return Result.NO_RESEARCH;
        if (!canPlan(starId, player)) return Result.NO_PERMISSION;
        if (expectedRevision != revision(starId)) return Result.STALE;
        Project project = projects.get(starId);
        DysonSphere sphere = project == null ? null : project.sphere;

        switch (operation) {
            case CREATE:
                if (sphere != null || level != FIRST_SIZE) return Result.INVALID;
                if (project == null) {
                    project = new Project();
                    projects.put(starId, project);
                }
                project.sphere = new DysonSphere(FIRST_SIZE);
                break;
            case SET_NODE:
            case CLEAR_NODE:
                if (sphere == null || DysonSphere.getMinimumDysonSphereNodeLevel(sphere.size, x, y) < 1) return Result.INVALID;
                if (sphere.getNodeBuildingProgress(x, y) > 0) return Result.HAS_CONSTRUCTION;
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
                for (int[] row : sphere.nodesBuildingProgress) {
                    for (int progress : row) if (progress > 0) return Result.HAS_CONSTRUCTION;
                }
                if (operation == Operation.ARM_RETIRE || !confirmed) return Result.CONFIRM;
                project.sphere = null;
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

    public void tick() {
        ++clock;
        if (!projects.isEmpty()) markDirty();
        DimensionManager dimensions = DimensionManager.getInstance();
        tickFlights(dimensions);
        if (initialized && clock % 20 != 0) return;
        initialized = true;
        publishedStars.keySet().retainAll(dimensions.getStarIds());
        for (StellarBody star : dimensions.getStars()) {
            int id = star.getId();
            boolean newStarObject = publishedStars.put(id, star) != star;
            if (newStarObject && !projects.containsKey(id)) importBlueprint(star);
            Project project = projects.get(id);
            boolean cloudChanged = project != null && project.flights.orbit.publish(clock);
            if (!newStarObject && !changedBlueprints.contains(id) && !cloudChanged) continue;
            boolean hadSnapshot = star.dysonSphere != null || star.dysonCloud != null;
            star.dysonSphere = project == null || project.sphere == null
                    ? null : new DysonSphere().readFromNBT(project.sphere.writeToNBT());
            star.dysonCloud = project == null ? null : displayCloud(project);
            if (hadSnapshot || star.dysonSphere != null || star.dysonCloud != null) {
                PacketHandler.sendToAll(new PacketStellarInfo(id, star));
            }
        }
        changedBlueprints.clear();
    }

    private void tickFlights(DimensionManager dimensions) {
        if (projects.isEmpty()) return;
        List<Integer> keys = new ArrayList<>(projects.keySet());
        int start = Collections.binarySearch(keys, lastFlightStar);
        start = start < 0 ? -start - 1 : start + 1;
        int budget = 64;
        for (int offset = 0; offset < keys.size() && budget > 0; offset++) {
            int id = keys.get((start + offset) % keys.size());
            Project project = projects.get(id);
            boolean valid = dimensions.getStar(id) != null;
            int remaining = project.flights.tick(clock, valid, budget);
            if (remaining != budget) changed(project);
            budget = remaining;
            lastFlightStar = id;
            if (clock % 20 == 0 && MinecraftServer.getServer() != null) {
                project.flights.cancelMissingStations(id, this);
            }
        }
    }

    private DysonCloud displayCloud(Project project) {
        int active = (int) Math.round(project.flights.orbit.active(clock));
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
            project.sphere = new DysonSphere().readFromNBT(star.dysonSphere.writeToNBT());
            for (int[] row : project.sphere.nodesBuildingProgress) Arrays.fill(row, 0);
        }
        if (star.dysonCloud != null && (star.dysonCloud.yaw != 0 || star.dysonCloud.pitch != 0)) {
            project.cloud = new DysonCloud();
            project.cloud.count = 0;
            project.cloud.yaw = star.dysonCloud.yaw;
            project.cloud.pitch = star.dysonCloud.pitch;
        }
        if (project.sphere == null && project.cloud == null) return;
        projects.put(star.getId(), project);
        changed(project);
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        int format = tag.getInteger("format");
        if (format != FORMAT) throw new IllegalArgumentException("Unsupported Dyson project format " + format);
        projects.clear();
        certifiedResearch.clear();
        telemetryTargets.clear();
        NBTTagList research = tag.getTagList("research", NBT.TAG_COMPOUND);
        for (int i = 0; i < research.tagCount(); i++) {
            NBTTagCompound entry = research.getCompoundTagAt(i);
            UUID tree = readUuid(entry, "tree");
            if (tree == null) continue;
            if (entry.hasKey("level")) certifiedResearch.put(tree, entry.getInteger("level"));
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
            if (entry.hasKey("sphere", NBT.TAG_COMPOUND)) project.sphere = new DysonSphere().readFromNBT(entry.getCompoundTag("sphere"));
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
            projects.put(entry.getInteger("star"), project);
        }
    }

    @Override public void writeToNBT(NBTTagCompound tag) {
        tag.setInteger("format", FORMAT);
        tag.setLong("clock", clock);
        NBTTagList list = new NBTTagList();
        for (Map.Entry<Integer, Project> record : projects.entrySet()) {
            int starId = record.getKey();
            Project project = record.getValue();
            NBTTagCompound entry = new NBTTagCompound();
            if (project.sphere != null) entry.setTag("sphere", project.sphere.writeToNBT());
            if (project.cloud != null) entry.setTag("cloud", project.cloud.writeToNBT());
            entry.setTag("flights", project.flights.save());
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
        Set<UUID> trees = new HashSet<>(certifiedResearch.keySet());
        trees.addAll(telemetryTargets.keySet());
        for (UUID tree : trees) {
            NBTTagCompound entry = new NBTTagCompound();
            writeUuid(entry, "tree", tree);
            if (certifiedResearch.containsKey(tree)) entry.setInteger("level", certifiedResearch.get(tree));
            if (telemetryTargets.containsKey(tree)) entry.setInteger("telemetryStar", telemetryTargets.get(tree));
            research.appendTag(entry);
        }
        tag.setTag("research", research);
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
        private long revision;
        private UUID owner;
        private final Set<UUID> planners = new HashSet<>();
        private final Set<UUID> launchers = new HashSet<>();
        private final DysonFlights flights = new DysonFlights();
        private DysonSphere sphere;
        private DysonCloud cloud;
    }
}
