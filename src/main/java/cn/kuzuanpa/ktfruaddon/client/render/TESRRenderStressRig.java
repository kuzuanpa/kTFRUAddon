package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.IBlockAccess;

import static org.lwjgl.opengl.GL11.*;

public final class TESRRenderStressRig extends WorldLitTESR {
    private static final byte WEST = 4;
    private static final WorldLitModel MODEL = new WorldLitModel(new ResourceLocation("ktfruaddon:models/render_stress_rig.obj"));
    private static final ResourceLocation TEXTURE = new ResourceLocation("ktfruaddon:textures/specialRend/RenderStressRig.png");
    private static final BlockPart FRAME = new BlockPart(MODEL.part("frame"), TEXTURE, .55f);
    private static final WorldLitModel.Part INTAKE = MODEL.part("intake");
    private static final WorldLitModel.Part ROTOR = MODEL.part("rotor");
    static final ItemModel ITEM = FRAME.item(INTAKE);

    // One control for an entire test array. No other player's client can turn it on.
    private static volatile int stages;

    public static int changeLoad(boolean stop) {
        stages = stop || stages == 16 ? 0 : Math.max(1, stages * 4);
        return stages;
    }

    public static boolean bake(RenderBlocks renderer, IBlockAccess world, int x, int y, int z) {
        return FRAME.bake(renderer, world, x, y, z, WEST);
    }

    public static boolean renderItem() {
        ITEM.render(WEST);
        return true;
    }

    @Override
    protected void renderTileEntity(TileEntity tile, double x, double y, double z, float partialTick, WorldRenderContext context) {
        bindTexture(TEXTURE);
        float angle = (tile.getWorldObj().getTotalWorldTime() % 120 + partialTick) * 3;
        draw(context, x, y, z, angle);
    }

    static void draw(WorldRenderContext context, double x, double y, double z, float angle) {
        int count = stages;
        FRAME.pose(x, y, z, WEST);
        FRAME.renderIfNotBaked(context);
        spin(context, INTAKE, 0, count == 0 ? 0 : angle);
        if (count == 0) return;
        MODEL.renderPart(context, "lights", true);
        // At 16 stages the pitch is .044 blocks for a .038-wide hub.
        for (int i = 0; i < count; i++) {
            float offset = count == 1 ? 0 : .66f * i / (count - 1) - .33f;
            spin(context, ROTOR, offset, (i % 2 == 0 ? -angle : angle) + 17 * i);
        }
    }

    private static void spin(WorldRenderContext context, WorldLitModel.Part part, float offset, float angle) {
        glPushMatrix();
        try {
            glTranslatef(offset, 0, 0);
            glRotatef(angle, 1, 0, 0);
            part.render(context);
        } finally {
            glPopMatrix();
        }
    }
}
