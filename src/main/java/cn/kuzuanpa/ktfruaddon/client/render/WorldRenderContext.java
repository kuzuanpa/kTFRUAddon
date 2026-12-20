package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.world.IBlockAccess;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.GLContext;
import org.lwjgl.util.vector.Matrix4f;

import java.nio.FloatBuffer;

import static org.lwjgl.opengl.ARBVertexArrayObject.*;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL15.*;

/** Owns GL state for one TESR. The model-view matrix remains the only source of animated poses. */
final class WorldRenderContext {
    // LWJGL 2 checks for 16 floats on every glGetFloat call, even for RGBA.
    private final FloatBuffer buffer = BufferUtils.createFloatBuffer(16);
    private final Matrix4f inverseView = new Matrix4f();
    final VertexLighting light = new VertexLighting();
    private float oldLightX, oldLightY, red, green, blue, alpha;
    private int oldMatrixMode, oldModelDepth, oldVao;
    private boolean validView;

    void begin(IBlockAccess world, double cameraX, double cameraY, double cameraZ, int pass) {
        oldLightX = OpenGlHelper.lastBrightnessX; oldLightY = OpenGlHelper.lastBrightnessY;
        oldMatrixMode = glGetInteger(GL_MATRIX_MODE);
        oldModelDepth = glGetInteger(GL_MODELVIEW_STACK_DEPTH);
        glPushAttrib(GL_ALL_ATTRIB_BITS);
        oldVao = pushArrays();
        glMatrixMode(GL_MODELVIEW);
        readMatrix(inverseView);
        validView = Matrix4f.invert(inverseView, inverseView) != null;
        glPushMatrix();
        glDisable(GL_LIGHTING);
        prepareTessellator();
        OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        glEnable(GL_TEXTURE_2D);
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
        glEnable(GL_TEXTURE_2D);
        glEnable(GL_DEPTH_TEST);
        glDepthMask(pass != 1);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glShadeModel(GL_SMOOTH);
        glColor4f(1, 1, 1, 1);
        light.reset(world, cameraX, cameraY, cameraZ);
    }

    /** Client pointers are illegal in a non-default VAO. LWJGL also tracks that VAO's EBO
     * outside the client stack, so isolate both draw paths on the default VAO. */
    static int pushArrays() {
        ContextCapabilities caps = GLContext.getCapabilities();
        int vao = caps.OpenGL30 || caps.GL_ARB_vertex_array_object ? glGetInteger(GL_VERTEX_ARRAY_BINDING) : 0;
        if (vao != 0) glBindVertexArray(0);
        glPushClientAttrib(GL_CLIENT_VERTEX_ARRAY_BIT);
        return vao;
    }

    static void popArrays(int vao) {
        glPopClientAttrib();
        if (vao != 0) glBindVertexArray(vao);
    }

    /** Vanilla Tessellator uses client-memory pointers and assumes the default client texture. */
    static void prepareTessellator() {
        if (GLContext.getCapabilities().OpenGL15) glBindBuffer(GL_ARRAY_BUFFER, 0);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
        glDisableClientState(GL_NORMAL_ARRAY);
    }

    void end() {
        light.release();
        glMatrixMode(GL_MODELVIEW);
        for (int depth = glGetInteger(GL_MODELVIEW_STACK_DEPTH); depth > oldModelDepth; depth--) glPopMatrix();
        popArrays(oldVao);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, oldLightX, oldLightY);
        glPopAttrib();
        glMatrixMode(oldMatrixMode);
    }

    /** Capture legacy direct GL transforms and tint, including non-uniform scale. */
    boolean beginPart() {
        readMatrix(light.model);
        buffer.clear();
        glGetFloat(GL_CURRENT_COLOR, buffer);
        red = buffer.get(0); green = buffer.get(1); blue = buffer.get(2); alpha = buffer.get(3);
        light.color(red, green, blue, alpha);
        return validView && transformPart(inverseView, light.model, light.model, light.normal);
    }

    void endPart() {glColor4f(red, green, blue, alpha);}
    void minimumBlockLight(int light) {this.light.minimumBlockLight(light);}

    static boolean transformPart(Matrix4f inverseView, Matrix4f modelView, Matrix4f model, Matrix4f normal) {
        Matrix4f.mul(inverseView, modelView, model);
        // LWJGL tests the determinant and returns null for a completely retracted part.
        if (Matrix4f.invert(model, normal) == null) return false;
        normal.transpose();
        return true;
    }

    private void readMatrix(Matrix4f target) {
        buffer.clear();
        glGetFloat(GL_MODELVIEW_MATRIX, buffer);
        target.load(buffer);
    }

    void vertex(Tessellator tessellator, double x, double y, double z, float nx, float ny, float nz,
                double u, double v, boolean emissive) {
        light.vertex(tessellator, x, y, z, nx, ny, nz, u, v, emissive);
    }
}
