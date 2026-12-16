package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.obj.Face;
import net.minecraftforge.client.model.obj.GroupObject;
import net.minecraftforge.client.model.obj.TextureCoordinate;
import net.minecraftforge.client.model.obj.Vertex;
import net.minecraftforge.client.model.obj.WavefrontObject;

/** Retains OBJ geometry, but computes light at transformed surface vertices at draw time. No GL lists/atlas UV cache. */
final class WorldLitModel {
    private final WavefrontObject model;

    WorldLitModel(ResourceLocation resource) {model = new WavefrontObject(resource);}

    void renderPart(WorldRenderContext context, String name) {renderPart(context, name, false);}
    void renderAll(WorldRenderContext context) {renderPart(context, null, false);}

    void renderPart(WorldRenderContext context, String name, boolean emissive) {
        renderPart(context, name, emissive, null);
    }

    /** Map local 0..1 UVs into the current block atlas sprite, including after a resource reload. */
    void renderPart(WorldRenderContext context, String name, boolean emissive, IIcon sprite) {
        context.beginPart();
        Tessellator tessellator = Tessellator.instance;
        for (GroupObject group : model.groupObjects) {
            if (group.faces.isEmpty() || (name != null && !name.equalsIgnoreCase(group.name))) continue;
            tessellator.startDrawing(group.glDrawingMode);
            for (Face face : group.faces) {
                Vertex n = face.faceNormal;
                for (int i = 0; i < face.vertices.length; i++) {
                    Vertex vertex = face.vertices[i];
                    TextureCoordinate uv = face.textureCoordinates == null ? null : face.textureCoordinates[i];
                    float u = uv == null ? 0 : uv.u, v = uv == null ? 0 : uv.v;
                    if (sprite != null) {
                        u = sprite.getInterpolatedU(u * 16);
                        v = sprite.getInterpolatedV(v * 16);
                    }
                    context.vertex(tessellator, vertex.x, vertex.y, vertex.z, n.x, n.y, n.z, u, v, emissive);
                }
            }
            tessellator.draw();
        }
        context.endPart();
    }
}
