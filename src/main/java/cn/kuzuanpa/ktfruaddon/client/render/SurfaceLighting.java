package cn.kuzuanpa.ktfruaddon.client.render;

import java.util.Arrays;

/** Pure surface-light sampling; kept separate from OpenGL so sky/block blending and caching can be tested. */
final class SurfaceLighting {
    // Removing the camera transform can perturb a diagonal unit normal by a few millionths.
    // Keep the Y, X, Z tie order stable so an opaque cell samples the same neighbour.
    private static final float FACE_TIE_EPSILON = 1e-5f;

    interface LightAccess {
        /** Packed Minecraft light; the sign bit marks an opaque cell. */
        int sample(int x, int y, int z);
    }
    private final LightAccess access;
    // A small direct-mapped cache avoids world lookups/boxing for every vertex. Invalidated every draw.
    private final long[] lightKeys = new long[1024];
    private final int[] lightValues = new int[1024], lightStamps = new int[1024];
    private int stamp = 1;

    private enum Face {
        DOWN(0, -1, 0), UP(0, 1, 0), WEST(-1, 0, 0), EAST(1, 0, 0), NORTH(0, 0, -1), SOUTH(0, 0, 1);

        final int dx, dy, dz;
        Face(int dx, int dy, int dz) {this.dx = dx; this.dy = dy; this.dz = dz;}
    }

    private static final class Cell {
        final int[] corners = new int[8];
        int stamp, x, y, z, uniform;
    }

    // A single block spans two interpolation cells per axis. Larger models reuse these
    // slots too, so parity selects a slot but never substitutes for the full coordinates.
    private final Cell[] cells = new Cell[8 * Face.values().length];

    SurfaceLighting(LightAccess access) {
        this.access = access;
        for (int i = 0; i < cells.length; i++) cells[i] = new Cell();
    }

    void reset() {
        if (++stamp == 0) {
            Arrays.fill(lightStamps, 0);
            for (Cell cell : cells) cell.stamp = 0;
            stamp = 1;
        }
    }

    private static int floor(double value) {return (int) Math.floor(value);}

    /** Vanilla-like directional shading in WORLD axes; rotating the camera cannot change it. */
    static float shade(float x, float y, float z) {
        return x * x * 0.6F + y * y * (y >= 0 ? 1 : 0.5F) + z * z * 0.8F;
    }

    int brightness(double x, double y, double z, float nx, float ny, float nz) {
        // Interpolate light at voxel centres, separately for sky and block channels.
        x -= 0.5; y -= 0.5; z -= 0.5;
        int bx = floor(x), by = floor(y), bz = floor(z);
        float ax = Math.abs(nx), ay = Math.abs(ny), az = Math.abs(nz);
        Face face;
        if (ay + FACE_TIE_EPSILON >= ax && ay + FACE_TIE_EPSILON >= az) face = ny >= 0 ? Face.UP : Face.DOWN;
        else if (ax + FACE_TIE_EPSILON >= az) face = nx >= 0 ? Face.EAST : Face.WEST;
        else face = nz >= 0 ? Face.SOUTH : Face.NORTH;

        int slot = (bx & 1) << 2 | (by & 1) << 1 | (bz & 1);
        Cell cell = cells[face.ordinal() * 8 + slot];
        if (cell.stamp != stamp || cell.x != bx || cell.y != by || cell.z != bz)
            loadCell(cell, bx, by, bz, face);
        if (cell.uniform >= 0) return cell.uniform;

        double fx = x - bx, fy = y - by, fz = z - bz, sky = 0, block = 0;
        int i = 0;
        for (int ix = 0; ix < 2; ix++) for (int iy = 0; iy < 2; iy++) for (int iz = 0; iz < 2; iz++) {
            int value = cell.corners[i++];
            double weight = (ix == 0 ? 1 - fx : fx) * (iy == 0 ? 1 - fy : fy) * (iz == 0 ? 1 - fz : fz);
            sky += ((value >> 16) & 255) * weight;
            block += (value & 255) * weight;
        }
        return ((int) Math.round(sky) << 16) | (int) Math.round(block);
    }

    private void loadCell(Cell cell, int bx, int by, int bz, Face face) {
        cell.stamp = 0;
        boolean uniform = true;
        for (int i = 0; i < cell.corners.length; i++) {
            int x = bx + (i >> 2), y = by + ((i >> 1) & 1), z = bz + (i & 1);
            int value = lightAt(x, y, z);
            // Inset mesh faces can lie inside their own opaque controller/part. Sample its outer face.
            if (value < 0) value = maxLight(value, lightAt(x + face.dx, y + face.dy, z + face.dz));
            cell.corners[i] = value & 0x00FF00FF;
            if (cell.corners[i] != cell.corners[0]) uniform = false;
        }
        cell.uniform = uniform ? cell.corners[0] : -1;
        cell.x = bx; cell.y = by; cell.z = bz;
        cell.stamp = stamp;
    }

    static int maxLight(int a, int b) {
        return (Math.max((a >> 16) & 255, (b >> 16) & 255) << 16) | Math.max(a & 255, b & 255);
    }

    private int lightAt(int x, int y, int z) {
        long key = ((long) x & 0x3FFFFFFL) << 38 | ((long) z & 0x3FFFFFFL) << 12 | (y & 4095L);
        int index = (int) ((key ^ (key >>> 32)) * 0x9E3779B9L >>> 22) & 1023;
        if (lightStamps[index] == stamp && lightKeys[index] == key) return lightValues[index];
        int value = access.sample(x, y, z);
        lightKeys[index] = key; lightStamps[index] = stamp; lightValues[index] = value;
        return value;
    }
}
