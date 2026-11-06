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

import cn.kuzuanpa.ktfruaddon.api.tile.base.ModelRenderBaseMultiBlockMachine;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

import static net.minecraftforge.common.util.ForgeDirection.VALID_DIRECTIONS;

public class TESRExampleMultiBlock extends WorldLitTESR {
    WorldLitModel model = new WorldLitModel(new ResourceLocation("ktfruaddon:models/lathe.obj"));

    ResourceLocation texture = new ResourceLocation("ktfruaddon:textures/specialRend/lathe.png");

    @Override
    protected void renderTileEntity(TileEntity tile, double x,
                                   double y, double z, float f, WorldRenderContext context) {
        ModelRenderBaseMultiBlockMachine multiBlockTile = (ModelRenderBaseMultiBlockMachine)tile;
        boolean rendNow =false;

        GL11.glPushMatrix();

        //Rotate and move the model into position
        GL11.glTranslated(x + .5f, y, z + 0.5f);
        ForgeDirection front = VALID_DIRECTIONS[multiBlockTile.mFacing];
        GL11.glRotatef((front.offsetX == 1 ? 180 : 0) + front.offsetZ*90f, 0, 1, 0);
        GL11.glTranslated(-.5f, 5f, -2.5f);

        bindTexture(texture);
        model.renderAll(context);

        ItemStack outputStack;
        if(multiBlockTile.mActive) {

            float progress = multiBlockTile.mProgress/(float)multiBlockTile.mMaxProgress;

            bindTexture(texture);

            GL11.glPushMatrix();
            if(progress < 0.95f)
                GL11.glTranslatef(0f, 0f, progress/.95f);
            else
                GL11.glTranslatef(0f, 0f, (1 - progress)/.05f);

            model.renderPart(context, "Tray");
            GL11.glPopMatrix();

            GL11.glPushMatrix();
            GL11.glTranslatef(.5f, 1.5625f, 0f);
            GL11.glRotatef(progress*1500, 0, 0, 1);
            model.renderPart(context, "Cylinder");

            int color;
            //Check for rare bug when outputs is null, usually occurs if player opens machine within 1st tick
            //if(multiBlockTile.getOutputs() != null && (outputStack = multiBlockTile.getOutputs().get(0)) != null)
            //    color = MaterialRegistry.getColorFromItemMaterial(outputStack);
            //else
                color = 0xffffff;

            GL11.glColor3d((0xff & color >> 16)/256f, (0xff & color >> 8)/256f , (color & 0xff)/256f);

            model.renderPart(context, "rod");
            GL11.glPopMatrix();

            GL11.glColor4f(1f, 1f, 1f, 1f);
        }
        else {
            bindTexture(texture);
                model.renderPart(context, "body");

            model.renderPart(context, "Tray");
            //specialRend.renderAllExcept("rod", "Cylinder");
        }
        GL11.glPopMatrix();
    }
}
