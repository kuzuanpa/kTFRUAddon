package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.IBlockAccess;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector4f;

import java.util.List;

import static org.lwjgl.opengl.GL11.*;

/** One opaque group with either a horizontal facing or a fixed, terrain-only pose. */
final class BlockPart {
    private static final ThreadLocal<VertexLighting> WORKER = ThreadLocal.withInitial(VertexLighting::new);
    private final WorldLitModel.Part part;
    final ResourceLocation texture;
    private final float height;
    private final Matrix4f fixedPose;
    private final boolean emissive;

    BlockPart(WorldLitModel.Part part, ResourceLocation texture, float height) {
        this(part, texture, height, null, false);
    }

    BlockPart(WorldLitModel.Part part, ResourceLocation texture, Matrix4f fixedPose, boolean emissive) {
        this(part, texture, 0, fixedPose, emissive);
    }

    private BlockPart(WorldLitModel.Part part, ResourceLocation texture, float height, Matrix4f fixedPose, boolean emissive) {
        this.fixedPose = fixedPose;
        this.emissive = emissive;
        this.part = part;
        this.texture = texture;
        this.height = height;
        MachineModels.register(this);
    }

    boolean terrainOnly() {return fixedPose != null;}

    boolean canBake(MachineModels models) {
        List<ModelMesh.Group> groups = part.groups(models);
        if (groups.size() != 1) return false;
        ModelMesh.Group g = groups.get(0);
        Vector4f point = new Vector4f();
        for (int i = 0; i < g.vertexCount(); i++) {
            if (!unit(g.u(i)) || !unit(g.v(i))) return false;
            if (terrainOnly()) {
                point.set(g.x(i), g.y(i), g.z(i), 1);
                Matrix4f.transform(fixedPose, point, point);
                if (!unit(point.x) || !unit(point.y) || !unit(point.z)) return false;
            } else if (!(Math.abs(g.x(i)) <= .5f && Math.abs(g.z(i)) <= .5f && unit(g.y(i) + height))) return false;
        }
        return true;
    }

    private static boolean unit(float value) {return value >= 0 && value <= 1;}
    private static int turns(byte facing) {return facing == 2 ? -1 : facing == 3 ? 1 : facing == 5 ? 2 : 0;}
    static void rotate(byte facing) {glRotatef(90 * turns(facing), 0, 1, 0);}

    void pose(double x, double y, double z, byte facing) {
        glTranslated(x + .5, y + height, z + .5);
        rotate(facing);
    }

    void renderIfNotBaked(WorldRenderContext context) {
        MachineModels models = MachineModels.current();
        if (models.sprite(this) == null) part.render(context, models);
    }

    ItemModel item(WorldLitModel.Part moving) {
        return new ItemModel(texture, part, moving);
    }

    /** GT6 already selected the render layer and opened the terrain quad batch. */
    boolean bake(RenderBlocks renderer, IBlockAccess world, int x, int y, int z, byte facing) {
        MachineModels models = MachineModels.current();
        IIcon sprite = models.sprite(this);
        if (sprite == null) return false;
        IIcon override = renderer.overrideBlockTexture;
        VertexLighting light = WORKER.get();
        light.reset(world, x, y, z);
        try {
            ModelMesh.Group group = part.groups(models).get(0);
            append(Tessellator.instance, group, light, facing, override == null ? sprite : override);
            if (ModelStats.ENABLED && override == null) group.stats.baked();
            return true;
        } finally {
            light.release();
        }
    }

    /** Validate the entire assembly against one resource generation before writing any vertices. */
    static boolean bakeFixed(BlockPart[] parts, RenderBlocks renderer, IBlockAccess world, int x, int y, int z) {
        MachineModels models = MachineModels.current();
        for (BlockPart part : parts) if (models.sprite(part) == null) return false;
        IIcon override = renderer.overrideBlockTexture;
        VertexLighting light = WORKER.get();
        light.reset(world, x, y, z);
        try {
            for (BlockPart piece : parts) {
                ModelMesh.Group group = piece.part.groups(models).get(0);
                light.model.load(piece.fixedPose);
                light.normal.load(piece.fixedPose); // Rigid transform; normals have w=0.
                piece.appendGroup(Tessellator.instance, group, light, override == null ? models.sprite(piece) : override);
                if (ModelStats.ENABLED && override == null) group.stats.baked();
            }
            return true;
        } finally {
            light.release();
        }
    }

    void append(Tessellator out, ModelMesh.Group group, VertexLighting light, byte facing, IIcon sprite) {
        // Exact Ry avoids tiny excursions past the cell boundary. The integer origin stays double.
        int turns = turns(facing);
        Matrix4f pose = light.model;
        pose.setIdentity();
        pose.m00 = pose.m22 = turns == 0 ? 1 : turns == 2 ? -1 : 0;
        pose.m20 = turns == 2 ? 0 : turns;
        pose.m02 = -pose.m20;
        light.normal.load(pose);
        pose.m30 = pose.m32 = .5f;
        pose.m31 = height;
        appendGroup(out, group, light, sprite);
    }

    private void appendGroup(Tessellator out, ModelMesh.Group group, VertexLighting light, IIcon sprite) {
        light.computeTerrain(group, sprite, emissive);
        int size = group.mode == GL_TRIANGLES ? 3 : 4;
        for (int face = 0; face < group.indexCount(); face += size) {
            for (int corner = 0; corner < 4; corner++) {
                int i = group.index(face + Math.min(corner, size - 1)); // ABC -> ABCC, including all attributes
                light.terrainVertex(out, i);
            }
        }
    }
}
