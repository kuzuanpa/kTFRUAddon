package cn.kuzuanpa.ktfruaddon.space.dyson;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.Facing;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonLayout.*;

/** MCEdit Alpha assets use a named palette so block IDs can change between modpacks. */
final class DysonSchematic {
    static final int WALL_TRANSIT_VERSION = 6, CURRENT_VERSION = WALL_TRANSIT_VERSION;
    private static final String DIRECTORY = "/assets/ktfruaddon/schematics/dyson/";
    private static final String STRUCTURE = "ktfruaddon:dysonNodeStructure", TRANSIT = "ktfruaddon:dysonTransitTerminal";
    private static final int WORLD_HEIGHT = 256;

    final List<Part> parts;
    final boolean indoorOnly;
    final List<ChunkCoordinates> lifts;
    final ChunkCoordinates landing, terminal, link, innerHatch, outerHatch;
    private final ChunkCoordinates[] wallLinks = new ChunkCoordinates[4];
    private final int[][] cabins;
    private final int span;
    private final Part[] deck;

    static DysonSchematic forType(int type, int version, int spacing) {
        if (version >= WALL_TRANSIT_VERSION) {
            return spacing == EXPANDED_SPACING ? WallTransit.LONG[type == 4 ? 2 : type == 2 ? 1 : 0]
                    : WallTransit.SHORT[type == 4 ? 2 : type == 2 ? 1 : 0];
        }
        if (version == 1) return type == 4 ? Legacy.RESIDENCE : Legacy.STATION;
        if (version == 2) {
            if (spacing == EXPANDED_SPACING) return type == 4 ? Expanded.RESIDENCE : Expanded.STATION;
            return type == 4 ? Compact.RESIDENCE : Compact.STATION;
        }
        if (version == 3 || type == 4) {
            return spacing == EXPANDED_SPACING ? Indoor.LONG[type == 4 ? 2 : type == 2 ? 1 : 0]
                    : Indoor.SHORT[type == 4 ? 2 : type == 2 ? 1 : 0];
        }
        if (version == 4) {
            if (spacing == EXPANDED_SPACING) return type == 2 ? Armored.LONG_MAINTENANCE : Armored.LONG_STATION;
            return type == 2 ? Armored.SHORT_MAINTENANCE : Armored.SHORT_STATION;
        }
        if (spacing == EXPANDED_SPACING) return type == 2 ? SlimHull.LONG_MAINTENANCE : SlimHull.LONG_STATION;
        return type == 2 ? SlimHull.SHORT_MAINTENANCE : SlimHull.SHORT_STATION;
    }

    private static final class Legacy {
        private static final DysonSchematic STATION = load("station", SPACING);
        private static final DysonSchematic RESIDENCE = load("residence", SPACING);
    }

    private static final class Compact {
        private static final DysonSchematic STATION = load("station_link", SPACING);
        private static final DysonSchematic RESIDENCE = load("residence_tower", SPACING);
    }

    private static final class Expanded {
        private static final DysonSchematic STATION = load("station_link", EXPANDED_SPACING);
        private static final DysonSchematic RESIDENCE = load("residence_tower", EXPANDED_SPACING);
    }

    private static final class Beam {
        private static final List<Part> PARTS = loadBeam();
    }

    private static final class Indoor {
        private static final DysonSchematic[] LONG = loadAll(EXPANDED_SPACING), SHORT = loadAll(SPACING);

        private static DysonSchematic[] loadAll(int spacing) {
            return new DysonSchematic[] {load("station_indoor", spacing), load("maintenance_indoor", spacing),
                    load("residence_atrium", spacing)};
        }
    }

    private static final class Armored {
        private static final DysonSchematic LONG_STATION = load("station_hull", EXPANDED_SPACING);
        private static final DysonSchematic LONG_MAINTENANCE = load("maintenance_hull", EXPANDED_SPACING);
        private static final DysonSchematic SHORT_STATION = load("station_hull", SPACING);
        private static final DysonSchematic SHORT_MAINTENANCE = load("maintenance_hull", SPACING);
    }

    private static final class SlimHull {
        private static final DysonSchematic LONG_STATION = load("station_slim_hull", EXPANDED_SPACING);
        private static final DysonSchematic LONG_MAINTENANCE = load("maintenance_slim_hull", EXPANDED_SPACING);
        private static final DysonSchematic SHORT_STATION = load("station_slim_hull", SPACING);
        private static final DysonSchematic SHORT_MAINTENANCE = load("maintenance_slim_hull", SPACING);
    }

    private static final class WallTransit {
        private static final DysonSchematic[] LONG = loadAll(EXPANDED_SPACING), SHORT = loadAll(SPACING);

        private static DysonSchematic[] loadAll(int spacing) {
            return new DysonSchematic[] {load("station_wall_transit", spacing), load("maintenance_wall_transit", spacing),
                    load("residence_wall_transit", spacing)};
        }
    }

    private DysonSchematic(List<Part> parts, Properties markers, int spacing) {
        this.parts = Collections.unmodifiableList(parts);
        span = spacing;
        deck = new Part[span * span];
        landing = point(markers, "landing");
        indoorOnly = Boolean.parseBoolean(markers.getProperty("indoorOnly", "false"));
        innerHatch = markers.containsKey("innerHatch") ? point(markers, "innerHatch") : null;
        outerHatch = markers.containsKey("outerHatch") ? point(markers, "outerHatch") : null;
        String[] rooms = markers.getProperty("cabin", "").split(";");
        cabins = new int[rooms.length][];
        for (int i = 0; i < rooms.length; i++) cabins[i] = coordinates(rooms[i], 6);
        ChunkCoordinates foundTerminal = null, foundLink = null;
        int wallLinkCount = 0;
        List<ChunkCoordinates> foundLifts = new ArrayList<>();
        for (Part part : parts) {
            if (part.y == 0) deck[deckIndex(part.x, part.z)] = part;
            if (part.kind == DOCK) {
                if (foundTerminal != null) throw new IllegalArgumentException("Duplicate return terminal");
                foundTerminal = point(part);
            }
            if (part.kind == LINK_TERMINAL) {
                if (foundLink != null) throw new IllegalArgumentException("Duplicate node link terminal");
                foundLink = point(part);
            }
            if (part.kind >= FIRST_WALL_LINK && part.kind <= LAST_WALL_LINK) {
                int index = part.kind - FIRST_WALL_LINK, side = part.kind - LINK_TERMINAL;
                int dx = Facing.offsetsXForSide[side], dz = Facing.offsetsZForSide[side];
                if (wallLinks[index] != null || inCabin(part.x, part.y, part.z)
                        || !inCabin(part.x - dx, part.y, part.z - dz)) {
                    throw new IllegalArgumentException("Duplicate or misplaced wall terminal");
                }
                wallLinks[index] = point(part);
                wallLinkCount++;
            }
            if (part.kind == DECK_LIFT) foundLifts.add(point(part));
        }
        if (foundTerminal == null) throw new IllegalArgumentException("Missing return terminal");
        terminal = foundTerminal;
        link = foundLink;
        if (wallLinkCount > 0 && (!indoorOnly || wallLinkCount != wallLinks.length || link != null)) {
            throw new IllegalArgumentException("Expected one wall terminal per horizontal direction");
        }
        foundLifts.sort(Comparator.comparingInt(pos -> pos.posY));
        lifts = Collections.unmodifiableList(foundLifts);
        for (ChunkCoordinates lift : lifts) {
            if (!inCabin(lift.posX - 1, lift.posY, lift.posZ)) throw new IllegalArgumentException("Missing lift landing");
        }
        for (int x = landing.posX - 1; x <= landing.posX + 1; x++) {
            for (int z = landing.posZ - 1; z <= landing.posZ + 1; z++) {
                if (!contains(x, landing.posY - 1, z, PAD)
                        || (indoorOnly && (!inCabin(x, landing.posY, z) || !inCabin(x, landing.posY + 1, z)))) {
                    throw new IllegalArgumentException("Missing landing pad");
                }
            }
        }
        if (indoorOnly) {
            if (!inCabin(terminal.posX, terminal.posY, terminal.posZ) || innerHatch != null || outerHatch != null
                    || (!hasWallLinks() && (link == null || !inCabin(link.posX, link.posY, link.posZ)))) {
                throw new IllegalArgumentException("Indoor terminals must be reachable without an exterior hatch");
            }
        } else {
            requireHatch(innerHatch);
            requireHatch(outerHatch);
        }
    }

    boolean hasWallLinks() {return wallLinks[0] != null;}

    /** Returns a local horizontal side, 0 for a legacy link, or -1 at other positions. */
    int linkDirection(int x, int y, int z) {
        ChunkCoordinates target = new ChunkCoordinates(x, y, z);
        if (target.equals(link)) return 0;
        for (int i = 0; i < wallLinks.length; i++) if (target.equals(wallLinks[i])) return i + 2;
        return -1;
    }

    private void requireHatch(ChunkCoordinates hatch) {
        if (hatch == null || !contains(hatch.posX, hatch.posY, hatch.posZ, HATCH)
                || !contains(hatch.posX, hatch.posY + 1, hatch.posZ, HATCH_TOP)
                || !contains(hatch.posX + 1, hatch.posY, hatch.posZ, HATCH_CONTROL)) {
            throw new IllegalArgumentException("Missing pressure hatch or control at " + hatch);
        }
    }

    private boolean contains(int x, int y, int z, int kind) {
        return parts.stream().anyMatch(part -> part.x == x && part.y == y && part.z == z && part.kind == kind);
    }

    boolean inCabin(int x, int y, int z) {
        for (int[] room : cabins) {
            if (x >= room[0] && y >= room[1] && z >= room[2] && x <= room[3] && y <= room[4] && z <= room[5]) return true;
        }
        return false;
    }

    boolean arrivalClearance(int x, int y, int z) {
        if (Math.abs(x - landing.posX) <= 1 && Math.abs(z - landing.posZ) <= 1
                && y >= landing.posY && y <= landing.posY + 1) return true;
        for (ChunkCoordinates lift : lifts) {
            if (x == lift.posX - 1 && z == lift.posZ && y >= lift.posY && y <= lift.posY + 1) return true;
        }
        return false;
    }

    Part floor(int x, int z) {
        return x < -span / 2 || x >= span / 2 || z < -span / 2 || z >= span / 2 ? null : deck[deckIndex(x, z)];
    }

    private int deckIndex(int x, int z) {return (z + span / 2) * span + x + span / 2;}

    private static ChunkCoordinates point(Part part) {return new ChunkCoordinates(part.x, part.y, part.z);}

    private static ChunkCoordinates point(Properties markers, String key) {
        int[] xyz = coordinates(markers.getProperty(key, ""), 3);
        return new ChunkCoordinates(xyz[0], xyz[1], xyz[2]);
    }

    private static int[] coordinates(String value, int length) {
        String[] fields = value.split(",");
        if (fields.length != length) throw new IllegalArgumentException("Invalid schematic coordinates: " + value);
        int[] result = new int[length];
        for (int i = 0; i < length; i++) result[i] = Integer.parseInt(fields[i].trim());
        return result;
    }

    private static DysonSchematic load(String name, int spacing) {
        try (InputStream schematic = open(name + ".schematic"); InputStream metadata = open(name + ".properties")) {
            NBTTagCompound tag = CompressedStreamTools.readCompressed(schematic);
            Properties markers = new Properties();
            markers.load(metadata);
            List<Part> parts = readParts(tag, -SPACING / 2, SPACING / 2, -SPACING / 2, SPACING / 2);
            if (spacing == EXPANDED_SPACING) {
                // Four copies of the half-beam meet adjacent nodes at the grid seam.
                for (Part part : Beam.PARTS) {
                    int positive = SPACING / 2 + part.z, negative = -positive - 1;
                    parts.add(new Part(part.x, part.y, positive, part.kind));
                    parts.add(new Part(part.x, part.y, negative, part.kind));
                    parts.add(new Part(positive, part.y, part.x, part.kind));
                    parts.add(new Part(negative, part.y, part.x, part.kind));
                }
            }
            parts.sort(Comparator.comparingInt((Part part) -> part.x >> 4).thenComparingInt(part -> part.z >> 4));
            return new DysonSchematic(parts, markers, spacing);
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Cannot read Dyson schematic " + name, e);
        }
    }

    private static InputStream open(String name) throws IOException {
        InputStream stream = DysonSchematic.class.getResourceAsStream(DIRECTORY + name);
        if (stream == null) throw new IOException("Missing resource " + name);
        return stream;
    }

    private static List<Part> loadBeam() {
        try (InputStream stream = open("beam.schematic")) {
            return readParts(CompressedStreamTools.readCompressed(stream), -2, 3, 0, (EXPANDED_SPACING - SPACING) / 2);
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Cannot read Dyson bridge schematic", e);
        }
    }

    private static List<Part> readParts(NBTTagCompound tag, int minX, int maxX, int minZ, int maxZ) {
        int width = tag.getShort("Width"), height = tag.getShort("Height"), length = tag.getShort("Length");
        int originX = tag.getInteger("WEOffsetX"), originY = tag.getInteger("WEOffsetY"), originZ = tag.getInteger("WEOffsetZ");
        if (!"Alpha".equals(tag.getString("Materials")) || width <= 0 || length <= 0 || height <= 0
                || originX < minX || originX > maxX - width || originZ < minZ || originZ > maxZ - length
                || originY < -HEIGHT || originY > WORLD_HEIGHT - HEIGHT - height
                || tag.getTagList("Entities", 10).tagCount() != 0 || tag.getTagList("TileEntities", 10).tagCount() != 0) {
            throw new IllegalArgumentException("Invalid MCEdit Alpha dimensions or contents");
        }
        int size = width * height * length;
        byte[] blocks = tag.getByteArray("Blocks"), data = tag.getByteArray("Data"), add = tag.getByteArray("AddBlocks");
        NBTTagCompound palette = tag.getCompoundTag("SchematicaMapping");
        int structureId = palette.getShort(STRUCTURE) & 0xffff, transitId = palette.getShort(TRANSIT) & 0xffff;
        if (blocks.length != size || data.length != size || add.length != 0 && add.length != (size + 1) / 2
                || structureId == 0 || structureId > 4095 || transitId > 4095 || transitId == structureId) {
            throw new IllegalArgumentException("Invalid block arrays or palette");
        }
        List<Part> parts = new ArrayList<>();
        for (int index = 0; index < size; index++) {
            int id = blocks[index] & 255;
            if (add.length != 0) id |= ((add[index >> 1] >> ((index & 1) * 4)) & 15) << 8;
            if (id == 0) continue;
            int kind = data[index] & 15;
            if (id == transitId && kind <= LAST_WALL_LINK - LINK_TERMINAL) kind += LINK_TERMINAL;
            else if (id != structureId || kind == HATCH_OPEN || kind == HATCH_TOP_OPEN) {
                throw new IllegalArgumentException("Unexpected structural ID or state " + id + ":" + kind);
            }
            parts.add(new Part(index % width + originX, index / (width * length) + originY,
                    index / width % length + originZ, kind));
        }
        return parts;
    }
}
