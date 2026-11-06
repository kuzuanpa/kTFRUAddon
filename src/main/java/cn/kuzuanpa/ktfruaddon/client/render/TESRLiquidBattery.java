/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.

 * kTFRUAddon is Open Source and distributed under the
 * AGPLv3 License: https://www.gnu.org/licenses/agpl-3.0.txt
 *
 */

package cn.kuzuanpa.ktfruaddon.client.render;

import cn.kuzuanpa.ktfruaddon.tile.multiblock.energy.storage.LiquidBattery;
import codechicken.lib.vec.BlockCoord;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraftforge.fluids.FluidStack;
import org.lwjgl.opengl.GL11;

import java.util.List;

import static org.lwjgl.opengl.GL11.*;

public class TESRLiquidBattery extends WorldLitTESR {
    @Override
    protected void renderTileEntity(TileEntity t, double x, double y, double z, float f, WorldRenderContext context) {
        if (!(t instanceof LiquidBattery)) return;
        LiquidBattery tile = (LiquidBattery) t;
        if (!tile.mStructureOkay || tile.disableTESR || !tile.mTank.has()) return;
        FluidStack fluid = tile.mTank.getFluid();
        IIcon icon = fluid.getFluid().getIcon(fluid);
        if (icon == null) return;
        double level = tile.liquidYLevelRender / 100.0;
        List<BlockCoord> space = tile.layeredTESRRenderSpace.get((short) Math.ceil(level));
        if (space == null || space.isEmpty()) return;

        GL11.glTranslated(x, y, z);
        int color = fluid.getFluid().getColor(fluid);
        GL11.glColor4f(((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F, (color & 255) / 255F, 1);
        bindTexture(TextureMap.locationBlocksTexture);
        // Draw the same surface from either side, with the same light and no duplicate coplanar faces.
        glDisable(GL_CULL_FACE);
        context.minimumBlockLight(fluid.getFluid().getLuminosity(fluid));
        context.beginPart();
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        double sy = level - tile.yCoord + 0.999;
        for (BlockCoord vec : space) {
            double sx = vec.x - tile.xCoord, sz = vec.z - tile.zCoord;
            context.vertex(tessellator, sx, sy, sz, 0, 1, 0, icon.getMinU(), icon.getMaxV(), false);
            context.vertex(tessellator, sx, sy, sz + 1, 0, 1, 0, icon.getMaxU(), icon.getMaxV(), false);
            context.vertex(tessellator, sx + 1, sy, sz + 1, 0, 1, 0, icon.getMaxU(), icon.getMinV(), false);
            context.vertex(tessellator, sx + 1, sy, sz, 0, 1, 0, icon.getMinU(), icon.getMinV(), false);
        }
        tessellator.draw();
        context.endPart();
    }
}
