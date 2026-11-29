package cn.kuzuanpa.ktfruaddon.space.dyson;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.Constants.NBT;
import zmaster587.advancedRocketry.api.dimension.solar.StellarBody;
import zmaster587.advancedRocketry.api.stations.DysonCloud;
import zmaster587.advancedRocketry.api.stations.DysonSphere;
import zmaster587.advancedRocketry.dimension.DimensionManager;
import zmaster587.advancedRocketry.network.PacketStellarInfo;
import zmaster587.libVulpes.network.PacketHandler;

import java.util.*;

/** Server-side ledger shared by every dimension. AR receives detached display snapshots. */
public final class DysonProjects extends WorldSavedData {
    private static final String NAME = "ktfru_dyson_projects";
    private static final int FORMAT = 1;
    public static final byte FIRST_SIZE = 0;

    public enum Operation {SELECT, CREATE, SET_NODE, CLEAR_NODE, ARM_RETIRE, RETIRE}
    public enum Result {OK, NO_STAR, NO_RESEARCH, NO_PERMISSION, STALE, INVALID, HAS_CONSTRUCTION, CONFIRM}

    private final Map<Integer, Project> projects = new HashMap<>();
    private final Map<Integer, StellarBody> publishedStars = new HashMap<>();
    private final Set<Integer> changedStars = new HashSet<>();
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

    public NBTTagCompound snapshot(int starId) {
        Project project = projects.get(starId);
        NBTTagCompound tag = new NBTTagCompound();
        if (project != null) {
            if (project.sphere != null) tag.setTag("sphere", project.sphere.writeToNBT());
            if (project.cloud != null) tag.setTag("cloud", project.cloud.writeToNBT());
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
        changed(starId, project);
        return Result.OK;
    }

    private void changed(int starId, Project project) {
        ++project.revision;
        changedStars.add(starId);
        markDirty();
    }

    public void tick() {
        ++clock;
        if (!projects.isEmpty()) markDirty();
        if (initialized && clock % 20 != 0) return;
        initialized = true;
        DimensionManager dimensions = DimensionManager.getInstance();
        publishedStars.keySet().retainAll(dimensions.getStarIds());
        for (StellarBody star : dimensions.getStars()) {
            int id = star.getId();
            boolean newStarObject = publishedStars.put(id, star) != star;
            if (newStarObject && !projects.containsKey(id)) importBlueprint(star);
            if (!newStarObject && !changedStars.contains(id)) continue;
            Project project = projects.get(id);
            boolean hadSnapshot = star.dysonSphere != null || star.dysonCloud != null;
            star.dysonSphere = project == null || project.sphere == null
                    ? null : new DysonSphere().readFromNBT(project.sphere.writeToNBT());
            star.dysonCloud = project == null || project.cloud == null
                    ? null : new DysonCloud().readFromNBT(project.cloud.writeToNBT());
            if (hadSnapshot || star.dysonSphere != null || star.dysonCloud != null) {
                PacketHandler.sendToAll(new PacketStellarInfo(id, star));
            }
        }
        changedStars.clear();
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
            project.cloud.yaw = star.dysonCloud.yaw;
            project.cloud.pitch = star.dysonCloud.pitch;
        }
        if (project.sphere == null && project.cloud == null) return;
        projects.put(star.getId(), project);
        changed(star.getId(), project);
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        int format = tag.getInteger("format");
        if (format != FORMAT) throw new IllegalArgumentException("Unsupported Dyson project format " + format);
        projects.clear();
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
            if (entry.hasKey("cloud", NBT.TAG_COMPOUND)) project.cloud = new DysonCloud().readFromNBT(entry.getCompoundTag("cloud"));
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
            NBTTagCompound entry = snapshot(starId);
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
            list.appendTag(entry);
        }
        tag.setTag("projects", list);
    }

    private static UUID readUuid(NBTTagCompound tag, String key) {
        return tag.hasKey(key + "Most", NBT.TAG_LONG) && tag.hasKey(key + "Least", NBT.TAG_LONG)
                ? new UUID(tag.getLong(key + "Most"), tag.getLong(key + "Least")) : null;
    }

    private static void writeUuid(NBTTagCompound tag, String key, UUID uuid) {
        tag.setLong(key + "Most", uuid.getMostSignificantBits());
        tag.setLong(key + "Least", uuid.getLeastSignificantBits());
    }

    private static final class Project {
        private long revision;
        private UUID owner;
        private final Set<UUID> planners = new HashSet<>();
        private DysonSphere sphere;
        private DysonCloud cloud;
    }
}
