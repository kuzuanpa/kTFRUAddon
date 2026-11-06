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

import cn.kuzuanpa.ktfruaddon.tile.multiblock.machine.MaskAlignerUVPlus;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

import static net.minecraftforge.common.util.ForgeDirection.VALID_DIRECTIONS;

public class TESRMaskAlignerUVP extends WorldLitTESR {
    WorldLitModel model = new WorldLitModel(new ResourceLocation("ktfruaddon:models/mask_aligner_2.obj"));
    ResourceLocation texture = new ResourceLocation("ktfruaddon:textures/specialRend/mask_aligner_2.png");

    @Override
    protected void renderTileEntity(TileEntity til, double x, double y, double z, float f, WorldRenderContext context) {
        if (! (til instanceof MaskAlignerUVPlus)) return;
        MaskAlignerUVPlus tile = (MaskAlignerUVPlus)til;
        if(!tile.checkStructure(false))return;
        GL11.glPushMatrix();

        //Rotate and move the model into position
        GL11.glTranslated(x + .5f, y, z + .5f);
        ForgeDirection front = VALID_DIRECTIONS[tile.mFacing];
        GL11.glRotatef((front.offsetX == 1 ? 180 : 0) + front.offsetZ*90f, 0, 1, 0);
        GL11.glTranslated(-0.5f, 0,+1.5f);

        bindTexture(texture);
        model.renderPart(context, "base");

        int timer = (int)tile.getTimer() % 512 /8;
        float clientX = tile.prevClientX + (tile.clientX - tile.prevClientX) * f;
        float clientY = tile.prevClientY + (tile.clientY - tile.prevClientY) * f;

        GL11.glPushMatrix();
        GL11.glTranslatef(clientY,0,0);
        model.renderPart(context, "arm.z");
        GL11.glPopMatrix();

        GL11.glPushMatrix();
        GL11.glTranslatef(0,0,clientX);
        model.renderPart(context, "arm.x");
        GL11.glPopMatrix();

        if(tile.mActive) {
            GL11.glPushMatrix();
            GL11.glTranslatef(clientY,0,clientX);
            model.renderPart(context, "wafer");
            GL11.glPopMatrix();

            model.renderPart(context, "model");
        }
        if((!tile.mActive && tile.mRunning) || (tile.mActive && tile.getTimer() % 512 /8F - timer > 0.2)){
            GL11.glColor4f(1f, 1f, 1f, 1f);

            model.renderPart(context, "light", true);
        }

        GL11.glColor4f(1f, 1f, 1f, 1f);

        GL11.glPopMatrix();
    }
}
