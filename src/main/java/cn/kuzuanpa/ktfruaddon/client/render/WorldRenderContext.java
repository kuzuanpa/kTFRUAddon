package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import org.lwjgl.BufferUtils;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector4f;

import java.nio.FloatBuffer;

import static org.lwjgl.opengl.GL11.*;

/** World-space surface lighting, independent of the controller's (often opaque) block and GL item lights. */
final class WorldRenderContext {
    static final int FULL_BRIGHT = 0x00F000F0;
    private final FloatBuffer matrixBuffer = BufferUtils.createFloatBuffer(16);
    // LWJGL 2 checks for 16 floats on every glGetFloat call, even for RGBA.
    private final FloatBuffer colorBuffer = BufferUtils.createFloatBuffer(16);
    private final Matrix4f inverseView = new Matrix4f(), model = new Matrix4f(), normal = new Matrix4f();
    private final Vector4f position = new Vector4f(), direction = new Vector4f();
    private World world;
    private final SurfaceLighting lighting = new SurfaceLighting((x, y, z) -> {
        int value = world.getLightBrightnessForSkyBlocks(x, y, z, 0);
        if (world.getBlock(x, y, z).getLightOpacity(world, x, y, z) > 0) value |= Integer.MIN_VALUE;
        return value;
    });
    private double originX, originY, originZ;
    private float oldLightX, oldLightY, red, green, blue, alpha;
    private int oldMatrixMode, oldModelDepth, minimumBlockLight;

    void begin(TileEntity tile, double x, double y, double z) {
        world = tile.getWorldObj();
        originX = tile.xCoord - x; originY = tile.yCoord - y; originZ = tile.zCoord - z;
        lighting.reset();
        oldLightX = OpenGlHelper.lastBrightnessX; oldLightY = OpenGlHelper.lastBrightnessY;
        oldMatrixMode = glGetInteger(GL_MATRIX_MODE);
        oldModelDepth = glGetInteger(GL_MODELVIEW_STACK_DEPTH);
        minimumBlockLight = 0;
        glPushAttrib(GL_ALL_ATTRIB_BITS);
        glPushClientAttrib(GL_CLIENT_VERTEX_ARRAY_BIT);
        glMatrixMode(GL_MODELVIEW);
        readMatrix(inverseView);
        Matrix4f.invert(inverseView, inverseView);
        glPushMatrix();
        glDisable(GL_LIGHTING);
        OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        glEnable(GL_TEXTURE_2D);
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
        glEnable(GL_TEXTURE_2D);
        glEnable(GL_DEPTH_TEST);
        glDepthMask(net.minecraftforge.client.MinecraftForgeClient.getRenderPass() != 1);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glShadeModel(GL_SMOOTH);
        glColor4f(1, 1, 1, 1);
    }

    void end() {
        glMatrixMode(GL_MODELVIEW);
        while (glGetInteger(GL_MODELVIEW_STACK_DEPTH) > oldModelDepth) glPopMatrix();
        glPopClientAttrib();
        glPopAttrib();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, oldLightX, oldLightY);
        glMatrixMode(oldMatrixMode);
        world = null;
    }

    /** Capture the animated model transform, after translations/rotations and before emitting a part. */
    void beginPart() {
        readMatrix(model);
        transformPart(inverseView, model, model, normal);
        colorBuffer.clear();
        glGetFloat(GL_CURRENT_COLOR, colorBuffer);
        red = colorBuffer.get(0); green = colorBuffer.get(1); blue = colorBuffer.get(2); alpha = colorBuffer.get(3);
    }

    void endPart() {glColor4f(red, green, blue, alpha);}

    void minimumBlockLight(int light) {minimumBlockLight = Math.max(0, Math.min(15, light)) * 16;}

    static void transformPart(Matrix4f inverseView, Matrix4f modelView, Matrix4f model, Matrix4f normal) {
        Matrix4f.mul(inverseView, modelView, model);
        Matrix4f.invert(model, normal);
        normal.transpose();
    }

    private void readMatrix(Matrix4f target) {
        matrixBuffer.clear();
        glGetFloat(GL_MODELVIEW_MATRIX, matrixBuffer);
        target.load(matrixBuffer);
    }

    void vertex(Tessellator tessellator, double x, double y, double z, float nx, float ny, float nz,
                double u, double v, boolean emissive) {
        direction.set(nx, ny, nz, 0);
        Matrix4f.transform(normal, direction, direction);
        float length = (float) Math.sqrt(direction.x * direction.x + direction.y * direction.y + direction.z * direction.z);
        if (length > 0) {direction.x /= length; direction.y /= length; direction.z /= length;}
        float shade = emissive ? 1 : SurfaceLighting.shade(direction.x, direction.y, direction.z);
        position.set((float) x, (float) y, (float) z, 1);
        Matrix4f.transform(model, position, position);
        int brightness = emissive ? FULL_BRIGHT : lighting.brightness(originX + position.x + direction.x * 0.02,
                originY + position.y + direction.y * 0.02, originZ + position.z + direction.z * 0.02,
                direction.x, direction.y, direction.z);
        brightness = SurfaceLighting.maxLight(brightness, minimumBlockLight);
        tessellator.setBrightness(brightness);
        tessellator.setColorRGBA_F(red * shade, green * shade, blue * shade, alpha);
        tessellator.addVertexWithUV(x, y, z, u, v);
    }

}
