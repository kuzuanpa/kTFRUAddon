package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.SimpleResource;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.obj.*;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector3f;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.lwjgl.opengl.GL11.GL_QUADS;

/** Forge OBJ and terrain data tests. No Minecraft bootstrap, GL context or native libraries. */
public final class MachineModelRegression {
    private static final String FIXTURE = "v 0 0 0\nv 0.5 0 0\nv 0 0.25 0\nv 0 0 0.5\n"
            + "vt 0 0\nvt 0.5 1\nvn 1 0 0\no empty\ng Panel\n"
            + "f 1/1/1 2/1/1 3/1/1\nf 1/2/1 2/1/1 3/1/1\nf 1/1/1 4/1/1 2/1/1\n"
            + "o Other\nf 1 2 3\ng PANEL\nf 1 2 3 4\n";

    public static void main(String[] args) {
        SurfaceLightingRegression.main(args);
        for (String model : new String[]{"water_wheel", "tfc_presser", "mask_aligner_duv", "mask_aligner_euv",
                "mask_aligner_2", "CNCMachine3", "mining_rocket", "sunboiler/mirror", "sunboiler/mirror_large",
                "render_stress_rig"}) {
            WavefrontObject obj = new WavefrontObject(model, resource("models/" + model + ".obj"));
            ModelMesh geometry = new ModelMesh(model, obj);
            int corners = compare(obj, geometry);
            if (model.equals("render_stress_rig")) rig(geometry);
            if (model.equals("water_wheel")) {
                check(corners == 3828, "wheel corners");
                wheelLighting(geometry.groups(null).get(0));
            }
            if (model.equals("tfc_presser")) check(corners == 150, "presser corners");
            if (model.endsWith("duv")) check(corners == 846, "DUV corners");
            if (model.endsWith("euv")) check(corners == 948, "EUV corners");
        }

        WavefrontObject fixture = new WavefrontObject("seams", data(FIXTURE));
        ModelMesh mesh = new ModelMesh("seams", fixture);
        compare(fixture, mesh);
        check(mesh.groups(null).size() == 3 && mesh.groups("empty").isEmpty() && mesh.groups("absent").isEmpty(), "empty/missing group");
        List<ModelMesh.Group> panels = mesh.groups("pAnEl");
        check(panels.size() == 2 && panels.get(1) == mesh.groups(null).get(2), "all case-insensitive hits in order");
        ModelMesh.Group group = panels.get(0);
        check(group.index(0) != group.index(3) && group.index(1) == group.index(4), "UV seam and exact reuse");
        check(group.index(0) != group.index(6) && group.nz(group.normal(0)) == 1, "hard edge and face normal, not vn");
        lighting(group);
        terrain(panels.get(1));
        itemPreviews();
        fixedRotor();
        System.out.println("Machine model geometry, lighting, terrain, item preview and reload regressions passed");
    }

    private static void itemPreviews() {
        ItemModel wheel = TESRWaterMill.ITEM, mirror = TESRSunBoilerMirror.ITEM;
        ItemModel press = TESRTFCPresser.ITEM, rig = RenderStressRigModel.ITEM;
        WorldLitModel model = new WorldLitModel(new ResourceLocation("ktfruaddon:models/tfc_presser.obj"));
        ResourceLocation texture = new ResourceLocation("ktfruaddon:textures/specialRend/TFCPresser.png");
        ItemModel whole = new ItemModel(texture, model.all());
        Pack pack = new Pack();
        MachineModels.reload(pack, Collections.singletonMap(texture, icon(64)));
        MachineModels first = MachineModels.current();
        close(.5, wheel.scale());
        close(.5, TESRWaterMill.itemScale()); // GT6 hub must follow the same scale.
        close(1 / 2.013074, mirror.scale());
        close((1.349996 - .03) / 2, first.fit(mirror).y); // includes the plate's resting offset
        close(1 / 1.3, press.scale());
        close(.15, first.fit(press).y); // includes the raised rod even when the body is baked
        close(press.scale(), whole.scale());
        close(1, rig.scale());

        pack.replacement = "o shifted\nv 4 6 8\nv 8 6 8\nv 4 8 9\nf 1 2 3\n";
        MachineModels.reload(pack, Collections.emptyMap());
        ItemModel.Fit fit = MachineModels.current().fit(whole);
        close(6, fit.x); close(7, fit.y); close(8.5, fit.z); close(.25, fit.scale);
        check(MachineModels.current().fit(press) == null, "missing groups must not reuse an old preview");
        close(.15, first.fit(press).y);
        close(1, wheel.scale()); // no wheel: retain normal GT6 fallback bounds
    }

    private static void fixedRotor() {
        RenderStressRigModel.reset();
        MachineModels.reload(new Pack(), Collections.emptyMap());
        MachineModels models = MachineModels.current();
        ResourceLocation rigTexture = new ResourceLocation("ktfruaddon:textures/specialRend/RenderStressRig.png");
        WorldLitModel turbine = new WorldLitModel(new ResourceLocation("ktfruaddon:models/render_stress_rig.obj"));
        Matrix4f pose = new Matrix4f();
        pose.m30 = .83f; pose.m31 = .55f; pose.m32 = .5f;
        pose.rotate((float) Math.toRadians(17 * 15), new Vector3f(1, 0, 0));
        BlockPart last = new BlockPart(turbine.part("rotor"), rigTexture, pose, false);
        check(last.canBake(models), "last fixed rotor fits the cell");
        Matrix4f outside = new Matrix4f(pose);
        outside.m30 = 1;
        check(!new BlockPart(turbine.part("rotor"), rigTexture, outside, false).canBake(models),
                "reject out-of-cell pose even when the source group fits");
    }

    private static void rig(ModelMesh mesh) {
        for (String name : new String[]{"frame", "intake", "rotor", "lights"}) {
            check(mesh.groups(name).size() == 1, "missing rig part: " + name);
            ModelMesh.Group part = mesh.groups(name).get(0);
            for (int i = 0; i < part.vertexCount(); i++) {
                float x = part.x(i), y = part.y(i), z = part.z(i);
                check(Math.abs(x) <= .5 && Math.abs(z) <= .5 && y >= -.55f && y <= .45f, "rig bounds");
                check(part.u(i) > 0 && part.u(i) < 1 && part.v(i) > 0 && part.v(i) < 1, "rig UV");
                int n = part.normal(i);
                float a = part.nx(n), b = part.ny(n), c = part.nz(n);
                check(a*a + b*b + c*c > .99f, "degenerate triangle");
                if (name.equals("rotor")) {
                    check(Math.abs(x) < .66 / 30 && Math.hypot(y, z) < .36, "16-stage clearance");
                }
                if (name.equals("intake")) check(x < -.36 && Math.hypot(y, z) < .36, "intake clearance");
            }
        }
        check(mesh.groups("rotor").get(0).indexCount() == 3072 * 3, "stress load per stage");
    }

    private static int compare(WavefrontObject obj, ModelMesh mesh) {
        int count = 0, total = 0;
        for (GroupObject raw : obj.groupObjects) {
            if (raw.faces.isEmpty()) continue;
            ModelMesh.Group group = mesh.groups(null).get(count++);
            check(group.name.equals(raw.name) && group.mode == raw.glDrawingMode, "group order and mode");
            int corner = 0;
            for (Face face : raw.faces) {
                for (int j = 0; j < face.vertices.length; j++) {
                    int i = group.index(corner++), n = group.normal(i);
                    Vertex v = face.vertices[j], normal = face.faceNormal;
                    TextureCoordinate uv = face.textureCoordinates == null ? null : face.textureCoordinates[j];
                    exact(v.x, group.x(i)); exact(v.y, group.y(i)); exact(v.z, group.z(i));
                    exact(normal.x, group.nx(n)); exact(normal.y, group.ny(n)); exact(normal.z, group.nz(n));
                    exact(uv == null ? 0 : uv.u, group.u(i)); exact(uv == null ? 0 : uv.v, group.v(i));
                }
            }
            check(corner == group.indexCount(), "original winding and corner count");
            total += corner;
        }
        check(total > 0 && mesh.groups(null).size() == count, "renderAll");
        return total;
    }

    private static void wheelLighting(ModelMesh.Group wheel) {
        // An opaque plane between a lamp and daylight makes a change of sampling face visible.
        VertexLighting light = new VertexLighting((x, y, z) ->
                x == 0 ? Integer.MIN_VALUE : x < 0 ? 0x000000F0 : 0x00F00000);
        Vector3f xAxis = new Vector3f(1, 0, 0), yAxis = new Vector3f(0, 1, 0);
        int[] reference = new int[wheel.vertexCount()];
        for (float angle : new float[]{45, 22.5f, 0}) {
            Matrix4f pose = new Matrix4f();
            pose.translate(new Vector3f(.5f, .5f, .5f));
            pose.rotate((float) Math.toRadians(90), xAxis);
            pose.rotate((float) Math.toRadians(angle), yAxis);
            // Reference view followed by one orbit with varying pitch, as in the GL replay.
            for (int view = 0; view <= 32; view++) {
                float pitch = view == 0 ? 17 : 10 + view * 13 % 35;
                float yaw = view == 0 ? 25 : 7.7f + view * 11.25f;
                Matrix4f camera = new Matrix4f();
                camera.rotate((float) Math.toRadians(pitch), xAxis);
                camera.rotate((float) Math.toRadians(yaw), yAxis);
                Matrix4f modelView = Matrix4f.mul(camera, pose, null);
                check(WorldRenderContext.transformPart(Matrix4f.invert(camera, null), modelView,
                        light.model, light.normal), "wheel pose");
                light.reset(0, 0, 0);
                light.compute(wheel, false);
                for (int i = 0; i < reference.length; i++) {
                    int value = light.brightness(i);
                    if (view == 0) {reference[i] = value; continue;}
                    // Float matrix recovery can still round either channel one unit differently.
                    if (Math.abs((value >>> 16) - (reference[i] >>> 16)) > 1 ||
                            Math.abs((value & 255) - (reference[i] & 255)) > 1)
                        throw new AssertionError("camera changed wheel light: angle=" + angle + ", view=" + view + ", vertex=" + i);
                }
            }
        }
    }

    private static void lighting(ModelMesh.Group group) {
        int[] queries = {0};
        VertexLighting light = new VertexLighting((x, y, z) -> {
            queries[0]++;
            return x < 2 ? 0x00D00030 : 0x003000C0;
        });
        light.reset(0, 0, 0);
        light.color(.5f, 1, 2, .75f);
        light.compute(group, false);
        check(light.rgba(0) == 0x66CCFFBF && light.brightness(0) == 0x00D00030, "shade, alpha, clamping, sky/block");
        int before = queries[0];
        light.color(-1, .5f, 1, .5f);
        light.compute(group, true);
        check(queries[0] == before && light.rgba(0) == 0x007FFF7F && light.brightness(0) == 0x00F000F0, "emissive");
        light.model.m30 = 8;
        light.compute(group, false);
        check(light.rgba(0) == 0x0066CC7F && light.brightness(0) == 0x003000C0, "independent pose and tint");
        light.minimumBlockLight(14);
        light.compute(group, false);
        check(light.brightness(0) == 0x003000E0, "block-only emission floor");
        light.reset(0, 0, 0);
        light.compute(group, false);
        check(light.brightness(0) == 0x003000C0, "reset emission floor");
        for (ByteOrder order : new ByteOrder[]{ByteOrder.LITTLE_ENDIAN, ByteOrder.BIG_ENDIAN}) {
            ByteBuffer bytes = ByteBuffer.allocate(8).order(order);
            ModelVbo.putLight(bytes, 0x1234ABCD, 0x00D00030);
            check(bytes.position() == 8 && bytes.getShort(4) == 48 && bytes.getShort(6) == 208, "block before sky");
            check(bytes.order(ByteOrder.BIG_ENDIAN).getInt(0) == 0x1234ABCD, "RGBA bytes");
        }
        Matrix4f retracted = new Matrix4f();
        retracted.m11 = 0;
        check(!WorldRenderContext.transformPart(new Matrix4f(), retracted, light.model, light.normal), "skip singular pose");
    }

    private static void terrain(ModelMesh.Group quad) {
        ResourceLocation file = new ResourceLocation("ktfruaddon:models/tfc_presser.obj");
        ResourceLocation png = new ResourceLocation("ktfruaddon:textures/specialRend/TFCPresser.png");
        Pack pack = new Pack();
        WorldLitModel model = new WorldLitModel(file);
        WorldLitModel.Part handle = model.part("body");
        WorldLitModel.Part other = new WorldLitModel(new ResourceLocation(file.toString())).part("BODY");
        BlockPart body = new BlockPart(handle, png, .6f);
        MachineModels.reload(pack, Collections.emptyMap());
        MachineModels initial = MachineModels.current();
        ModelMesh.Group first = handle.groups(initial).get(0);
        check(initial.sprite(body) == null && !body.bake(null, null, 0, 0, 0, (byte) 4), "unavailable atlas defers to TESR");
        check(pack.reads == 1 && first == other.groups(initial).get(0), "one mesh per resource");
        check(first.indexCount() == 84 && model.part("rod").groups(initial).get(0).indexCount() == 66, "body/rod split");

        IIcon icon = icon(16);
        MachineModels.reload(pack, Collections.singletonMap(png, icon));
        MachineModels baked = MachineModels.current();
        ModelMesh.Group group = handle.groups(baked).get(0);
        check(baked.sprite(body) == icon && group != first, "old handle follows both OBJ and sprite");
        body.renderIfNotBaked(null); // A baked group must not touch GL or the TESR context.
        for (byte facing = 2; facing <= 5; facing++) {
            verifyBatch(body, group, icon, facing, -17, 15, -16);
            verifyBatch(body, group, icon, facing, 29999983, 240, 16);
        }
        verifyBatch(body, quad, icon, (byte) 4, 0, 0, 0);
        pack.replacement = "o body\nv 0 0 0\nv 0.6 0 0\nv 0 0.1 0\nf 1 2 3\n";
        MachineModels.reload(pack, Collections.singletonMap(png, icon));
        check(MachineModels.current().sprite(body) == null && handle.groups(MachineModels.current()).get(0).indexCount() == 3,
                "oversized replacement remains a dynamic group");
        pack.replacement = "o body\nv 0 0 0\nv 0.4 0 0\nv 0 0.1 0\nvt 1.1 0\nf 1/1 2/1 3/1\n";
        MachineModels.reload(pack, Collections.singletonMap(png, icon));
        check(MachineModels.current().sprite(body) == null, "repeating UVs cannot use atlas");
        pack.replacement = null;
        IIcon repacked = icon(112);
        MachineModels.reload(pack, Collections.singletonMap(png, repacked));
        check(MachineModels.current().sprite(body) == repacked && baked.sprite(body) == icon, "atomic generation switch");
        verifyBatch(body, handle.groups(MachineModels.current()).get(0), repacked, (byte) 5, 15, 0, 15);
    }

    private static void verifyBatch(BlockPart part, ModelMesh.Group group, IIcon icon, byte facing, int x, int y, int z) {
        int size = group.mode == GL_QUADS ? 4 : 3;
        VertexLighting light = new VertexLighting((i, j, k) -> {
            check(Math.abs(i - x) <= 2 && Math.abs(j - y) <= 2 && Math.abs(k - z) <= 2, "bounded surface samples");
            return 0x80B00020;
        });
        light.reset(x, y, z);
        class Batch extends Tessellator {
            int count, color, brightness;
            @Override public void startDrawing(int mode) {throw new AssertionError("terrain owns batch");}
            @Override public int draw() {throw new AssertionError("terrain owns batch");}
            @Override public void setTranslation(double x, double y, double z) {throw new AssertionError("terrain owns offset");}
            @Override public void setBrightness(int b) {brightness = b;}
            @Override public void setColorRGBA(int r, int g, int b, int a) {color = r << 24 | g << 16 | b << 8 | a;}
            @Override public void addVertexWithUV(double px, double py, double pz, double u, double v) {
                int i = group.index(count / 4 * size + Math.min(size - 1, count % 4));
                double a = group.x(i), b = group.z(i);
                double dx = facing == 2 ? -b : facing == 3 ? b : facing == 4 ? a : -a;
                double dz = facing == 2 ? a : facing == 3 ? -a : facing == 4 ? b : -b;
                close(.5 + dx, px - x); close(.6 + group.y(i), py - y); close(.5 + dz, pz - z);
                if (size == 3) check(py - y >= .199999 && py - y <= .800001, "body bounds");
                close(icon.getInterpolatedU(group.u(i) * 16), u);
                close(icon.getInterpolatedV(group.v(i) * 16), v);
                check(brightness == 0x00B00020 && color == light.rgba(i), "complete quad attributes");
                count++;
            }
        }
        Batch batch = new Batch();
        part.append(batch, group, light, facing, icon);
        check(batch.count == (size == 3 ? 112 : 4), "terrain vertex count");
    }

    static final class Pack implements IResourceManager {
        int reads;
        String replacement;
        @Override public Set<String> getResourceDomains() {return Collections.singleton("ktfruaddon");}
        @Override public List<IResource> getAllResources(ResourceLocation location) {throw new AssertionError();}
        @Override public IResource getResource(ResourceLocation location) {
            reads++;
            InputStream in = replacement == null ? resource(location.getResourcePath()) : data(replacement);
            return new SimpleResource(location, in, null, null);
        }
    }

    static IIcon icon(int x) {
        TextureAtlasSprite sprite = new TextureAtlasSprite("test") {};
        sprite.setIconWidth(80);
        sprite.setIconHeight(80);
        sprite.initSprite(256, 256, x, 32, false);
        return sprite;
    }

    private static InputStream resource(String path) {
        return MachineModelRegression.class.getResourceAsStream("/assets/ktfruaddon/" + path);
    }

    private static InputStream data(String obj) {return new ByteArrayInputStream(obj.getBytes(StandardCharsets.UTF_8));}
    private static void exact(float a, float b) {check(Float.floatToIntBits(a) == Float.floatToIntBits(b), "exact attribute");}
    private static void close(double a, double b) {check(Math.abs(a - b) < 1e-6, "coordinate / UV");}
    private static void check(boolean ok, String message) {if (!ok) throw new AssertionError(message);}
}
