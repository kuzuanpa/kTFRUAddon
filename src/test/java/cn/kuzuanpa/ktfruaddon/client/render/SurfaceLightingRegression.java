package cn.kuzuanpa.ktfruaddon.client.render;

import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector3f;
import org.lwjgl.util.vector.Vector4f;

/** No game/bootstrap/OpenGL needed. Run with the tesrRegression Gradle task. */
public final class SurfaceLightingRegression {
    public static void main(String[] args) {
        equal(1, SurfaceLighting.shade(0, 1, 0), "top face");
        equal(0.5, SurfaceLighting.shade(0, -1, 0), "bottom face");
        equal(0.6, SurfaceLighting.shade(1, 0, 0), "east/west face");
        equal(0.8, SurfaceLighting.shade(0, 0, 1), "north/south face");
        float diagonal = (float) Math.sqrt(0.5);
        equal(0.8, SurfaceLighting.shade(diagonal, diagonal, 0), "sloping face");

        SurfaceLighting light = new SurfaceLighting((x, y, z) -> x <= 0 ? 0x00F00000 : 0x000000F0);
        light.reset();
        equal(0x00F00000, light.brightness(0.5, 0.5, 0.5, 0, 1, 0), "voxel centre");
        equal(0x00780078, light.brightness(1, 0.5, 0.5, 0, 1, 0), "independent sky/block interpolation");
        equal(0x000000F0, light.brightness(1.5, 0.5, 0.5, 0, 1, 0), "next voxel centre");
        equal(0x00F000F0, SurfaceLighting.maxLight(0x00F00000, 0x000000F0), "emitted block light preserves sky");

        light = new SurfaceLighting((x, y, z) -> x == 0 ? Integer.MIN_VALUE : x < 0 ? 0x00F000F0 : 0);
        light.reset();
        equal(0x00F000F0, light.brightness(0.5, 0.5, 0.5, -1, 0, 0), "inset face samples its outward neighbour");
        equal(0, light.brightness(0.5, 0.5, 0.5, 1, 0, 0), "does not sample light through opposite wall");

        light = new SurfaceLighting((x, y, z) -> {
            if (x == 0 && y == 0 && z == 0) return Integer.MIN_VALUE | 0x00400020;
            if (y != 0) return y > 0 ? 0x002000C0 : 0x00B00000;
            if (z != 0) return z > 0 ? 0x00600090 : 0x00000030;
            return 0x00800080;
        });
        light.reset();
        equal(0x004000C0, light.brightness(.5, .5, .5, 1, 1, 1), "Y wins a tie; keep brighter sky");
        equal(0x00B00020, light.brightness(.5, .5, .5, 0, -1, 0), "negative Y keeps brighter block light");
        equal(0x00600090, light.brightness(.5, .5, .5, 0, 0, 1), "positive Z neighbour");
        equal(0x00400030, light.brightness(.5, .5, .5, 0, 0, -1), "negative Z neighbour");
        equal(0x00800080, light.brightness(.5, .5, .5, 1, 0, 1), "X wins a tie with Z");
        equal(0x00B00020, light.brightness(.5, .5, .5, diagonal, -diagonal + 5e-6f, 0), "near tie keeps negative Y");
        equal(0x004000C0, light.brightness(.5, .5, .5, 0, diagonal, diagonal + 5e-6f), "near tie keeps Y over Z");
        equal(0x00800080, light.brightness(.5, .5, .5, diagonal, 0, diagonal + 5e-6f), "near tie keeps X over Z");
        equal(0x00600090, light.brightness(.5, .5, .5, diagonal, 0, diagonal + 2e-5f), "real tilt selects Z");
        equal(0x00800080, light.brightness(.5, .5, .5, diagonal + 2e-5f, diagonal, 0), "real tilt selects X");
        equal(0x003000C0, light.brightness(.5, 1, .5, 0, 1, 0), "reuse positive Y corners after other faces");

        // One lit corner in base (-1,-1,-1), weighted by 1/8 and 3/32 at two different positions.
        light = new SurfaceLighting((x, y, z) -> x == 0 && y == -1 && z == 0 ? 0x00F00050 : 0);
        light.reset();
        equal(0x001E000A, light.brightness(0, 0, 0, 0, 1, 0), "negative base across the origin");
        equal(0x00170008, light.brightness(-.25, -.25, 0, 0, 1, 0), "same corners, new weights and rounding");
        equal(0, light.brightness(2, 0, 0, 0, 1, 0), "same parity, different base");
        equal(0x001E000A, light.brightness(0, 0, 0, 0, 1, 0), "revisit after a slot collision");

        int[] value = {0}, queries = {0};
        light = new SurfaceLighting((x, y, z) -> {queries[0]++; return value[0];});
        light.reset();
        equal(0, light.brightness(0.5, 0.5, 0.5, 0, 1, 0), "uniform darkness");
        int firstQueries = queries[0];
        light.brightness(0.5, 0.5, 0.5, 0, 1, 0);
        equal(firstQueries, queries[0], "reuses samples within a draw");
        value[0] = Integer.MIN_VALUE | 0x00D00030;
        light.reset();
        equal(0x00D00030, light.brightness(.8, 1.2, .6, 0, 1, 0), "reset uniform light; strip opacity flag");

        Matrix4f local = new Matrix4f();
        local.translate(new Vector3f(3, 4, 5));
        local.scale(new Vector3f(2, 1, 1));
        for (int degrees = 0; degrees < 360; degrees += 45) {
            Matrix4f camera = new Matrix4f();
            camera.rotate((float) Math.toRadians(degrees), new Vector3f(0, 1, 0));
            camera.translate(new Vector3f(-8, 2, -3));
            Matrix4f modelView = Matrix4f.mul(camera, local, null);
            Matrix4f model = new Matrix4f(), normal = new Matrix4f();
            WorldRenderContext.transformPart(Matrix4f.invert(camera, null), modelView, model, normal);
            Vector4f position = Matrix4f.transform(model, new Vector4f(1, 2, 3, 1), null);
            equal(5, position.x, "camera-independent world X");
            equal(6, position.y, "camera-independent world Y");
            equal(8, position.z, "camera-independent world Z");
            Vector4f direction = Matrix4f.transform(normal, new Vector4f(1, 1, 0, 0), null);
            equal(0.5, direction.x, "inverse-transpose normal X under scale");
            equal(1, direction.y, "inverse-transpose normal Y under scale");
        }
        System.out.println("TESR surface-light regressions passed");
    }

    private static void equal(int expected, int actual, String label) {
        if (expected != actual) throw new AssertionError(label + ": expected " + expected + ", got " + actual);
    }

    private static void equal(double expected, double actual, String label) {
        if (Math.abs(expected - actual) > 0.00001) throw new AssertionError(label + ": " + actual);
    }
}
