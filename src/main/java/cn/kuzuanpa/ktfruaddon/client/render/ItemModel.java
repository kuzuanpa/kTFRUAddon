package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

import static org.lwjgl.opengl.GL11.*;

/** A static assembly for GT6's worldless item tiles. The caller supplies the lights and view. */
final class ItemModel {
    interface Orientation {
        void rotate(byte facing);
    }

    private final ResourceLocation texture;
    private final Orientation orientation;
    private final List<Piece> pieces = new ArrayList<>();

    ItemModel(ResourceLocation texture, WorldLitModel.Part... parts) {
        this(texture, BlockPart::rotate, parts);
    }

    ItemModel(ResourceLocation texture, Orientation orientation, WorldLitModel.Part... parts) {
        this.texture = texture;
        this.orientation = orientation;
        for (WorldLitModel.Part part : parts) add(part, 0, 0, 0);
        MachineModels.register(this);
    }

    /** Declare rest offsets in OBJ space, before MachineModels.install(). */
    ItemModel add(WorldLitModel.Part part, float x, float y, float z) {
        pieces.add(new Piece(part, x, y, z));
        return this;
    }

    private static final class Piece {
        final WorldLitModel.Part part;
        final float x, y, z;

        Piece(WorldLitModel.Part part, float x, float y, float z) {
            this.part = part;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    static final class Fit {
        final float x, y, z, scale;

        Fit(float x, float y, float z, float scale) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.scale = scale;
        }
    }

    /** Fit all visible pieces together once per pack reload. Never enlarge a sub-block model. */
    Fit fit(MachineModels models) {
        float minX = Float.POSITIVE_INFINITY, minY = minX, minZ = minX;
        float maxX = Float.NEGATIVE_INFINITY, maxY = maxX, maxZ = maxX;
        for (Piece piece : pieces) {
            for (ModelMesh.Group group : piece.part.groups(models)) {
                for (int i = 0; i < group.vertexCount(); i++) {
                    float x = group.x(i) + piece.x, y = group.y(i) + piece.y, z = group.z(i) + piece.z;
                    minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                    minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);
                }
            }
        }
        if (minX > maxX) return null;
        float size = Math.max(maxX - minX, Math.max(maxY - minY, maxZ - minZ));
        return new Fit((minX + maxX) * .5f, (minY + maxY) * .5f, (minZ + maxZ) * .5f, 1 / Math.max(1, size));
    }

    float scale() {
        Fit fit = MachineModels.current().fit(this);
        return fit == null ? 1 : fit.scale;
    }

    void render(byte facing) {
        render(Minecraft.getMinecraft().getTextureManager(), facing);
    }

    void render(TextureManager textures, byte facing) {
        MachineModels models = MachineModels.current();
        Fit fit = models.fit(this);
        if (fit == null) return;
        glPushAttrib(GL_ALL_ATTRIB_BITS);
        int vao = WorldRenderContext.pushArrays();
        glMatrixMode(GL_MODELVIEW);
        glPushMatrix();
        try {
            // This batch has neither colors nor a lightmap array; don't inherit either pointer.
            glDisableClientState(GL_COLOR_ARRAY);
            OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
            glDisableClientState(GL_TEXTURE_COORD_ARRAY);
            WorldRenderContext.prepareTessellator();
            OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
            textures.bindTexture(texture);
            glColor4f(1, 1, 1, 1);
            // RendererBlockTextured has already moved the block's centre to the slot origin.
            glTranslatef(.5f, .5f, .5f);
            orientation.rotate(facing);
            glScalef(fit.scale, fit.scale, fit.scale);
            glTranslatef(-fit.x, -fit.y, -fit.z);
            for (int i = 0; i < pieces.size(); i++) draw(models, pieces.get(i));
        } finally {
            glPopMatrix();
            WorldRenderContext.popArrays(vao);
            glPopAttrib();
        }
    }

    private static void draw(MachineModels models, Piece piece) {
        List<ModelMesh.Group> groups = piece.part.groups(models);
        Tessellator out = Tessellator.instance;
        for (int g = 0; g < groups.size(); g++) {
            ModelMesh.Group group = groups.get(g);
            out.startDrawing(group.mode);
            for (int corner = 0; corner < group.indexCount(); corner++) {
                int i = group.index(corner), n = group.normal(i);
                out.setNormal(group.nx(n), group.ny(n), group.nz(n));
                out.addVertexWithUV(group.x(i) + piece.x, group.y(i) + piece.y, group.z(i) + piece.z, group.u(i), group.v(i));
            }
            out.draw();
        }
    }
}
