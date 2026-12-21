package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector4f;

import java.util.Arrays;

/** Mutable scratch for one TESR or one terrain worker. No GL or shared machine state. */
final class VertexLighting {
    static final int FULL_BRIGHT = 0x00F000F0;
    final Matrix4f model = new Matrix4f(), normal = new Matrix4f();
    private final SurfaceLighting lighting;
    private IBlockAccess world;
    private double originX, originY, originZ;
    private float red = 1, green = 1, blue = 1, alpha = 1;
    private int minimumBlockLight;
    private final Vector4f point = new Vector4f(), direction = new Vector4f();
    private float[] terrain = new float[0];
    private Vector4f[] directions = new Vector4f[0];
    private int[] colors = new int[0], rgba = new int[0], brightness = new int[0];

    VertexLighting() {
        lighting = new SurfaceLighting((x, y, z) -> {
            int value = world.getLightBrightnessForSkyBlocks(x, y, z, 0);
            if (world.getBlock(x, y, z).getLightOpacity(world, x, y, z) > 0) value |= Integer.MIN_VALUE;
            return value;
        });
    }

    VertexLighting(SurfaceLighting.LightAccess access) {lighting = new SurfaceLighting(access);}

    void reset(IBlockAccess world, double x, double y, double z) {
        this.world = world;
        reset(x, y, z);
    }

    void reset(double x, double y, double z) {
        originX = x; originY = y; originZ = z;
        minimumBlockLight = 0;
        lighting.reset();
    }

    void release() {world = null;}
    void minimumBlockLight(int light) {minimumBlockLight = Math.max(0, Math.min(15, light)) * 16;}
    void color(float r, float g, float b, float a) {red = r; green = g; blue = b; alpha = a;}
    int rgba(int i) {return rgba[i];}
    int brightness(int i) {return brightness[i];}

    private static int channel(float c) {return Math.max(0, Math.min(255, (int) (c * 255)));}

    private int tint(float shade) {
        return channel(red * shade) << 24 | channel(green * shade) << 16 | channel(blue * shade) << 8 | channel(alpha);
    }

    private int transformNormal(Vector4f n, float x, float y, float z) {
        n.set(x, y, z, 0);
        Matrix4f.transform(normal, n, n);
        float length = (float) Math.sqrt(n.x * n.x + n.y * n.y + n.z * n.z);
        if (length > 0) {n.x /= length; n.y /= length; n.z /= length;}
        return tint(SurfaceLighting.shade(n.x, n.y, n.z));
    }

    private int sample(float x, float y, float z, Vector4f n) {
        point.set(x, y, z, 1);
        Matrix4f.transform(model, point, point);
        int value = lighting.brightness(originX + point.x + n.x * 0.02, originY + point.y + n.y * 0.02,
                originZ + point.z + n.z * 0.02, n.x, n.y, n.z);
        return SurfaceLighting.maxLight(value, minimumBlockLight);
    }

    void compute(ModelMesh.Group group, boolean emissive) {compute(group, emissive, null);}

    void computeTerrain(ModelMesh.Group group, IIcon sprite, boolean emissive) {
        int size = group.vertexCount() * 5;
        if (terrain.length < size) terrain = new float[size];
        compute(group, emissive, sprite);
    }

    private void compute(ModelMesh.Group group, boolean emissive, IIcon terrainSprite) {
        int count = group.vertexCount();
        if (rgba.length < count) {
            rgba = new int[count];
            brightness = new int[count];
        }
        if (emissive) {
            Arrays.fill(rgba, 0, count, tint(1));
            Arrays.fill(brightness, 0, count, FULL_BRIGHT);
            if (terrainSprite == null) return;
        } else {
            if (directions.length < group.normalCount()) {
                int old = directions.length;
                directions = Arrays.copyOf(directions, group.normalCount());
                colors = new int[directions.length];
                for (int i = old; i < directions.length; i++) directions[i] = new Vector4f();
            }
            for (int n = 0; n < group.normalCount(); n++)
                colors[n] = transformNormal(directions[n], group.nx(n), group.ny(n), group.nz(n));
        }
        for (int i = 0; i < count; i++) {
            if (emissive) {
                point.set(group.x(i), group.y(i), group.z(i), 1);
                Matrix4f.transform(model, point, point);
            } else {
                int n = group.normal(i);
                rgba[i] = colors[n];
                brightness[i] = sample(group.x(i), group.y(i), group.z(i), directions[n]);
            }
            if (terrainSprite != null) {
                // Stage the whole group before touching the existing batch. Keep the integer origin
                // out of these floats and use the same transformed point for lighting and output.
                int offset = i * 5;
                terrain[offset] = point.x;
                terrain[offset + 1] = point.y;
                terrain[offset + 2] = point.z;
                terrain[offset + 3] = terrainSprite.getInterpolatedU(group.u(i) * 16);
                terrain[offset + 4] = terrainSprite.getInterpolatedV(group.v(i) * 16);
            }
        }
    }

    private static void apply(Tessellator out, int color, int light) {
        out.setBrightness(light);
        out.setColorRGBA(color >>> 24, color >>> 16 & 255, color >>> 8 & 255, color & 255);
    }

    void apply(Tessellator out, int i) {apply(out, rgba[i], brightness[i]);}

    void terrainVertex(Tessellator out, int i) {
        int offset = i * 5;
        apply(out, i);
        out.addVertexWithUV(originX + terrain[offset], originY + terrain[offset + 1], originZ + terrain[offset + 2],
                terrain[offset + 3], terrain[offset + 4]);
    }

    // Non-OBJ surfaces still submit their own double-precision local coordinates.
    void vertex(Tessellator out, double x, double y, double z, float nx, float ny, float nz,
                double u, double v, boolean emissive) {
        if (emissive) apply(out, tint(1), FULL_BRIGHT);
        else {
            int color = transformNormal(direction, nx, ny, nz);
            apply(out, color, sample((float) x, (float) y, (float) z, direction));
        }
        out.addVertexWithUV(x, y, z, u, v);
    }
}
