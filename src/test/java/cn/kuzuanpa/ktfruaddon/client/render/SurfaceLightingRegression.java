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

        light = new SurfaceLighting((x, y, z) -> x == -1 ? 0x00F000F0 : 0);
        light.reset();
        equal(0x00F000F0, light.brightness(-0.5, -0.5, -0.5, 0, 1, 0), "negative world coordinates");

        int[] value = {0}, queries = {0};
        light = new SurfaceLighting((x, y, z) -> {queries[0]++; return value[0];});
        light.reset();
        light.brightness(0.5, 0.5, 0.5, 0, 1, 0);
        int firstQueries = queries[0];
        light.brightness(0.5, 0.5, 0.5, 0, 1, 0);
        equal(firstQueries, queries[0], "reuses samples within a draw");
        value[0] = 0x00F000F0;
        light.reset();
        equal(0x00F000F0, light.brightness(0.5, 0.5, 0.5, 0, 1, 0), "light changes visible on next draw");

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
