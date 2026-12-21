package cn.kuzuanpa.ktfruaddon.space.dyson;

import cpw.mods.fml.common.FMLLog;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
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
import java.util.concurrent.ThreadLocalRandom;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonLayout.*;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.readUuid;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.writeUuid;

final class DysonConstruction {
    static final int EU_PER_BATCH = 2048;
    private static final int LEGACY_BATCH_SIZE = 16, SCHEMATIC_BATCH_SIZE = 128, ARMORED_BATCH_SIZE = 256;
    private static final int SLIM_HULL_BATCH_SIZE = 192;
    private static final int BASE_PARTS = 620;
    private static final double BASE_LIGHT_PER_LEVEL = 4096;
    static final int BLOCKED = -1;

    private static final int[] NODE_COUNTS = new int[DysonSphere.lengthXFromSize.length];
    static {
        for (byte size = 0; size < NODE_COUNTS.length; size++) {
            for (int y = 0; y < DysonSphere.lengthYFromSize[size]; y++) NODE_COUNTS[size] += DysonSphere.getValidNodesInARow(size, y);
        }
    }

    static int nodeCount(byte size) {return NODE_COUNTS[size];}
    /** Equal mean node level and sail fill give the same total light as a complete size 0 shell. */
    private static double lightScale(byte size) {return nodeCount(DysonProjects.FIRST_SIZE) / (double) nodeCount(size);}
    static double lightPerLevel(byte size) {return BASE_LIGHT_PER_LEVEL * lightScale(size);}

    final DysonSphere sphere;
    final int width, height;
    final double lightPerLevel, lightPerSail;
    final Map<Integer, Node> nodes = new TreeMap<>();
    DysonLayout layout;
    Node building;
    private int lastAudit;
    private DysonWorkChunks workChunks;

    DysonConstruction(DysonSphere sphere) {
        this.sphere = sphere;
        width = sphere == null ? 0 : DysonSphere.lengthXFromSize[sphere.size];
        height = sphere == null ? 0 : DysonSphere.lengthYFromSize[sphere.size];
        lightPerLevel = sphere == null ? 0 : lightPerLevel(sphere.size);
        lightPerSail = sphere == null ? 0 : DysonOrbit.lightPerSail() * lightScale(sphere.size);
    }

    static int cost(int level) {return cost(level, 0);}
    static int cost(int level, int type) {
        // AR's size-specific progress scale is not a structural cargo cost.
        int parts = level == 1 ? BASE_PARTS / 2 : BASE_PARTS * (level - 1);
        return (int) Math.ceil(parts * DysonLayout.parts(type).size() / (double) PARTS.size());
    }

    double coreLight(Node node) {return lightPerLevel * node.level;}
    double lightProduction(Node node) {
        return node.collecting() ? coreLight(node) + node.absorbedSails * lightPerSail : 0;
    }

    static int batchSize(int type, int templateVersion) {
        if (templateVersion == 0) return LEGACY_BATCH_SIZE;
        if (templateVersion < 4 || type == 4) return SCHEMATIC_BATCH_SIZE;
        return templateVersion == 4 ? ARMORED_BATCH_SIZE : SLIM_HULL_BATCH_SIZE;
    }

    void absorbSails(DysonOrbit orbit, long sailTime) {
        absorbSails(orbit, sailTime, ThreadLocalRandom.current());
    }

    void absorbSails(DysonOrbit orbit, long sailTime, Random random) {
        if (nodes.isEmpty()) return;
        List<Node> collectors = new ArrayList<>();
        double capacity = 0;
        for (Node node : nodes.values()) {
            // Pre-cap saves may already exceed the limit. Never discard their permanent sails.
            if (!node.collecting() || node.absorbedSails >= node.sailCapacity()) continue;
            collectors.add(node);
            capacity += node.sailCapacity() - node.absorbedSails;
        }
        if (collectors.isEmpty()) return;
        double remaining = orbit.absorb(sailTime, capacity);
        if (remaining == capacity) {
            for (Node node : collectors) node.absorbedSails = node.sailCapacity();
            return;
        }
        while (remaining > 0 && !collectors.isEmpty()) {
            int index = random.nextInt(collectors.size());
            Node node = collectors.get(index);
            double take = Math.min(remaining, Math.min(1, node.sailCapacity() - node.absorbedSails));
            node.absorbedSails += take;
            remaining -= take;
            if (node.absorbedSails >= node.sailCapacity()) {
                collectors.set(index, collectors.get(collectors.size() - 1));
                collectors.remove(collectors.size() - 1);
            }
        }
    }

    double absorbedSails() {
        double total = 0;
        for (Node node : nodes.values()) total += node.absorbedSails;
        return total;
    }

    static boolean hasBlueprint(DysonSphere sphere, int x, int y) {
        return sphere != null && DysonSphere.getMinimumDysonSphereNodeLevel(sphere.size, x, y) > 0
                && DysonSphere.isValidBlueprint(sphere.size, x, y, sphere.getNodeLevel(x, y), sphere.getNodeType(x, y));
    }

    int nextNode() {
        for (int index = 0; index < width * height; index++) {
            if (!nodes.containsKey(index) && hasBlueprint(sphere, index % width, index / width)) return index;
        }
        return -1;
    }

    Node node(int x, int y) {
        return x < 0 || y < 0 || x >= width || y >= height ? null : nodes.get(y * width + x);
    }

    Node nodeAt(int x, int z) {
        if (layout == null) return null;
        Cell cell = layout.cell(x, z);
        return node(cell.column, cell.row);
    }

    boolean open(int x, int y, int z) {
        Node node = nodeAt(x, z);
        if (node == null || !node.open()) return false;
        Cell cell = layout.cell(x, z);
        int height = y - layout.y;
        return node.templateVersion > 0 ? template(node).inCabin(cell.x, height, cell.z)
                : height > 0 && height <= (node.type == 4 ? 48 : 24) && inCore(cell.x, cell.z, node.type);
    }

    boolean pressurized(int x, int y, int z) {
        Node node = nodeAt(x, z);
        if (node == null || !node.open() || node.templateVersion == 0) return false;
        Cell cell = layout.cell(x, z);
        int height = y - layout.y;
        DysonSchematic schematic = template(node);
        // The separate lower room of the maintenance node is a vacuum test chamber.
        return (node.type != 2 || !schematic.indoorOnly || height >= 0) && schematic.inCabin(cell.x, height, cell.z);
    }

    boolean editable(int x, int y, int z) {
        if (!open(x, y, z)) return false;
        Node node = nodeAt(x, z);
        Cell cell = layout.cell(x, z);
        if (node.templateVersion > 0) return !template(node).arrivalClearance(cell.x, y - layout.y, cell.z);
        return y > layout.y + 2 || Math.abs(cell.x) > 1 || Math.abs(cell.z) > 1;
    }

    boolean walkable(int x, int y, int z) {
        if (open(x, y, z)) return true;
        Node node = nodeAt(x, z);
        if (node == null || !node.open() || y <= layout.y) return false;
        Cell cell = layout.cell(x, z);
        return node.templateVersion > 0 ? !template(node).indoorOnly && y <= layout.y + 3 && template(node).floor(cell.x, cell.z) != null
                : y <= layout.y + 6 && inBeam(cell.x, cell.z);
    }

    ChunkCoordinates position(Node node, Part part) {return position(node, part.x, part.y, part.z);}
    ChunkCoordinates position(Node node, int x, int y, int z) {return layout.at(node.index % width, node.index / width, x, y, z);}

    ChunkCoordinates landing(Node node) {
        return node.templateVersion > 0 ? position(node, template(node).landing) : position(node, 0, 1, 0);
    }

    ChunkCoordinates terminal(Node node) {
        return node.templateVersion > 0 ? position(node, template(node).terminal) : position(node, 2, 1, 0);
    }

    ChunkCoordinates position(Node node, ChunkCoordinates local) {return position(node, local.posX, local.posY, local.posZ);}

    DysonSchematic template(Node node) {return DysonSchematic.forType(node.type, node.templateVersion, spacing());}
    int spacing() {return layout == null ? EXPANDED_SPACING : layout.spacing;}
    List<Part> parts(Node node) {return node.templateVersion > 0 ? template(node).parts : DysonLayout.parts(node.type);}

    ChunkCoordinates liftDestination(Node node, int x, int y, int z, boolean descending) {
        if (node.templateVersion == 0) return null;
        List<ChunkCoordinates> lifts = template(node).lifts;
        Cell cell = layout.cell(x, z);
        for (int i = 0; i < lifts.size(); i++) {
            ChunkCoordinates lift = lifts.get(i);
            if (lift.posX != cell.x || lift.posY != y - layout.y || lift.posZ != cell.z) continue;
            int next = i + (descending ? -1 : 1);
            if (next < 0 || next >= lifts.size()) return null;
            lift = lifts.get(next);
            return position(node, lift.posX - 1, lift.posY, lift.posZ);
        }
        return null;
    }

    private static boolean matchesKind(int expected, int actual) {
        return actual == expected || expected == HATCH && actual == HATCH_OPEN || expected == HATCH_TOP && actual == HATCH_TOP_OPEN;
    }

    private boolean matches(World world, ChunkCoordinates pos, int kind, boolean allowOpenHatches) {
        if (world.getBlock(pos.posX, pos.posY, pos.posZ) != structuralBlock(kind)) return false;
        int actual = world.getBlockMetadata(pos.posX, pos.posY, pos.posZ);
        if (kind >= LINK_TERMINAL) return (kind & 15) == actual;
        return allowOpenHatches ? matchesKind(kind, actual) : kind == actual;
    }

    private static Block structuralBlock(int kind) {
        return kind >= LINK_TERMINAL ? DysonNodeBlock.TRANSIT : DysonNodeBlock.INSTANCE;
    }

    private boolean loaded(World world, ChunkCoordinates pos) {
        return world.getChunkProvider().chunkExists(pos.posX >> 4, pos.posZ >> 4);
    }

    boolean platformLoaded(World world, Node node) {
        ChunkCoordinates pad = landing(node);
        for (int x = -1; x <= 1; x += 2) {
            for (int z = -1; z <= 1; z += 2) {
                if (!loaded(world, new ChunkCoordinates(pad.posX + x, pad.posY - 1, pad.posZ + z))) return false;
            }
        }
        return loaded(world, terminal(node));
    }

    void loadPlatform(WorldServer world, Node node) {
        ChunkCoordinates pad = landing(node);
        // Only the pad and its terminal are needed to admit a player.
        for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) {
            load(world, new ChunkCoordinates(pad.posX + x, pad.posY - 1, pad.posZ + z), false);
        }
        load(world, terminal(node), false);
    }

    boolean platform(World world, Node node) {
        ChunkCoordinates pad = landing(node);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (!matches(world, new ChunkCoordinates(pad.posX + x, pad.posY - 1, pad.posZ + z), PAD, true)) return false;
            }
        }
        return matches(world, terminal(node), DOCK, true) && DysonDocking.safe(world, pad.posX, pad.posY, pad.posZ);
    }

    void useHatch(EntityPlayerMP player, int x, int y, int z) {
        Node node = nodeAt(x, z);
        if (node == null || node.templateVersion == 0 || !node.open()) return;
        DysonSchematic schematic = template(node);
        ChunkCoordinates inner = schematic.innerHatch, outer = schematic.outerHatch;
        if (inner == null || outer == null) return;
        Cell cell = layout.cell(x, z);
        boolean inside = hatchControl(cell, y - layout.y, inner);
        if (!inside && !hatchControl(cell, y - layout.y, outer)) return;
        ChunkCoordinates hatch = position(node, inside ? inner : outer);
        ChunkCoordinates opposite = position(node, inside ? outer : inner);
        World world = player.worldObj;
        if (!loaded(world, hatch) || !loaded(world, opposite)) return;

        ChunkCoordinates top = new ChunkCoordinates(hatch.posX, hatch.posY + 1, hatch.posZ);
        boolean opened = matches(world, hatch, HATCH_OPEN, false) && matches(world, top, HATCH_TOP_OPEN, false);
        if (!opened) {
            if (!matches(world, hatch, HATCH, false) || !matches(world, top, HATCH_TOP, false)) return;
            ChunkCoordinates oppositeTop = new ChunkCoordinates(opposite.posX, opposite.posY + 1, opposite.posZ);
            if (!matches(world, opposite, HATCH, false) || !matches(world, oppositeTop, HATCH_TOP, false)) {
                player.addChatMessage(new ChatComponentTranslation("ktfru.dyson.hatch.interlocked"));
                return;
            }
        } else if (!world.getEntitiesWithinAABB(EntityLivingBase.class, AxisAlignedBB.getBoundingBox(
                hatch.posX, hatch.posY, hatch.posZ, hatch.posX + 1, hatch.posY + 2, hatch.posZ + 1)).isEmpty()) {
            player.addChatMessage(new ChatComponentTranslation("ktfru.dyson.hatch.obstructed"));
            return;
        }
        setHatchPart(world, hatch, opened ? HATCH : HATCH_OPEN);
        setHatchPart(world, top, opened ? HATCH_TOP : HATCH_TOP_OPEN);
    }

    private static boolean hatchControl(Cell cell, int y, ChunkCoordinates hatch) {
        return cell.x == hatch.posX + 1 && y == hatch.posY && cell.z == hatch.posZ;
    }

    private static void setHatchPart(World world, ChunkCoordinates pos, int state) {
        world.setBlockMetadataWithNotify(pos.posX, pos.posY, pos.posZ, state, 3);
        world.func_147451_t(pos.posX, pos.posY, pos.posZ);
    }

    boolean complete(WorldServer world, Node node) {
        for (Part part : parts(node)) {
            ChunkCoordinates pos = position(node, part);
            load(world, pos, workChunks != null && workChunks.valid(world) && building == node);
            if (!matches(world, pos, part.kind, !node.repairing)) return false;
        }
        return platform(world, node);
    }

    void holdWorkChunks(WorldServer world, long now) {
        if (workChunks == null || !workChunks.valid(world)) {
            releaseWorkChunks();
            workChunks = new DysonWorkChunks(world);
        }
        workChunks.touch(now);
    }

    void expireWorkChunks(long now) {
        if (workChunks != null && workChunks.expired(now)) releaseWorkChunks();
    }

    void releaseWorkChunks() {
        if (workChunks == null) return;
        workChunks.release();
        workChunks = null;
    }

    private void load(WorldServer world, ChunkCoordinates pos, boolean work) {
        if (work) workChunks.load(pos.posX >> 4, pos.posZ >> 4);
        else if (!loaded(world, pos)) world.theChunkProviderServer.loadChunk(pos.posX >> 4, pos.posZ >> 4);
    }

    /** Revisit persisted placements before resuming and leave all unrelated world blocks intact. */
    int advance(WorldServer world, Node node) {
        List<Part> parts = parts(node);
        int batchSize = node.batchSize();
        int limit = Math.min(parts.size(), Math.min(node.paid * batchSize, node.cursor + batchSize));
        boolean hold = workChunks != null && workChunks.valid(world);
        for (; node.cursor < limit; node.cursor++) {
            Part part = parts.get(node.cursor);
            ChunkCoordinates pos = position(node, part);
            load(world, pos, hold);
            if (matches(world, pos, part.kind, !node.repairing)) continue;
            if ((!world.isAirBlock(pos.posX, pos.posY, pos.posZ) && !(node.repairing && DysonNodeBlock.isStructure(world.getBlock(pos.posX, pos.posY, pos.posZ))))
                    || !world.setBlock(pos.posX, pos.posY, pos.posZ, structuralBlock(part.kind), part.kind & 15, 3)
                    || !matches(world, pos, part.kind, false)) return BLOCKED;
        }
        return node.cursor;
    }

    boolean saveBlocks(WorldServer world, Node node) {
        IChunkLoader loader = world.theChunkProviderServer.currentChunkLoader;
        if (!(loader instanceof AnvilChunkLoader)) return false;
        Map<Long, List<Part>> chunks = new HashMap<>();
        for (Part part : parts(node)) {
            ChunkCoordinates pos = position(node, part);
            long key = ((long) (pos.posX >> 4) << 32) | ((pos.posZ >> 4) & 0xffffffffL);
            chunks.computeIfAbsent(key, ignored -> new ArrayList<>()).add(part);
        }
        try {
            for (long key : chunks.keySet()) loader.saveChunk(world, world.getChunkFromChunkCoords((int) (key >> 32), (int) key));
            ThreadedFileIOBase.threadedIOInstance.waitForFinish();
            int blockId = Block.getIdFromBlock(DysonNodeBlock.INSTANCE);
            int transitId = Block.getIdFromBlock(DysonNodeBlock.TRANSIT);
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
                        int meta = nibble(section.getByteArray("Data"), index);
                        if (part.kind >= LINK_TERMINAL ? saved != transitId || meta != (part.kind & 15)
                                : saved != blockId || !matchesKind(part.kind, meta)) return false;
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
        List<Part> parts = parts(node);
        for (int i = 0; i < Math.min(256, parts.size()); i++) {
            Part part = parts.get(node.auditPart);
            node.auditPart = (node.auditPart + 1) % parts.size();
            ChunkCoordinates pos = position(node, part);
            if (loaded(world, pos) && !matches(world, pos, part.kind, true)) return node;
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
        tag.setInteger("spacing", layout.spacing);
        NBTTagList list = new NBTTagList();
        for (Node node : nodes.values()) list.appendTag(node.save());
        tag.setTag("nodes", list);
        return tag;
    }

    void load(NBTTagCompound tag) {
        if (sphere == null || !tag.hasKey("dimension")) return;
        layout = new DysonLayout(tag.getInteger("dimension"), tag.getInteger("x"), tag.getInteger("y"),
                tag.getInteger("z"), tag.getInteger("rotation"), tag.getInteger("spacing"));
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
        double absorbedSails, fieldPeakTemperature;
        long fieldEU;
        boolean repairing;
        final DysonThermal thermal = new DysonThermal();
        final DysonResidence residence = new DysonResidence();
        UUID station, receipt;
        int cursor, paid, auditPart;
        boolean accepted, running, healthy;
        int templateVersion;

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
            templateVersion = tag.hasKey("templateVersion") ? tag.getInteger("templateVersion") : tag.getBoolean("schematic") ? 1 : 0;
            absorbedSails = Math.max(0, tag.getDouble("absorbedSails"));
            repairing = tag.getBoolean("repairing");
            thermal.load(tag.getCompoundTag("thermal"));
            residence.load(tag.getCompoundTag("residence"));
            fieldEU = Math.max(0, tag.getLong("fieldEU")); fieldPeakTemperature = tag.getDouble("fieldPeakTemperature");
            paid = tag.getInteger("paid");
            accepted = tag.getBoolean("accepted");
            running = tag.getBoolean("running");
            healthy = tag.getBoolean("healthy");
            receipt = readUuid(tag, "receipt");
        }

        int batchSize() {return DysonConstruction.batchSize(type, templateVersion);}
        int sailCapacity() {return DysonProjects.SAILS_PER_LEVEL * level;}

        boolean open() {return accepted && healthy && !repairing;}
        boolean collecting() {return open() && running;}

        NBTTagCompound save() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("type", type);
            if (templateVersion > 0) tag.setInteger("templateVersion", templateVersion);
            tag.setDouble("absorbedSails", absorbedSails);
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
            return tag;
        }
    }
}
