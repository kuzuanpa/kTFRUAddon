package cn.kuzuanpa.ktfruaddon.client.render;

import java.util.Arrays;

/** Pure surface-light sampling; kept separate from OpenGL so sky/block blending and caching can be tested. */
final class SurfaceLighting {
    interface LightAccess {
        /** Packed Minecraft light; the sign bit marks an opaque cell. */
        int sample(int x, int y, int z);
    }
    private final LightAccess access;
    // A small direct-mapped cache avoids world lookups/boxing for every vertex. Invalidated every draw.
    private final long[] lightKeys = new long[1024];
    private final int[] lightValues = new int[1024], lightStamps = new int[1024];
    private int stamp;

    SurfaceLighting(LightAccess access) {this.access = access;}

    void reset() {
        if (++stamp == 0) {Arrays.fill(lightStamps, 0); stamp = 1;}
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
        double fx = x - bx, fy = y - by, fz = z - bz, sky = 0, block = 0;
        int dx = 0, dy = 0, dz = 0;
        if (Math.abs(ny) >= Math.abs(nx) && Math.abs(ny) >= Math.abs(nz)) dy = ny >= 0 ? 1 : -1;
        else if (Math.abs(nx) >= Math.abs(nz)) dx = nx >= 0 ? 1 : -1;
        else dz = nz >= 0 ? 1 : -1;
        for (int ix = 0; ix < 2; ix++) for (int iy = 0; iy < 2; iy++) for (int iz = 0; iz < 2; iz++) {
            int value = lightAt(bx + ix, by + iy, bz + iz);
            // Inset mesh faces can lie inside their own opaque controller/part. Sample its outer face.
            if (value < 0) value = maxLight(value, lightAt(bx + ix + dx, by + iy + dy, bz + iz + dz));
            double weight = (ix == 0 ? 1 - fx : fx) * (iy == 0 ? 1 - fy : fy) * (iz == 0 ? 1 - fz : fz);
            sky += ((value >> 16) & 255) * weight;
            block += (value & 255) * weight;
        }
        return ((int) Math.round(sky) << 16) | (int) Math.round(block);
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
