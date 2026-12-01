package cn.kuzuanpa.ktfruaddon.space.dyson;

import cpw.mods.fml.common.FMLLog;
import net.minecraft.block.Block;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.chunk.storage.IChunkLoader;
import net.minecraft.world.chunk.storage.RegionFileCache;
import net.minecraft.world.storage.ThreadedFileIOBase;

import java.io.DataInputStream;
import net.minecraftforge.common.util.Constants.NBT;
import zmaster587.advancedRocketry.api.stations.DysonSphere;

import java.util.*;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonLayout.*;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.readUuid;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.writeUuid;

final class DysonConstruction {
    static final int EU_PER_BATCH = 2048, PARTS_PER_BATCH = 16;
    static final int CORE_LIGHT = 8192;
    static final int BLOCKED = -1;

    final Map<Integer, Node> nodes = new TreeMap<>();
    DysonLayout layout;
    Node building;
    private final int[] coverage = new int[width() * height()];
    private int covered;
    private final int[] owners = new int[DysonOrbit.SECTORS];
    private int lastAudit;

    DysonConstruction() {Arrays.fill(owners, -1);}

    static int cost(int level) {return cost(level, 0);}
    static int cost(int level, int type) {return (int) Math.ceil(DysonSphere.eachNodeRequiredPart[DysonProjects.FIRST_SIZE] * (level - 1) * parts(type).size() / (double) PARTS.size());}

    void updateCoverage(DysonSphere sphere) {
        Arrays.fill(coverage, 0);
        Arrays.fill(owners, -1);
        covered = 0;
        if (sphere == null || sphere.size != DysonProjects.FIRST_SIZE) return;
        for (int sample = 0; sample < coverage.length; sample++) {
            int index = coverageOwner(sphere, sample);
            Node node = nodes.get(index);
            if (node != null && node.collecting()) {
                owners[sample] = index;
                ++coverage[index];
                ++covered;
            }
        }
    }

    int owner(int sector) {return owners[sector];}

    double share(int node) {return coverage[node] / (double) coverage.length;}
    double uncoveredShare() {return (coverage.length - covered) / (double) coverage.length;}

    static boolean hasBlueprint(DysonSphere sphere, int x, int y) {
        return sphere != null && sphere.size == DysonProjects.FIRST_SIZE
                && DysonSphere.getMinimumDysonSphereNodeLevel(sphere.size, x, y) > 0
                && sphere.getNodeType(x, y) >= 0 && sphere.getNodeType(x, y) <= 5
                && DysonSphere.isValidBlueprint(sphere.size, x, y, sphere.getNodeLevel(x, y), sphere.getNodeType(x, y));
    }

    int nextNode(DysonSphere sphere) {
        for (int index = 0; index < coverage.length; index++) {
            if (!nodes.containsKey(index) && hasBlueprint(sphere, index % width(), index / width())) return index;
        }
        return -1;
    }

    Node nodeAt(int x, int z) {
        if (layout == null) return null;
        Cell cell = layout.cell(x, z);
        if (cell.column < 0 || cell.column >= width() || cell.row < 0 || cell.row >= height()) return null;
        return nodes.get(cell.row * width() + cell.column);
    }

    boolean open(int x, int y, int z) {
        Node node = nodeAt(x, z);
        if (node == null || !node.open() || y <= layout.y || y > layout.y + (node.type == 4 ? 48 : 24)) return false;
        Cell cell = layout.cell(x, z);
        return inCore(cell.x, cell.z, node.type);
    }

    boolean editable(int x, int y, int z) {
        if (!open(x, y, z)) return false;
        Cell cell = layout.cell(x, z);
        return y > layout.y + 2 || Math.abs(cell.x) > 1 || Math.abs(cell.z) > 1;
    }

    boolean walkable(int x, int y, int z) {
        if (open(x, y, z)) return true;
        Node node = nodeAt(x, z);
        if (node == null || !node.open() || y <= layout.y || y > layout.y + 6) return false;
        Cell cell = layout.cell(x, z);
        return inBeam(cell.x, cell.z);
    }

    static int width() {return DysonSphere.lengthXFromSize[DysonProjects.FIRST_SIZE];}
    static int height() {return DysonSphere.lengthYFromSize[DysonProjects.FIRST_SIZE];}

    ChunkCoordinates position(Node node, Part part) {return layout.at(node.index % width(), node.index / width(), part.x, part.y, part.z);}
    ChunkCoordinates position(Node node, int x, int y, int z) {return layout.at(node.index % width(), node.index / width(), x, y, z);}

    boolean matches(World world, Node node, Part part) {
        ChunkCoordinates pos = position(node, part);
        return world.getBlock(pos.posX, pos.posY, pos.posZ) == DysonNodeBlock.INSTANCE
                && world.getBlockMetadata(pos.posX, pos.posY, pos.posZ) == part.kind;
    }

    private boolean loaded(World world, ChunkCoordinates pos) {
        return world.getChunkProvider().chunkExists(pos.posX >> 4, pos.posZ >> 4);
    }

    boolean platformLoaded(World world, Node node) {
        for (int x = -1; x <= 1; x += 2) {
            for (int z = -1; z <= 1; z += 2) if (!loaded(world, position(node, x, 0, z))) return false;
        }
        return true;
    }

    boolean platform(World world, Node node) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) if (!matches(world, node, part(x, 0, z))) return false;
        }
        if (!matches(world, node, part(2, 1, 0))) return false;
        ChunkCoordinates pad = position(node, 0, 1, 0);
        return DysonDocking.safe(world, pad.posX, pad.posY, pad.posZ);
    }

    boolean complete(WorldServer world, Node node) {
        for (Part part : parts(node.type)) {
            ChunkCoordinates pos = position(node, part);
            load(world, pos);
            if (!matches(world, node, part)) return false;
        }
        return platform(world, node);
    }

    private void load(WorldServer world, ChunkCoordinates pos) {
        if (!loaded(world, pos)) world.theChunkProviderServer.loadChunk(pos.posX >> 4, pos.posZ >> 4);
    }

    /** Load destination chunks only for accepted work. Revisit stored progress against world blocks before continuing. */
    int advance(WorldServer world, Node node) {
        List<Part> parts = parts(node.type);
        int until = Math.min(parts.size(), node.paid * PARTS_PER_BATCH);
        int limit = Math.min(until, node.cursor + PARTS_PER_BATCH);
        for (; node.cursor < limit; node.cursor++) {
            Part part = parts.get(node.cursor);
            ChunkCoordinates pos = position(node, part);
            load(world, pos);
            if (matches(world, node, part)) continue;
            if ((!world.isAirBlock(pos.posX, pos.posY, pos.posZ) && !(node.repairing && world.getBlock(pos.posX, pos.posY, pos.posZ) == DysonNodeBlock.INSTANCE))
                    || !world.setBlock(pos.posX, pos.posY, pos.posZ, DysonNodeBlock.INSTANCE, part.kind, 3)
                    || !matches(world, node, part)) return BLOCKED;
        }
        return node.cursor;
    }

    boolean saveBlocks(WorldServer world, Node node) {
        IChunkLoader loader = world.theChunkProviderServer.currentChunkLoader;
        if (!(loader instanceof AnvilChunkLoader)) return false;
        Map<Long, List<Part>> chunks = new HashMap<>();
        for (Part part : parts(node.type)) {
            ChunkCoordinates pos = position(node, part);
            long key = ((long) (pos.posX >> 4) << 32) | ((pos.posZ >> 4) & 0xffffffffL);
            chunks.computeIfAbsent(key, ignored -> new ArrayList<>()).add(part);
        }
        try {
            for (long key : chunks.keySet()) loader.saveChunk(world, world.getChunkFromChunkCoords((int) (key >> 32), (int) key));
            ThreadedFileIOBase.threadedIOInstance.waitForFinish();
            int blockId = Block.getIdFromBlock(DysonNodeBlock.INSTANCE);
            for (Map.Entry<Long, List<Part>> entry : chunks.entrySet()) {
                long key = entry.getKey();
                try (DataInputStream in = RegionFileCache.getChunkInputStream(((AnvilChunkLoader) loader).chunkSaveLocation,
                        (int) (key >> 32), (int) key)) {
                    if (in == null) return false;
                    NBTTagList sections = CompressedStreamTools.read(in).getCompoundTag("Level").getTagList("Sections", NBT.TAG_COMPOUND);
                    NBTTagCompound[] byHeight = new NBTTagCompound[16];
                    for (int i = 0; i < sections.tagCount(); i++) {
                        NBTTagCompound section = sections.getCompoundTagAt(i);
                        byHeight[section.getByte("Y") & 15] = section;
                    }
                    for (Part part : entry.getValue()) {
                        ChunkCoordinates pos = position(node, part);
                        NBTTagCompound section = byHeight[pos.posY >> 4];
                        if (section == null) return false;
                        int index = (pos.posY & 15) << 8 | (pos.posZ & 15) << 4 | pos.posX & 15;
                        byte[] ids = section.getByteArray("Blocks"), add = section.getByteArray("Add");
                        int saved = (ids[index] & 255) | (nibble(add, index) << 8);
                        if (saved != blockId || nibble(section.getByteArray("Data"), index) != part.kind) return false;
                    }
                }
            }
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            FMLLog.warning("Cannot save Dyson node %s: %s", node.index, e.toString());
        }
        return false;
    }

    private static int nibble(byte[] values, int index) {
        return values.length == 0 ? 0 : (values[index >> 1] >> ((index & 1) * 4)) & 15;
    }

    Node audit(WorldServer world) {
        if (nodes.isEmpty()) return null;
        // Revalidate loaded construction without keeping every node chunk loaded.
        List<Node> values = new ArrayList<>(nodes.values());
        Node node = values.get(Math.floorMod(lastAudit++, values.size()));
        if (!node.accepted || !node.healthy) return null;
        if (platformLoaded(world, node) && !platform(world, node)) return node;
        for (Part part : parts(node.type)) {
            ChunkCoordinates pos = position(node, part);
            if (loaded(world, pos) && !matches(world, node, part)) return node;
        }
        return null;
    }

    NBTTagCompound save() {
        NBTTagCompound tag = new NBTTagCompound();
        if (layout == null) return tag;
        tag.setInteger("dimension", layout.dimension);
        tag.setInteger("x", layout.x);
        tag.setInteger("y", layout.y);
        tag.setInteger("z", layout.z);
        tag.setInteger("rotation", layout.rotation);
        NBTTagList list = new NBTTagList();
        for (Node node : nodes.values()) list.appendTag(node.save());
        tag.setTag("nodes", list);
        return tag;
    }

    void load(NBTTagCompound tag) {
        if (!tag.hasKey("dimension")) return;
        layout = new DysonLayout(tag.getInteger("dimension"), tag.getInteger("x"), tag.getInteger("y"),
                tag.getInteger("z"), tag.getInteger("rotation"));
        NBTTagList list = tag.getTagList("nodes", NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            Node node = new Node(list.getCompoundTagAt(i));
            nodes.put(node.index, node);
            if (!node.accepted || node.repairing) building = node;
        }
    }

    static final class Node {
        final int index, level;
        final UUID research;
        UUID buildId;
        int type;
        long maintenanceUntil, trialTicks, trialTick = -1, trialGas;
        double trialTemperature, fieldPeakTemperature;
        long fieldEU;
        boolean repairing;
        final DysonThermal thermal = new DysonThermal();
        final DysonResidence residence = new DysonResidence();
        UUID station, receipt, serviceId;
        int cursor, paid;
        boolean accepted, running, healthy;

        Node(int index, int level, UUID station, UUID research, UUID buildId) {
            this.index = index;
            this.level = level;
            this.station = station;
            this.research = research;
            this.buildId = buildId;
        }

        Node(NBTTagCompound tag) {
            this(tag.getInteger("index"), tag.getInteger("level"), readUuid(tag, "station"), readUuid(tag, "research"), readUuid(tag, "buildId"));
            type = tag.getInteger("type");
            maintenanceUntil = tag.getLong("maintenanceUntil");
            trialTicks = tag.getLong("trialTicks"); trialGas = tag.getLong("trialGas"); trialTemperature = tag.getDouble("trialTemperature");
            repairing = tag.getBoolean("repairing");
            thermal.load(tag.getCompoundTag("thermal"));
            residence.load(tag.getCompoundTag("residence"));
            fieldEU = Math.max(0, tag.getLong("fieldEU")); fieldPeakTemperature = tag.getDouble("fieldPeakTemperature");
            paid = tag.getInteger("paid");
            accepted = tag.getBoolean("accepted");
            running = tag.getBoolean("running");
            healthy = tag.getBoolean("healthy");
            receipt = readUuid(tag, "receipt");
            serviceId = readUuid(tag, "serviceId");
        }

        boolean open() {return accepted && healthy && !repairing;}
        boolean collecting() {return open() && running;}

        NBTTagCompound save() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("type", type);
            tag.setLong("maintenanceUntil", maintenanceUntil);
            tag.setLong("trialTicks", trialTicks); tag.setLong("trialGas", trialGas); tag.setDouble("trialTemperature", trialTemperature);
            tag.setBoolean("repairing", repairing);
            tag.setTag("thermal", thermal.save());
            tag.setTag("residence", residence.save());
            tag.setLong("fieldEU", fieldEU); tag.setDouble("fieldPeakTemperature", fieldPeakTemperature);
            tag.setInteger("index", index);
            tag.setInteger("level", level);
            tag.setInteger("paid", paid);
            tag.setBoolean("accepted", accepted);
            tag.setBoolean("healthy", healthy);
            tag.setBoolean("running", running);
            writeUuid(tag, "station", station);
            writeUuid(tag, "research", research);
            writeUuid(tag, "buildId", buildId);
            if (receipt != null) writeUuid(tag, "receipt", receipt);
            if (serviceId != null) writeUuid(tag, "serviceId", serviceId);
            return tag;
        }
    }
}
