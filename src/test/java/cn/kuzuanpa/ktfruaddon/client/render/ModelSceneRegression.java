package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.IBlockAccess;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GLContext;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static cn.kuzuanpa.ktfruaddon.client.render.ModelVboRegression.SIZE;
import static org.lwjgl.opengl.ARBVertexArrayObject.*;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL12.*;
import static org.lwjgl.opengl.GL13.*;
import static org.lwjgl.opengl.GL15.*;

/** Runs in ModelVboRegression's Pbuffer. Real item PNGs, synthetic world light and textures. */
final class ModelSceneRegression {
    private static final boolean VBO = Boolean.parseBoolean(System.getProperty("ktfru.render.useVBO", "true"));
    // An identity sprite forces the ordinary path without changing standalone-texture UVs.
    private static final IIcon REFERENCE = new TextureAtlasSprite("identity") {
        @Override public float getInterpolatedU(double u) {return (float) (u / 16);}
        @Override public float getInterpolatedV(double v) {return (float) (v / 16);}
    };
    private static final Block AIR = new Block(Material.air) {};
    static final IBlockAccess WORLD = (IBlockAccess) Proxy.newProxyInstance(
            IBlockAccess.class.getClassLoader(), new Class[]{IBlockAccess.class}, (proxy, method, args) -> {
                if (method.getName().equals("getBlock")) return AIR;
                if (method.getName().equals("getLightBrightnessForSkyBlocks")) return 0x00C00040;
                throw new AssertionError(method);
            });
    private static final MachineModelRegression.Pack PACK = new MachineModelRegression.Pack();
    private static final WorldRenderContext CONTEXT = new WorldRenderContext();

    static void run() {
        float x = OpenGlHelper.lastBrightnessX, y = OpenGlHelper.lastBrightnessY;
        glPushAttrib(GL_ALL_ATTRIB_BITS);
        int vao = WorldRenderContext.pushArrays();
        glMatrixMode(GL_MODELVIEW);
        glPushMatrix();
        try {
            itemPreviews();
            scenes();
        } finally {
            glMatrixMode(GL_MODELVIEW);
            glPopMatrix();
            WorldRenderContext.popArrays(vao);
            OpenGlHelper.setLightmapTextureCoords(GL_TEXTURE1, x, y);
            glPopAttrib();
        }
    }

    private static void itemPreviews() {
        ItemModel[] items = {TESRWaterMill.ITEM, TESRSunBoilerMirror.ITEM, TESRTFCPresser.ITEM, RenderStressRigModel.ITEM};
        MachineModels.reload(PACK, Collections.emptyMap());
        glPushAttrib(GL_ALL_ATTRIB_BITS);
        glActiveTexture(GL_TEXTURE1);
        glDisable(GL_TEXTURE_2D);
        glActiveTexture(GL_TEXTURE0);
        int atlas = glGetInteger(GL_TEXTURE_BINDING_2D), texture = glGenTextures();
        // Use real PNGs without starting Minecraft or its texture manager's anaglyph path.
        TextureManager textures = new TextureManager(PACK) {
            ResourceLocation bound;
            @Override public void bindTexture(ResourceLocation file) {
                glBindTexture(GL_TEXTURE_2D, texture);
                if (file.equals(bound)) return;
                try (InputStream in = PACK.getResource(file).getInputStream()) {
                    BufferedImage image = ImageIO.read(in);
                    int w = image.getWidth(), h = image.getHeight();
                    IntBuffer data = BufferUtils.createIntBuffer(w * h);
                    data.put(image.getRGB(0, 0, w, h, null, 0, w)).flip();
                    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
                    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
                    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w, h, 0, GL_BGRA, GL_UNSIGNED_INT_8_8_8_8_REV, data);
                    bound = file;
                } catch (IOException e) {throw new AssertionError(file.toString(), e);}
            }
        };
        glMatrixMode(GL_PROJECTION);
        glPushMatrix();
        try {
            // RenderItem's 16px slot plus an 8px guard band on each side; GT6 cancels its -90° yaw.
            glLoadIdentity();
            glOrtho(-8, 24, 24, -8, -100, 100);
            glMatrixMode(GL_MODELVIEW);
            glLoadIdentity();
            RenderHelper.enableGUIStandardItemLighting();
            glEnable(GL_RESCALE_NORMAL);
            glTranslatef(8, 8, 0);
            glScalef(10, 10, -10);
            glRotatef(210, 1, 0, 0);
            glRotatef(45, 0, 1, 0);
            glTranslatef(-.5f, -.5f, -.5f);
            glEnable(GL_CULL_FACE);
            glClearColor(0, 0, 0, 0);
            glColor4f(.25f, 1, 1, 1);
            ByteBuffer[] idle = new ByteBuffer[items.length];
            for (int index = 0; index < items.length; index++) for (byte facing = 0; facing < 6; facing++) {
                glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
                items[index].render(textures, facing);
                check(glGetInteger(GL_TEXTURE_BINDING_2D) == atlas && glGetFloat(GL_CURRENT_COLOR) == .25f, "next item state");
                ByteBuffer pixels = ModelVboRegression.pixels();
                if (facing == 1) idle[index] = pixels;
                int covered = 0;
                for (int i = 0; i < SIZE * SIZE; i++) if (pixels.get(i * 4 + 3) != 0) {
                    int x = i % SIZE, y = i / SIZE;
                    if (x < SIZE / 4 || x >= 3 * SIZE / 4 || y < SIZE / 4 || y >= 3 * SIZE / 4)
                        throw new AssertionError("item outside slot: " + index + ", facing " + facing);
                    covered++;
                }
                check(covered > SIZE * SIZE / 80, "missing item assembly: " + index + ", facing " + facing);
            }
            Map<ResourceLocation, IIcon> baked = new HashMap<>();
            baked.put(new ResourceLocation("ktfruaddon:textures/specialRend/TFCPresser.png"), REFERENCE);
            baked.put(new ResourceLocation("ktfruaddon:textures/specialRend/RenderStressRig.png"), REFERENCE);
            MachineModels.reload(PACK, baked);
            RenderStressRigModel.changeLoad(false, pos -> {});
            for (int i = 0; i < items.length; i++) {
                glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
                items[i].render(textures, (byte) 1);
                check(idle[i].equals(ModelVboRegression.pixels()), "item changed with terrain bake or animation: " + i);
            }
            check(glGetError() == GL_NO_ERROR, "item preview GL error");
            System.out.println("Worldless previews: four real models and textures inside 16px slots, six directions each");
        } finally {
            RenderStressRigModel.reset();
            glMatrixMode(GL_PROJECTION);
            glPopMatrix();
            glDeleteTextures(texture);
            glPopAttrib();
        }
    }

    private static void scenes() {
        glLoadIdentity();
        glEnable(GL_CULL_FACE);
        glScalef(1, 1, -1); // Orthographic view: the faces toward the camera must win the depth test.
        glRotatef(23, 1, 0, 0);
        glRotatef(32, 0, 1, 0);
        glTranslated(-.5, -.5, -.5);
        ResourceLocation texture = new ResourceLocation("ktfruaddon:textures/specialRend/TFCPresser.png");
        WorldLitModel model = model("tfc_presser");
        WorldLitModel.Part handle = model.part("body");
        BlockPart body = new BlockPart(handle, texture, .6f);
        IIcon sprite = MachineModelRegression.icon(64);
        MachineModels.reload(PACK, Collections.emptyMap());
        ByteBuffer[] images = new ByteBuffer[4];
        for (byte side = 2; side <= 5; side++) images[side - 2] = presser(body, side, false);
        check(handle.groups(MachineModels.current()).get(0).stats.uploads == (VBO ? 1 : 0), "body submitted as TESR");
        MachineModels.reload(PACK, Collections.singletonMap(texture, sprite));
        for (byte side = 2; side <= 5; side++) {
            ByteBuffer terrain = presser(body, side, true);
            check(terrain.equals(images[side - 2]), "ABCC vs triangles, side " + side);
        }
        check(handle.groups(MachineModels.current()).get(0).stats.uploads == 0, "no TESR body after reload");
        RenderBlocks renderer = new RenderBlocks(WORLD);
        renderer.setOverrideBlockTexture(MachineModelRegression.icon(144));
        Tessellator.instance.startDrawingQuads();
        check(body.bake(renderer, WORLD, 0, 0, 0, (byte) 4), "breaking overlay");
        check(Tessellator.instance.draw() == 112 * 32, "overlay batch");
        check(MachineModels.current().sprite(body) == sprite, "overlay does not replace the terrain sprite");
        stressRig();
        WorldLitModel duv = model("mask_aligner_duv"), euv = model("mask_aligner_euv");
        MachineModels.reload(PACK, Collections.emptyMap());
        mixed(duv, false, sprite);
        mixed(euv, true, sprite);
        check(glGetError() == GL_NO_ERROR, "mixed scene GL error");
        System.out.println("Presser: four matching terrain/TESR views; DUV/EUV images and fluid state passed, VBO=" + VBO);
    }

    private static WorldLitModel model(String name) {
        return new WorldLitModel(new ResourceLocation("ktfruaddon:models/" + name + ".obj"));
    }

    private static void stressRig() {
        WorldLitModel rig = model("render_stress_rig");
        ResourceLocation texture = new ResourceLocation("ktfruaddon:textures/specialRend/RenderStressRig.png");
        RenderStressRigModel.reset();
        MachineModels.reload(PACK, Collections.singletonMap(texture, REFERENCE));
        ByteBuffer idle = rigView(1608);
        ByteBuffer previous = idle;
        ArrayList<ChunkCoordinates> dirty = new ArrayList<>();
        for (int count : new int[]{1, 4, 16, 0}) {
            dirty.clear();
            check(RenderStressRigModel.changeLoad(false, dirty::add) == count, "cycle static load");
            check(dirty.equals(Collections.singletonList(new ChunkCoordinates(8, 8, 8))), "one section update");
            ByteBuffer current = rigView(count == 0 ? 1608 : 1616 + 3072 * count);
            check(!current.equals(previous), "visible static load: " + count);
            previous = current;
        }
        check(idle.equals(previous), "reset pose");
        for (ModelMesh.Group group : rig.all().groups(MachineModels.current()))
            check(group.stats.submissions() == 0 && group.stats.uploads == 0, "dynamic draw: " + group.name);

        RenderBlocks renderer = new RenderBlocks(WORLD);
        Tessellator.instance.startDrawingQuads();
        check(RenderStressRigModel.bake(renderer, WORLD, 15, 15, 15), "same section");
        check(RenderStressRigModel.bake(renderer, WORLD, -1, 16, 0), "negative section");
        renderer.setOverrideBlockTexture(MachineModelRegression.icon(144));
        check(RenderStressRigModel.bake(renderer, WORLD, 32, 0, 0), "breaking overlay");
        check(Tessellator.instance.draw() == 3 * 1608 * 4 * 32, "whole assembly overlay");
        dirty.clear();
        check(RenderStressRigModel.changeLoad(false, dirty::add) == 1 && dirty.size() == 2
                && dirty.contains(new ChunkCoordinates(-8, 24, 8)) && dirty.contains(new ChunkCoordinates(8, 8, 8)),
                "coalesce sections and exclude breaking overlay");
        dirty.clear();
        check(RenderStressRigModel.changeLoad(true, dirty::add) == 0 && dirty.isEmpty(), "early reset before rebuild");
        MachineModels.reload(PACK, Collections.emptyMap());
        Tessellator.instance.startDrawingQuads();
        check(!RenderStressRigModel.bake(new RenderBlocks(WORLD), WORLD, 0, 0, 0), "no stale atlas");
        check(Tessellator.instance.draw() == 0, "no partial assembly");
        RenderStressRigModel.reset();
        check(glGetError() == GL_NO_ERROR, "stress GL error");
        System.out.println("Rig: 0/1/4/16 stages compiled to terrain, stable replay and no TESR draws");
    }

    private static ByteBuffer rigView(int triangles) {
        int list = glGenLists(1);
        try {
            glNewList(list, GL_COMPILE);
            Tessellator.instance.startDrawingQuads();
            boolean baked = RenderStressRigModel.bake(new RenderBlocks(WORLD), WORLD, 0, 0, 0);
            int bytes = Tessellator.instance.draw();
            glEndList();
            check(baked && bytes == triangles * 4 * 32, "static terrain batch: " + triangles);
            glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
            glCallList(list);
            ByteBuffer pixels = ModelVboRegression.pixels();
            glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
            glCallList(list);
            check(pixels.equals(ModelVboRegression.pixels()), "stable terrain replay");
            return pixels;
        } finally {
            glDeleteLists(list, 1);
        }
    }

    private static ByteBuffer presser(BlockPart body, byte side, boolean baked) {
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        CONTEXT.begin(WORLD, 0, 0, 0, 0);
        try {
            // Compare coverage, winding, lightmap and color independently of atlas packing.
            glDisable(GL_TEXTURE_2D);
            Tessellator.instance.startDrawingQuads();
            check(body.bake(new RenderBlocks(WORLD), WORLD, 0, 0, 0, side) == baked, "terrain route");
            int bytes = Tessellator.instance.draw();
            check(bytes == (baked ? 112 * 32 : 0), "terrain batch size");
            body.pose(0, 0, 0, side);
            body.renderIfNotBaked(CONTEXT);
            return ModelVboRegression.pixels();
        } finally {
            CONTEXT.end();
        }
    }

    private static void mixed(WorldLitModel model, boolean euv, IIcon sprite) {
        glMatrixMode(GL_MODELVIEW);
        glLoadIdentity();
        float scale = euv ? .19f : .26f;
        glScalef(scale, scale, scale);
        glRotatef(26, 1, 0, 0);
        glRotatef(21, 0, 1, 0);
        glTranslatef(euv ? -3.5f : -2.5f, euv ? -2.5f : -2, euv ? 2 : 1.5f);
        boolean hasVao = GLContext.getCapabilities().OpenGL30 || GLContext.getCapabilities().GL_ARB_vertex_array_object;
        int vao = hasVao ? glGenVertexArrays() : 0;
        if (hasVao) glBindVertexArray(vao);
        int caller = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, caller);
        glClientActiveTexture(GL_TEXTURE1);
        glActiveTexture(GL_TEXTURE1);
        OpenGlHelper.setLightmapTextureCoords(GL_TEXTURE1, 112, 64);
        glColor4f(.25f, .5f, 1, 1);
        glMatrixMode(GL_PROJECTION);
        int depth = glGetInteger(GL_MODELVIEW_STACK_DEPTH);
        ByteBuffer reference = scanner(model, euv, sprite, REFERENCE);
        check(reference.equals(scanner(model, euv, sprite, null)), euv ? "EUV image" : "DUV image");
        CONTEXT.begin(WORLD, 0, 0, 0, 1);
        try {
            check(!glGetBoolean(GL_DEPTH_WRITEMASK), "fluid pass");
            CONTEXT.minimumBlockLight(12);
            CONTEXT.beginPart();
            Tessellator.instance.startDrawingQuads();
            for (int i = 0; i < 4; i++) {
                int x = i / 2, z = (i + 1) / 2 % 2;
                CONTEXT.vertex(Tessellator.instance, x, .6, z, 0, 1, 0, x, z, false);
            }
            Tessellator.instance.draw();
            CONTEXT.endPart();
        } finally {
            CONTEXT.end();
        }
        check(glGetBoolean(GL_DEPTH_WRITEMASK) && glGetInteger(GL_ARRAY_BUFFER_BINDING) == caller, "depth mask / buffer");
        check(glGetInteger(GL_MATRIX_MODE) == GL_PROJECTION && glGetInteger(GL_MODELVIEW_STACK_DEPTH) == depth, "matrix stack");
        check(glGetInteger(GL_ACTIVE_TEXTURE) == GL_TEXTURE1 && glGetInteger(GL_CLIENT_ACTIVE_TEXTURE) == GL_TEXTURE1, "active units");
        check(glGetFloat(GL_CURRENT_COLOR) == .25f && glGetFloat(GL_CURRENT_TEXTURE_COORDS) == 112, "caller color / light");
        if (hasVao) {
            check(glGetInteger(GL_VERTEX_ARRAY_BINDING) == vao, "outer TESR VAO");
            glBindVertexArray(0);
            glDeleteVertexArrays(vao);
        }
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glDeleteBuffers(caller);
    }

    private static ByteBuffer scanner(WorldLitModel model, boolean euv, IIcon atlasSprite, IIcon standalone) {
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        CONTEXT.begin(WORLD, -16, 80, 15, 0);
        try {
            glPushMatrix(); // Also check cleanup after an unmatched push / early exit.
            glColor4f(.5f, .75f, .9f, 1);
            draw(model, euv ? "tungsten" : "chrome", false, standalone);
            if (euv) draw(model, "alloy", false, standalone);
            check(glGetFloat(GL_CURRENT_COLOR) == .5f, "metal tint");
            glColor4f(1, 1, 1, 1);
            int metal = glGetInteger(GL_TEXTURE_BINDING_2D);
            draw(model, "base", false, standalone);
            for (int i = 0; i < 2; i++) {
                glPushMatrix();
                if (euv) glTranslatef(0, i, 0);
                else glTranslatef(1.5f + i * 2, 0, -1.5f);
                draw(model, euv ? "fork" : "stage", false, standalone);
                glPopMatrix();
            }
            check(glGetInteger(GL_TEXTURE_BINDING_2D) == metal, "base texture");

            ModelVboRegression.texture(GL_TEXTURE0);
            int atlas = glGetInteger(GL_TEXTURE_BINDING_2D);
            glDepthFunc(GL_LEQUAL);
            ModelStats control = model.part("control").groups(MachineModels.current()).get(0).stats;
            long draws = control.submissions();
            model.renderPart(CONTEXT, "control", false, null);
            check(control.submissions() == draws, "missing sprite must skip the overlay");
            draw(model, "control", false, atlasSprite);
            draw(model, "lu", false, atlasSprite);
            ByteBuffer unlit = ModelVboRegression.pixels();
            glColor4f(1, 1, 1, .5f);
            draw(model, "lu", true, atlasSprite);
            ByteBuffer overlay = ModelVboRegression.pixels();
            check(!unlit.equals(overlay), "coplanar glow visible");
            check(glGetInteger(GL_TEXTURE_BINDING_2D) == atlas && atlas != metal, "block atlas");
            glBindTexture(GL_TEXTURE_2D, metal);
            glDeleteTextures(atlas);

            // The opaque synthetic metal has no window cutouts. Expose the interior but keep
            // the shell color as the backdrop for testing the translucent scaled part.
            glClear(GL_DEPTH_BUFFER_BIT);
            glColor4f(1, 1, 1, 1);
            draw(model, "slit", true, standalone);
            ByteBuffer lit = ModelVboRegression.pixels();
            check(!overlay.equals(lit), "standalone emission visible");
            glColor4f(.5f, .8f, 1, .625f);
            glDepthMask(false);
            float pivot = euv ? .75f : 1.375f;
            glTranslatef(0, pivot, 0);
            glScalef(1, .25f, 1);
            glTranslatef(0, -pivot, 0);
            draw(model, euv ? "gate" : "film", false, standalone);
            check(!glGetBoolean(GL_DEPTH_WRITEMASK) && (CONTEXT.light.rgba(0) & 255) == 159, "transparent group");
            ByteBuffer result = ModelVboRegression.pixels();
            check(!lit.equals(result), "scaled transparent part visible");
            return result;
        } finally {
            CONTEXT.end();
        }
    }

    private static void draw(WorldLitModel model, String name, boolean emissive, IIcon sprite) {
        if (sprite == null) model.renderPart(CONTEXT, name, emissive);
        else model.renderPart(CONTEXT, name, emissive, sprite);
        ModelMesh.Group group = model.part(name).groups(MachineModels.current()).get(0);
        check(group.stats.uploads == (VBO && sprite == null ? 1 : 0), "backend: " + name);
        check(CONTEXT.light.brightness(0) == (emissive ? 0x00F000F0 : 0x00C00040), "light: " + name);
        check(glGetInteger(GL_ARRAY_BUFFER_BINDING) == 0 && glGetInteger(GL_ELEMENT_ARRAY_BUFFER_BINDING) == 0
                && glGetInteger(GL_CLIENT_ACTIVE_TEXTURE) == GL_TEXTURE0 && glGetInteger(GL_ACTIVE_TEXTURE) == GL_TEXTURE0,
                "next Tessellator: " + name);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
