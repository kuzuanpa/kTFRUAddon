package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;

import java.util.List;
import java.util.Objects;

/** Stable names only: neither a reloadable sprite nor a GPU object escapes a resource generation. */
final class WorldLitModel {
    private final ResourceLocation resource;

    WorldLitModel(ResourceLocation resource) {
        this.resource = resource;
        MachineModels.register(resource);
    }

    Part part(String name) {return new Part(Objects.requireNonNull(name, "part name"));}
    Part all() {return new Part(null);}

    final class Part {
        private final String name;

        private Part(String name) {this.name = name;}

        List<ModelMesh.Group> groups(MachineModels models) {return models.groups(resource, name);}
        void render(WorldRenderContext context) {render(context, MachineModels.current());}
        void render(WorldRenderContext context, MachineModels models) {draw(context, models, name, false, null);}
    }

    /** Existing callers keep their submission order, standalone textures and per-draw atlas mapping. */
    void renderPart(WorldRenderContext context, String name) {renderPart(context, name, false);}
    void renderAll(WorldRenderContext context) {renderPart(context, null, false);}

    void renderPart(WorldRenderContext context, String name, boolean emissive) {
        draw(context, MachineModels.current(), name, emissive, null);
    }

    void renderPart(WorldRenderContext context, String name, boolean emissive, IIcon sprite) {
        // A missing atlas entry must not turn into a draw of the entire block atlas.
        if (sprite != null) draw(context, MachineModels.current(), name, emissive, sprite);
    }

    private void draw(WorldRenderContext context, MachineModels models, String name,
                      boolean emissive, IIcon sprite) {
        List<ModelMesh.Group> groups = models.groups(resource, name);
        if (groups.isEmpty() || !context.beginPart()) return;
        try {
            for (int i = 0; i < groups.size(); i++) {
                ModelMesh.Group group = groups.get(i);
                long start = ModelStats.ENABLED ? System.nanoTime() : 0;
                context.light.compute(group, emissive);
                // Only standalone textures have invariant UVs in the shared geometry buffer.
                boolean vbo = sprite == null && models.drawVbo(group, context.light);
                if (!vbo) drawTessellator(group, context.light, sprite);
                if (ModelStats.ENABLED) group.stats.drawn(vbo, start);
            }
        } finally {
            context.endPart();
        }
    }

    static void drawTessellator(ModelMesh.Group group, VertexLighting light, IIcon sprite) {
        Tessellator out = Tessellator.instance;
        out.startDrawing(group.mode);
        for (int corner = 0; corner < group.indexCount(); corner++) {
            int i = group.index(corner);
            light.apply(out, i);
            float u = group.u(i), v = group.v(i);
            if (sprite != null) {
                u = sprite.getInterpolatedU(u * 16);
                v = sprite.getInterpolatedV(v * 16);
            }
            out.addVertexWithUV(group.x(i), group.y(i), group.z(i), u, v);
        }
        out.draw();
    }
}
