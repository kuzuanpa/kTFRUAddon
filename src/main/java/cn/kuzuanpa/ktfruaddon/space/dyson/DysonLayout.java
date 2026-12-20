package cn.kuzuanpa.ktfruaddon.space.dyson;

import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldServer;
import zmaster587.advancedRocketry.api.dimension.solar.StellarBody;
import zmaster587.advancedRocketry.api.AdvancedRocketryBiomes;
import zmaster587.advancedRocketry.api.stations.DysonSphere;
import zmaster587.advancedRocketry.dimension.DimensionManager;
import zmaster587.advancedRocketry.dimension.DimensionProperties;
import zmaster587.advancedRocketry.world.provider.WorldProviderSun;

import java.util.*;

final class DysonLayout {
    static final int SPACING = 64, EXPANDED_SPACING = 16 * 16, RADIUS = 12, HEIGHT = 128;
    static final int DECK = 0, BEAM = 1, PAD = 2, DOCK = 3;
    static final int HULL = 4, RIB = 5, WINDOW = 6, LIGHT = 7, COLLECTOR = 8;
    static final int HATCH = 9, HATCH_TOP = 10, HATCH_OPEN = 11, HATCH_TOP_OPEN = 12, HATCH_CONTROL = 13;
    static final int AMBER = 14, GREEN = 15;
    static final int LINK_TERMINAL = 16, DECK_LIFT = 17;
    static final int FIRST_WALL_LINK = LINK_TERMINAL + 2, LAST_WALL_LINK = LINK_TERMINAL + 5;
    static final List<Part> PARTS;
    private static final List<Part> RESIDENCE_PARTS;
    private static final Set<Integer> REGISTERED = new HashSet<>();
    private static final Map<Integer, Part> BY_POSITION = new HashMap<>();

    static {
        List<Part> parts = new ArrayList<>();
        for (int z = -32; z < 32; z++) {
            for (int x = -32; x < 32; x++) {
                if (inCore(x, z)) parts.add(new Part(x, 0, z, Math.abs(x) <= 1 && Math.abs(z) <= 1 ? PAD : DECK));
                else if (Math.abs(x) <= 1 || Math.abs(z) <= 1) parts.add(new Part(x, 0, z, BEAM));
            }
        }
        parts.add(new Part(2, 1, 0, DOCK));
        parts.sort(Comparator.comparingInt((Part part) -> part.x >> 4).thenComparingInt(part -> part.z >> 4));
        for (Part part : parts) BY_POSITION.put(key(part.x, part.y, part.z), part);
        PARTS = Collections.unmodifiableList(parts);
        List<Part> residence = new ArrayList<>(parts);
        for (int z = -24; z <= 24; z++) for (int x = -24; x <= 24; x++) {
            if (inCore(x, z, 4) && part(x, 0, z) == null) residence.add(new Part(x, 0, z, DECK));
        }
        residence.sort(Comparator.comparingInt((Part part) -> part.x >> 4).thenComparingInt(part -> part.z >> 4));
        RESIDENCE_PARTS = Collections.unmodifiableList(residence);
    }

    final int dimension, x, y, z, rotation, spacing;

    DysonLayout(int dimension, int x, int y, int z, int rotation) {this(dimension, x, y, z, rotation, SPACING);}

    DysonLayout(int dimension, int x, int y, int z, int rotation, int spacing) {
        this.dimension = dimension;
        this.x = x;
        this.y = y;
        this.z = z;
        this.rotation = rotation & 3;
        this.spacing = spacing == EXPANDED_SPACING ? EXPANDED_SPACING : SPACING;
    }

    static DysonLayout atSpawn(WorldServer world, int rotation) {
        ChunkCoordinates spawn = world.getSpawnPoint();
        return new DysonLayout(world.provider.dimensionId, spawn.posX & -EXPANDED_SPACING, HEIGHT,
                spawn.posZ & -EXPANDED_SPACING, rotation, EXPANDED_SPACING);
    }

    ChunkCoordinates at(int column, int row, int dx, int dy, int dz) {
        int u = column * spacing + dx, v = row * spacing + dz;
        return new ChunkCoordinates(x + rotateX(u, v, rotation), y + dy, z + rotateZ(u, v, rotation));
    }

    Cell cell(int worldX, int worldZ) {
        int u = localX(worldX - x, worldZ - z), v = localZ(worldX - x, worldZ - z);
        int half = spacing / 2;
        return new Cell(Math.floorDiv(u + half, spacing), Math.floorDiv(v + half, spacing),
                Math.floorMod(u + half, spacing) - half, Math.floorMod(v + half, spacing) - half);
    }

    int localX(int dx, int dz) {return rotateX(dx, dz, (-rotation) & 3);}
    int localZ(int dx, int dz) {return rotateZ(dx, dz, (-rotation) & 3);}

    private static int rotateX(int u, int v, int rotation) {
        switch (rotation) {
            case 1: return -v;
            case 2: return -u;
            case 3: return v;
            default: return u;
        }
    }

    private static int rotateZ(int u, int v, int rotation) {return rotateX(v, -u, rotation);}
    static boolean inCore(int x, int z) {return inCore(x, z, 0);}
    static boolean inCore(int x, int z, int type) {int radius = type == 4 ? 24 : RADIUS; return x * x + z * z <= radius * radius;}
    static List<Part> parts(int type) {return type == 4 ? RESIDENCE_PARTS : PARTS;}
    static boolean inBeam(int x, int z) {return Math.abs(x) <= 1 || Math.abs(z) <= 1;}
    static Part part(int x, int y, int z) {
        if (x < -32 || x >= 32 || z < -32 || z >= 32 || y < 0 || y > 1) return null;
        return BY_POSITION.get(key(x, y, z));
    }
    private static int key(int x, int y, int z) {return (x + 32) + (z + 32) * SPACING + y * SPACING * SPACING;}

    /** Coverage samples use the AR compact longitude index and wrap at the seam. */
    static int coverageOwner(DysonSphere sphere, int sample) {
        int width = DysonConstruction.width(), height = DysonConstruction.height();
        int row = (2 * (sample / width) + 1) * DysonSphere.lengthYFromSize[sphere.size] / (2 * height);
        int count = DysonSphere.getValidNodesInARow(sphere.size, row);
        if (count == 0) return -1;
        int compact = ((2 * (sample % width) + 1) * count + width) / (2 * width) % count;
        for (int column = 0; column < DysonSphere.lengthXFromSize[sphere.size]; column++) {
            if (DysonSphere.getMinimumDysonSphereNodeLevel(sphere.size, column, row) > 0 && compact-- == 0) {
                return row * DysonSphere.lengthXFromSize[sphere.size] + column;
            }
        }
        return -1;
    }

    static boolean isStellar(World world) {return world.provider instanceof WorldProviderSun;}

    static int stellarId(World world) {
        if (!isStellar(world)) return -1;
        DimensionProperties properties = DimensionManager.getInstance().getDimensionProperties(world.provider.dimensionId);
        StellarBody star = properties != null && properties.isSun() ? properties.getStar() : null;
        return star == null ? -1 : star.getId();
    }

    static WorldServer world(int starId, Integer selectedDimension, boolean load) {
        DimensionManager dimensions = DimensionManager.getInstance();
        StellarBody star = dimensions.getStar(starId);
        if (star == null) return null;

        int dimension = selectedDimension != null ? selectedDimension : nextDimension(dimensions);
        if (dimension <= 1) return null;
        WorldServer world = net.minecraftforge.common.DimensionManager.getWorld(dimension);
        if (world != null) return world.provider instanceof DysonStellarWorld && stellarId(world) == starId ? world : null;
        if (!load) return null;
        if (!prepareDimension(dimensions, star, dimension)) return null;
        net.minecraftforge.common.DimensionManager.initDimension(dimension);
        world = net.minecraftforge.common.DimensionManager.getWorld(dimension);
        return world != null && stellarId(world) == starId ? world : null;
    }

    private static int nextDimension(DimensionManager dimensions) {
        // MC 1.7.10 puts the dimension in a signed byte when a player logs in.
        int id = dimensions.getNextFreeDim(100);
        if (id > Byte.MAX_VALUE) id = dimensions.getNextFreeDim(2);
        return id <= Byte.MAX_VALUE ? id : -1;
    }

    static void restoreDimension(int starId, int dimension) {
        DimensionManager dimensions = DimensionManager.getInstance();
        StellarBody star = dimensions.getStar(starId);
        if (star != null && dimension > 1) prepareDimension(dimensions, star, dimension);
    }

    private static boolean prepareDimension(DimensionManager dimensions, StellarBody star, int dimension) {
        boolean known = dimensions.isDimensionCreated(dimension);
        DimensionProperties properties = known ? dimensions.getDimensionProperties(dimension) : new DimensionProperties(dimension);
        if (known && (!properties.isSun() || properties.getStarId() != star.getId())) return false;
        if (net.minecraftforge.common.DimensionManager.isDimensionRegistered(dimension)) {
            WorldProvider provider = net.minecraftforge.common.DimensionManager.createProviderFor(dimension);
            if (!(provider instanceof DysonStellarWorld)) {
                // AR can register the saved properties before the Addon restores its provider.
                if (!known || provider == null || (provider.getClass() != DimensionManager.planetWorldProvider
                        && provider.getClass() != WorldProviderSun.class)
                        || net.minecraftforge.common.DimensionManager.getProviderType(dimension) != dimension
                        || net.minecraftforge.common.DimensionManager.getWorld(dimension) != null) return false;
                net.minecraftforge.common.DimensionManager.unregisterDimension(dimension);
                net.minecraftforge.common.DimensionManager.unregisterProviderType(dimension);
            }
        }
        if (!net.minecraftforge.common.DimensionManager.isDimensionRegistered(dimension)) {
            if (!net.minecraftforge.common.DimensionManager.registerProviderType(dimension, DysonStellarWorld.class, false)) return false;
            net.minecraftforge.common.DimensionManager.registerDimension(dimension, dimension);
            REGISTERED.add(dimension);
        }
        // The native flag lets AR clean up the client provider on disconnect. The Addon folder survives AR's XML reconciliation.
        properties.isNativeDimension = true;
        properties.setAtmosphereDensityDirect(0);
        if (known) return true;
        properties.setName(star.getName());
        properties.setSun(true);
        properties.setStar(star);
        properties.addBiomes(Collections.singletonList(AdvancedRocketryBiomes.spaceBiome));
        return dimensions.registerDim(properties, false);
    }

    static void unregisterDimensions() {
        for (int dimension : REGISTERED) {
            if (net.minecraftforge.common.DimensionManager.isDimensionRegistered(dimension)
                    && net.minecraftforge.common.DimensionManager.createProviderFor(dimension) instanceof DysonStellarWorld) {
                net.minecraftforge.common.DimensionManager.unregisterDimension(dimension);
                net.minecraftforge.common.DimensionManager.unregisterProviderType(dimension);
            }
        }
        REGISTERED.clear();
    }

    static final class Part {
        final int x, y, z, kind;

        Part(int x, int y, int z, int kind) {this.x = x; this.y = y; this.z = z; this.kind = kind;}
    }

    static final class Cell {
        final int column, row, x, z;

        Cell(int column, int row, int x, int z) {this.column = column; this.row = row; this.x = x; this.z = z;}
    }
}
