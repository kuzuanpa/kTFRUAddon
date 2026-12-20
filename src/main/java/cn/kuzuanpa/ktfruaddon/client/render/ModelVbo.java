package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GLContext;

import java.nio.ByteBuffer;
import java.util.IdentityHashMap;
import java.util.Map;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL15.*;

/** Render-thread resources for one model generation. No GL work until the first draw. */
final class ModelVbo {
    private static final int GEOMETRY_STRIDE = 20, LIGHT_STRIDE = 8;
    private static final class Buffers {
        int vertices, indices;
    }

    private final Map<ModelMesh.Group, Buffers> geometry = new IdentityHashMap<>();
    private ByteBuffer staging;
    private int stream;
    private boolean disabled;

    /** False means nothing was submitted: the caller can still draw this group with Tessellator. */
    boolean draw(ModelMesh.Group group, VertexLighting light) {
        if (disabled) return false;
        boolean submitted = false;
        try {
            if (!GLContext.getCapabilities().OpenGL15) throw new IllegalStateException("OpenGL 1.5 not available");

            int vao = WorldRenderContext.pushArrays();
            glPushAttrib(GL_CURRENT_BIT);
            try {
                Buffers buffers = geometry.get(group);
                boolean first = buffers == null;
                if (first) buffers = upload(group);
                bindGeometry(buffers);
                streamLight(group, light);
                checkError("before submission");
                ModelStats.streamed(group, staging.limit());
                glDrawElements(group.mode, group.indexCount(), GL_UNSIGNED_INT, 0L);
                submitted = true;
                if (first) checkError("after first submission");
            } finally {
                glPopAttrib();
                WorldRenderContext.popArrays(vao);
            }
        } catch (RuntimeException failure) {
            disabled = true;
            clear();
            ModelStats.LOG.warn("VBO disabled until reload ({}): {}", group.name, failure.toString());
        }
        return submitted;
    }

    private Buffers upload(ModelMesh.Group group) {
        Buffers buffers = new Buffers();
        geometry.put(group, buffers); // Also releases partially uploaded groups on failure.
        reserve(group.vertexCount(), GEOMETRY_STRIDE);
        for (int i = 0; i < group.vertexCount(); i++) {
            staging.putFloat(group.x(i)).putFloat(group.y(i)).putFloat(group.z(i));
            staging.putFloat(group.u(i)).putFloat(group.v(i));
        }
        buffers.vertices = newBuffer();
        transfer(GL_ARRAY_BUFFER, buffers.vertices, GL_STATIC_DRAW);
        long bytes = staging.limit();

        reserve(group.indexCount(), Integer.BYTES);
        for (int i = 0; i < group.indexCount(); i++) staging.putInt(group.index(i));
        buffers.indices = newBuffer();
        transfer(GL_ELEMENT_ARRAY_BUFFER, buffers.indices, GL_STATIC_DRAW);
        checkError("uploading static geometry");
        ModelStats.uploaded(group, bytes + staging.limit());
        return buffers;
    }

    private static void bindGeometry(Buffers buffers) {
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, buffers.indices);
        glBindBuffer(GL_ARRAY_BUFFER, buffers.vertices);
        glDisableClientState(GL_NORMAL_ARRAY);
        glVertexPointer(3, GL_FLOAT, GEOMETRY_STRIDE, 0L);
        glEnableClientState(GL_VERTEX_ARRAY);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
        glTexCoordPointer(2, GL_FLOAT, GEOMETRY_STRIDE, 12L);
        glEnableClientState(GL_TEXTURE_COORD_ARRAY);
    }

    private void streamLight(ModelMesh.Group group, VertexLighting light) {
        reserve(group.vertexCount(), LIGHT_STRIDE);
        for (int i = 0; i < group.vertexCount(); i++) putLight(staging, light.rgba(i), light.brightness(i));
        if (stream == 0) stream = newBuffer();
        transfer(GL_ARRAY_BUFFER, stream, GL_STREAM_DRAW);
        glColorPointer(4, GL_UNSIGNED_BYTE, LIGHT_STRIDE, 0L);
        glEnableClientState(GL_COLOR_ARRAY);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
        glTexCoordPointer(2, GL_SHORT, LIGHT_STRIDE, 4L);
        glEnableClientState(GL_TEXTURE_COORD_ARRAY);
    }

    static void putLight(ByteBuffer out, int rgba, int brightness) {
        out.put((byte) (rgba >>> 24)).put((byte) (rgba >>> 16)).put((byte) (rgba >>> 8)).put((byte) rgba);
        out.putShort((short) brightness).putShort((short) (brightness >>> 16)); // block, sky
    }

    private void reserve(int count, int stride) {
        int bytes = Math.multiplyExact(count, stride);
        if (staging == null || staging.capacity() < bytes) {
            try {
                staging = BufferUtils.createByteBuffer(bytes);
            } catch (OutOfMemoryError failure) {
                throw new IllegalStateException("Cannot allocate " + bytes + " direct bytes", failure);
            }
        }
        staging.clear();
    }

    private static int newBuffer() {
        int id = glGenBuffers();
        if (id == 0) throw new IllegalStateException("glGenBuffers returned 0");
        return id;
    }

    private void transfer(int target, int id, int usage) {
        staging.flip();
        glBindBuffer(target, id);
        glBufferData(target, staging, usage);
    }

    private static void checkError(String stage) {
        int error = glGetError();
        if (error != GL_NO_ERROR) throw new IllegalStateException("GL error 0x" + Integer.toHexString(error) + " " + stage);
    }

    void clear() {
        if (stream != 0) glDeleteBuffers(stream);
        stream = 0;
        for (Buffers buffers : geometry.values()) {
            if (buffers.vertices != 0) glDeleteBuffers(buffers.vertices);
            if (buffers.indices != 0) glDeleteBuffers(buffers.indices);
        }
        geometry.clear();
        staging = null;
    }
}
