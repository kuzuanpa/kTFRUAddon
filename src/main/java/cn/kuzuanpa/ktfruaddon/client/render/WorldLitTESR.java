package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.client.MinecraftForgeClient;

/** Keeps lighting, texture, blend, depth and matrix state local to one TESR, including on exceptions. */
public abstract class WorldLitTESR extends TileEntitySpecialRenderer {
    private final WorldRenderContext context = new WorldRenderContext();

    @Override
    public final void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTick) {
        if (tile == null || tile.getWorldObj() == null) return;
        context.begin(tile.getWorldObj(), tile.xCoord - x, tile.yCoord - y, tile.zCoord - z, MinecraftForgeClient.getRenderPass());
        try {
            renderTileEntity(tile, x, y, z, partialTick, context);
        } finally {
            context.end();
        }
    }

    protected abstract void renderTileEntity(TileEntity tile, double x, double y, double z, float partialTick, WorldRenderContext context);
}
