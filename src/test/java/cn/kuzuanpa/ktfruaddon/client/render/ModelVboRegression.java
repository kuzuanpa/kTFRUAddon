package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraftforge.client.model.obj.WavefrontObject;
import org.lwjgl.BufferUtils;
import org.lwjgl.MemoryUtil;
import org.lwjgl.opengl.GLContext;
import org.lwjgl.opengl.Pbuffer;
import org.lwjgl.opengl.PixelFormat;
import org.lwjgl.util.vector.Vector3f;

import java.io.InputStream;
import java.nio.ByteBuffer;

import static org.lwjgl.opengl.ARBVertexArrayObject.*;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL13.*;
import static org.lwjgl.opengl.GL15.*;

/** Optional, standalone: requires LWJGL 2 natives and a compatibility-profile Pbuffer. */
public final class ModelVboRegression {
    static final int SIZE = 128;

    public static void main(String[] args) throws Exception {
        System.setProperty("ktfru.render.stats", "true");
        Pbuffer target = new Pbuffer(SIZE, SIZE, new PixelFormat().withAlphaBits(8).withDepthBits(16), null);
        try (InputStream in = ModelVboRegression.class.getResourceAsStream("/assets/ktfruaddon/models/water_wheel.obj")) {
            target.makeCurrent();
            System.out.println(glGetString(GL_VERSION) + " " + glGetString(GL_RENDERER));
            OpenGlHelper.defaultTexUnit = GL_TEXTURE0;
            OpenGlHelper.lightmapTexUnit = GL_TEXTURE1;
            glViewport(0, 0, SIZE, SIZE);
            glEnable(GL_DEPTH_TEST);
            texture(GL_TEXTURE1);
            glMatrixMode(GL_TEXTURE);
            glScalef(1f / 256, 1f / 256, 1);
            glTranslatef(8, 8, 0);
            texture(GL_TEXTURE0);
            glMatrixMode(GL_MODELVIEW);
            glRotatef(57, 1, 0, 0);
            glScalef(.8f, .8f, .8f);

            ModelMesh.Group wheel = new ModelMesh("wheel", new WavefrontObject("wheel", in)).groups(null).get(0);
            VertexLighting light = new VertexLighting((x, y, z) -> x < 0 ? 0x00F000B0 : 0x006000E0);
            ModelVbo vbo = new ModelVbo();
            Vector3f axle = new Vector3f(0, 1, 0);
            boolean hasVao = GLContext.getCapabilities().OpenGL30 || GLContext.getCapabilities().GL_ARB_vertex_array_object;
            for (int i = 0; i < 30; i++) {
                glRotatef(12, 0, 1, 0);
                light.model.rotate((float) Math.toRadians(12), axle);
                light.normal.load(light.model); // rotation only
                light.reset(0, 0, 0);
                light.color(.8f, (i + 1) / 30f, .5f, .75f);
                light.compute(wheel, i == 29);
                glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
                if (i == 0 || (i == 1 && hasVao)) drawWithCallerState(vbo, wheel, light, i == 1);
                else check(vbo.draw(wheel, light), "unexpected fallback");
                ByteBuffer image = pixels();
                glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
                WorldLitModel.drawTessellator(wheel, light, null);
                check(image.equals(pixels()), "Tessellator and VBO images differ at draw " + i);
            }
            check(wheel.stats.uploads == 1, "static upload repeated");
            vbo.clear();
            check(vbo.draw(wheel, light) && wheel.stats.uploads == 2, "did not re-upload after clear");
            vbo.clear();
            check(glGetError() == GL_NO_ERROR, "GL error");
            // Simulate an upload reporting an error instead of throwing. Expect one warning.
            glEnable(-1);
            check(!vbo.draw(wheel, light) && !vbo.draw(wheel, light), "failed VBO was retried");
            WorldLitModel.drawTessellator(wheel, light, null);
            check(glGetError() == GL_NO_ERROR && wheel.stats.uploads == 2, "fallback");
            System.out.println("Water wheel: 30 matching poses, one static upload; VAO=" + hasVao + ", clear and fallback passed");
            ModelSceneRegression.run();
        } finally {
            target.destroy();
        }
    }

    private static void drawWithCallerState(ModelVbo vbo, ModelMesh.Group wheel, VertexLighting light, boolean testVao) {
        glPushAttrib(GL_CURRENT_BIT | GL_TEXTURE_BIT);
        glPushClientAttrib(GL_CLIENT_VERTEX_ARRAY_BIT);
        int vao = testVao ? glGenVertexArrays() : 0;
        if (testVao) glBindVertexArray(vao);
        int array = glGenBuffers(), elements = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, array);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, elements);
        glVertexPointer(3, GL_FLOAT, 32, 4L);
        glColorPointer(4, GL_UNSIGNED_BYTE, 32, 16L);
        glTexCoordPointer(2, GL_FLOAT, 32, 20L);
        glClientActiveTexture(GL_TEXTURE1);
        glTexCoordPointer(2, GL_SHORT, 32, 28L);
        glEnableClientState(GL_TEXTURE_COORD_ARRAY);
        glActiveTexture(GL_TEXTURE1);
        glMultiTexCoord2f(GL_TEXTURE1, 112, 48);
        glColor4f(.25f, .5f, .75f, 1);
        check(vbo.draw(wheel, light), "draw fell back");
        if (testVao) check(glGetInteger(GL_VERTEX_ARRAY_BINDING) == vao, "caller VAO");
        check(glGetInteger(GL_ARRAY_BUFFER_BINDING) == array && glGetInteger(GL_ELEMENT_ARRAY_BUFFER_BINDING) == elements, "buffer bindings");
        check(glGetInteger(GL_ACTIVE_TEXTURE) == GL_TEXTURE1 && glGetInteger(GL_CLIENT_ACTIVE_TEXTURE) == GL_TEXTURE1, "texture units");
        check(glGetFloat(GL_CURRENT_COLOR) == .25f && glGetFloat(GL_CURRENT_TEXTURE_COORDS) == 112, "color/lightmap");
        check(!glIsEnabled(GL_VERTEX_ARRAY) && !glIsEnabled(GL_COLOR_ARRAY) && glIsEnabled(GL_TEXTURE_COORD_ARRAY), "arrays");
        check(pointer(GL_VERTEX_ARRAY_POINTER) == 4 && pointer(GL_COLOR_ARRAY_POINTER) == 16 && pointer(GL_TEXTURE_COORD_ARRAY_POINTER) == 28, "pointers");
        glClientActiveTexture(GL_TEXTURE0);
        check(!glIsEnabled(GL_TEXTURE_COORD_ARRAY) && pointer(GL_TEXTURE_COORD_ARRAY_POINTER) == 20, "base UV");
        glPopClientAttrib();
        glPopAttrib();
        if (testVao) glDeleteVertexArrays(vao);
        glDeleteBuffers(elements);
        glDeleteBuffers(array);
    }

    private static long pointer(int name) {return MemoryUtil.getAddress(glGetPointer(name, 1));}

    static void texture(int unit) {
        glActiveTexture(unit);
        glEnable(GL_TEXTURE_2D);
        glBindTexture(GL_TEXTURE_2D, glGenTextures());
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        ByteBuffer data = BufferUtils.createByteBuffer(16 * 16 * 4);
        for (int i = 0; i < 256; i++) data.put((byte) i).put((byte) (i << 4)).put((byte) 255).put((byte) 255);
        data.flip();
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 16, 16, 0, GL_RGBA, GL_UNSIGNED_BYTE, data);
    }

    static ByteBuffer pixels() {
        ByteBuffer image = BufferUtils.createByteBuffer(SIZE * SIZE * 4);
        glReadPixels(0, 0, SIZE, SIZE, GL_RGBA, GL_UNSIGNED_BYTE, image);
        check(image.get((SIZE * SIZE / 2 + SIZE / 2) * 4 + 2) != 0, "empty image center");
        return image;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
