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

import cn.kuzuanpa.ktfruaddon.api.tile.util.utils;
import cn.kuzuanpa.ktfruaddon.tile.multiblock.machine.CNCMachine3;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

import static net.minecraftforge.common.util.ForgeDirection.VALID_DIRECTIONS;

public class TESRCNCMachine3 extends WorldLitTESR {
    WorldLitModel model = new WorldLitModel(new ResourceLocation("ktfruaddon:models/CNCMachine3.obj"));
    ResourceLocation texture = new ResourceLocation("ktfruaddon:textures/specialRend/CNCMachine3.png");

    @Override
    protected void renderTileEntity(TileEntity t, double x,
                                   double y, double z, float f, WorldRenderContext context) {
        if(! (t instanceof CNCMachine3))return;
        CNCMachine3 tile = (CNCMachine3)t;
        if(!tile.mStructureOkay)return;
        GL11.glPushMatrix();

        //Rotate and move the specialRend into position
        GL11.glTranslatef((float) utils.getXOffset(tile.mFacing,-1.5D,1D),0,(float)utils.getZOffset(tile.mFacing,-1.5D,1D));
        GL11.glTranslated(x, y, z );
        GL11.glTranslatef(0.5f, 0, 0.5f);
        ForgeDirection front = VALID_DIRECTIONS[tile.mFacing];
        GL11.glRotatef((front.offsetX == 1 ? 180 : 0) + front.offsetZ*90f, 0, 1, 0);
        GL11.glRotatef(-90,0,1,0);

        bindTexture(texture);
        model.renderPart(context, "base");

        if(!tile.invempty()||tile.mActive) model.renderPart(context, "processingItem");

        if (tile.processTime > 0 && tile.proTime > 0) {
            float progress = Math.max(0, tile.processTime - f) / tile.proTime;
            float factor = 0.5F - Math.abs(progress - 0.5F);
            GL11.glTranslatef(tile.headMoveToX / 10000F * factor,
                    Math.max(8 * Math.abs(progress - 0.5F), 3.21F) - 4F,
                    tile.headMoveToZ / 10000F * factor);
        }
        model.renderPart(context, "head");

        GL11.glColor4f(1,1,1,1);
        GL11.glPopMatrix();
    }
}
