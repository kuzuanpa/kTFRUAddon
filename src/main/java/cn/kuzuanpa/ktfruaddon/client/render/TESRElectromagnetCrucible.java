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

import cn.kuzuanpa.ktfruaddon.tile.multiblock.machine.ElectromagnetCrucible;
import gregapi.oredict.OreDictMaterial;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

import java.util.Map;

import static gregapi.data.CS.PX_P;
import static net.minecraftforge.common.util.ForgeDirection.VALID_DIRECTIONS;

public class TESRElectromagnetCrucible extends WorldLitTESR {
    ResourceLocation texture = new ResourceLocation("ktfruaddon:textures/ElectromagnetCrucible.png");

    @Override
    protected void renderTileEntity(TileEntity t, double x, double y, double z, float f, WorldRenderContext context) {
        if (!(t instanceof ElectromagnetCrucible)) return;
        ElectromagnetCrucible tile = (ElectromagnetCrucible)t;
        boolean rendNow =false;
        for (byte i = 0; i < 6; i++) {
            if (tile.shouldSideBeRendered(i)) rendNow = true;
        }
        if (!rendNow||!tile.checkStructure(false))return;
        Map<Short,Short> map = tile.mDisplayContent;
        if(map.isEmpty()) return;

        GL11.glPushMatrix();

        GL11.glTranslated(x + .5f, y, z + 0.5f);
        ForgeDirection front = VALID_DIRECTIONS[tile.mFacing];
        GL11.glRotatef((front.offsetX == 1 ? 180 : 0) + front.offsetZ*90f, 0, 1, 0);
        GL11.glTranslated(-.501f, 0, -.5f);

        float index = 0.0f;
        bindTexture(texture);
        for (Map.Entry<Short, Short> entry : map.entrySet()) {
            OreDictMaterial mat = OreDictMaterial.get(entry.getKey());
            if(mat == null) continue;
            GL11.glColor4ub( (byte)mat.mRGBaSolid[0], (byte)mat.mRGBaSolid[1], (byte)mat.mRGBaSolid[2], (byte)mat.mRGBaSolid[3]);
            float height = (Math.abs(entry.getValue())/32000F)*PX_P[9];
            drawTextureRect(context, Tessellator.instance, PX_P[8], index + PX_P[4], entry.getValue()>0? 0:0/*todo: different soild and molten*/, 0, -PX_P[4], height);
            index+=height;
            GL11.glColor4f(1f, 1f, 1f, 1f);
        }
        GL11.glPopMatrix();
    }

    private void drawTextureRect(WorldRenderContext context, Tessellator tessellator, float x, float y, float u, float v, float width, float height){
        final float f  = 0.00390625F;
        final float f1 = 0.00390625F;
        context.beginPart();
        tessellator.startDrawingQuads();
        context.vertex(tessellator, 0, y + height, x, -1, 0, 0, (u * f), (v + height) * f1, false);
        context.vertex(tessellator, 0, y + height, x + width, -1, 0, 0, (u + width) * f, (v + height) * f1, false);
        context.vertex(tessellator, 0, y, x + width, -1, 0, 0, (u + width) * f, v * f1, false);
        context.vertex(tessellator, 0, y, x, -1, 0, 0, (u * f), v * f1, false);
        tessellator.draw();
        context.endPart();
    }
}
