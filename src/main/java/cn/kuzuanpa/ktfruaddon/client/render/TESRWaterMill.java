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

import cn.kuzuanpa.ktfruaddon.tile.energy.generator.WaterMill;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

public class TESRWaterMill extends WorldLitTESR {
    /**this model is copied from Create under MIT license**/
    private static final WorldLitModel.Part WHEEL = new WorldLitModel(new ResourceLocation("ktfruaddon:models/water_wheel.obj"))
            .part("Waterwheel_Big_Axle.007");
    private static final ResourceLocation TEXTURE = new ResourceLocation("ktfruaddon:textures/specialRend/TFCBrichPlank.png");
    static final ItemModel ITEM = new ItemModel(TEXTURE, TESRWaterMill::orient, WHEEL);

    public static void renderItem(byte facing) {ITEM.render(facing);}
    public static float itemScale() {return ITEM.scale();}

    private static void orient(byte facing) {
        ForgeDirection front = ForgeDirection.getOrientation(facing);
        GL11.glRotatef(90f-front.offsetY*90f, 1, 0, 0);
        GL11.glRotatef(front.offsetX*-90f, 0, 0, 1);
    }

    @Override
    protected void renderTileEntity(TileEntity til, double x, double y, double z, float f, WorldRenderContext context) {
        if (! (til instanceof WaterMill)) return;
        WaterMill tile = (WaterMill)til;
        GL11.glPushMatrix();

        //Rotate and move the model into position
        GL11.glTranslated(x, y, z );
        GL11.glTranslatef(0.5f, 0.5f, 0.5f);
        orient(tile.mFacing);

        GL11.glRotatef(tile.prevClientAngle + (tile.clientAngle - tile.prevClientAngle) * f, 0, 1, 0);

        bindTexture(TEXTURE);
        WHEEL.render(context);

        GL11.glColor4f(1f, 1f, 1f, 1f);

        bindTexture(TextureMap.locationBlocksTexture);
        GL11.glPopMatrix();
    }
}
