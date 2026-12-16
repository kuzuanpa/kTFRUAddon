package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraftforge.client.model.obj.Face;
import net.minecraftforge.client.model.obj.GroupObject;
import net.minecraftforge.client.model.obj.TextureCoordinate;
import net.minecraftforge.client.model.obj.Vertex;
import net.minecraftforge.client.model.obj.WavefrontObject;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static cn.kuzuanpa.ktfruaddon.client.render.ScannerMotion.*;

/** Uses the Forge OBJ reader, without a client or GL context. */
public final class ScannerMotionRegression {
    private static final Set<String> PANELS = new HashSet<>(Arrays.asList("control", "item", "eu", "lu", "reticleTop", "wet", "pump"));

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void model(String type, String... groups) throws Exception {
        String path = "/assets/ktfruaddon/";
        String name = "mask_aligner_" + type;
        Set<String> missing = new HashSet<>(Arrays.asList(groups));
        try (InputStream obj = ScannerMotionRegression.class.getResourceAsStream(path + "models/" + name + ".obj");
             InputStream atlas = ScannerMotionRegression.class.getResourceAsStream(path + "textures/specialRend/" + name + ".png")) {
            BufferedImage details = ImageIO.read(atlas);
            require(details != null, name + " atlas");
            WavefrontObject mesh = new WavefrontObject(name, obj);
            for (GroupObject group : mesh.groupObjects) {
                require(!group.faces.isEmpty(), group.name);
                missing.remove(group.name);
                if (PANELS.contains(group.name)) panel(group, type);
                for (Face face : group.faces) {
                    require(face.vertices.length == 3 && face.textureCoordinates.length == 3, group.name);
                    for (TextureCoordinate uv : face.textureCoordinates) {
                        require(uv.u >= 0 && uv.u <= 1 && uv.v >= 0 && uv.v <= 1, group.name + " outside texture");
                    }
                    Vertex n = face.faceNormal;
                    require(n.x * n.x + n.y * n.y + n.z * n.z > .99f, group.name + " degenerate face");
                    if ("slit".equals(group.name) || "beam".equals(group.name)) {
                        for (TextureCoordinate uv : face.textureCoordinates) {
                            int color = details.getRGB((int)(uv.u * details.getWidth()), (int)(uv.v * details.getHeight()));
                            require((color >>> 24) != 0 && (color & 255) > 128, name + " unlit exposure texture");
                        }
                    }
                }
            }
            require(missing.isEmpty(), "Missing " + missing);
            shell(mesh, type);
        }
    }

    // One full block sprite per socket. Splitting an edge must not stretch or mirror its UVs.
    private static void panel(GroupObject group, String type) {
        float area = 0;
        for (Face face : group.faces) {
            TextureCoordinate[] uv = face.textureCoordinates;
            for (int i = 0; i < 3; i++) {
                int j = (i + 1) % 3;
                Vertex a = face.vertices[i], b = face.vertices[j];
                Vertex n = face.faceNormal;
                float du = (b.x - a.x) * (n.z + Math.abs(n.y)) - (b.z - a.z) * n.x;
                float dv = n.y != 0 ? (b.z - a.z) * n.y : a.y - b.y;
                if (group.name.equals("reticleTop")) {
                    int height = type.equals("duv") ? 4 : 5;
                    require(n.y > .99f && a.y == height && a.x >= height - 1 && a.x <= height
                            && a.z >= -2 && a.z <= -1, type + " reticle position");
                }
                require(Math.abs(uv[j].u - uv[i].u - du) < 1e-5 && Math.abs(uv[j].v - uv[i].v - dv) < 1e-5, group.name + " UV scale");
                area += (uv[j].u * uv[i].v - uv[i].u * uv[j].v) / 2;
            }
        }
        int count = group.name.equals("lu") || (type.equals("duv") && group.name.equals("item")) ? 2 : 1;
        require(Math.abs(area - count) < 1e-5, group.name + " panel area " + area);
    }

    // The shell must be closed even when every overlay is transparent.
    private static void shell(WavefrontObject mesh, String type) {
        Set<String> fixed = new HashSet<>(Arrays.asList("chrome", "tungsten", "alloy", "base"));
        Set<List<Vertex>> metal = new HashSet<>();
        Set<Long> edges = new HashSet<>();
        float floor = 0;
        for (GroupObject group : mesh.groupObjects) {
            if (!fixed.contains(group.name)) continue;
            for (Face face : group.faces) {
                Vertex[] v = face.vertices;
                if (!group.name.equals("base")) metal.add(Arrays.asList(v));
                for (int i = 0; i < 3; i++) {
                    int a = mesh.vertices.indexOf(v[i]), b = mesh.vertices.indexOf(v[(i + 1) % 3]);
                    require(edges.add(((long)a << 32) | b), type + " duplicate edge " + a + " -> " + b);
                }
                if (v[0].y == 0 && v[1].y == 0 && v[2].y == 0) {
                    require(face.faceNormal.y < 0, type + " inverted floor");
                    floor += ((v[1].x - v[0].x) * (v[2].z - v[0].z) - (v[1].z - v[0].z) * (v[2].x - v[0].x)) / 2;
                }
            }
        }
        for (GroupObject group : mesh.groupObjects) {
            if (!PANELS.contains(group.name)) continue;
            for (Face face : group.faces) {
                require(metal.contains(Arrays.asList(face.vertices)), type + " detached overlay " + group.name);
            }
        }
        for (long edge : edges) require(edges.contains(Long.rotateLeft(edge, 32)), type + " open seam " + (edge >>> 32) + " -> " + (int)edge);
        require(floor == (type.equals("duv") ? 15 : 19), type + " incomplete floor " + floor);
    }

    public static void main(String[] args) throws Exception {
        try (InputStream metal = ScannerMotionRegression.class.getResourceAsStream("/assets/ktfruaddon/textures/specialRend/mask_aligner_2.png")) {
            require(ImageIO.read(metal) != null, "UV+ metal atlas");
        }
        model("duv", "chrome", "base", "control", "item", "eu", "lu", "reticleTop", "ready", "stage", "wafer", "reticle", "probe", "wet", "ring", "film", "beam", "slit");
        model("euv", "tungsten", "alloy", "base", "control", "item", "eu", "lu", "reticleTop", "pump", "ready", "stage", "wafer", "fork", "gate", "pulse", "pressure", "interlock", "slit");
        int exposure = 0;
        for (float t = 0; t < 120; t += .125f) {
            float dx = Math.abs(waferX(t) - (3.5f - 2 * exchange(t)));
            float dz = Math.abs(waferZ(t) - (1.5f + separation(t)));
            require(dx >= .96f || dz >= .96f, "Stage collision at " + t);
            require(waferX(t) + .46875f < 4.75f && waferZ(t) - .46875f > .25f, "Stage clips shell at " + t);
            require(sweep(t) >= 0 && sweep(t) <= 1, "Reticle out of range");
            if (lit(t)) {
                exposure++;
                float maskStep = 1.2f * (sweep(t + .125f) - sweep(t));
                float waferStep = waferX(t + .125f) - waferX(t);
                require(Math.abs(maskStep + 4 * waferStep) < .00001f, "Scan ratio at " + t);
                require(Math.abs(Math.abs(maskStep) - .0075f) < .00001f, "Exposure while accelerating");
            }
        }
        require(exposure == 32 * 8, "Two lit passes");
        require(Math.abs(waferZ(68) - waferZ(64) - .20f) < .0001f, "Row advance");
        for (float t = 0; t < 96; t += .125f) {
            for (boolean upper : new boolean[]{true, false}) {
                float local = upper ? t : t - 80;
                require(!inner(t, upper) || gate(local) == 0, "Both doors open");
                require(fork(local) == .5f || gate(local) == .5f, "Fork moving behind a closing gate");
                require(pressure(t, upper) >= 0 && pressure(t, upper) <= 3, "Invalid pressure reading");
            }
        }
        require(pulse(1) == 1 && pulse(2) == 0 && pulse(5) == 3 && pulse(9) == 0, "Tin pulse sequence");
    }
}
