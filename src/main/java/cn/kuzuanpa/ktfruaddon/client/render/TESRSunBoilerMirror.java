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

import cn.kuzuanpa.ktfruaddon.tile.multiblock.parts.SunHeaterMirror;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

public class TESRSunBoilerMirror extends WorldLitTESR {
    private static final WorldLitModel MODEL = new WorldLitModel(new ResourceLocation("ktfruaddon:models/sunboiler/mirror.obj"));
    private static final ResourceLocation TEXTURE = new ResourceLocation("ktfruaddon:textures/specialRend/sunboiler/mirror.png");
    private static final WorldLitModel.Part BASE = MODEL.part("base"), MIRROR = MODEL.part("mirror"), ROTATE = MODEL.part("rotate");
    private static final float PIVOT_Y = .99f, MIRROR_Y = 1.02f;
    static final ItemModel ITEM = new ItemModel(TEXTURE, BASE, ROTATE).add(MIRROR, 0, PIVOT_Y - MIRROR_Y, 0);

    public static void renderItem(byte facing) {ITEM.render(facing);}

    @Override
    protected void renderTileEntity(TileEntity til, double x,
                                   double y, double z, float f, WorldRenderContext context) {
        if (! (til instanceof SunHeaterMirror)) return;
        SunHeaterMirror tile = (SunHeaterMirror)til;
        GL11.glPushMatrix();

        //Rotate and move the model into position
        GL11.glTranslated(x, y, z );
        GL11.glTranslatef(0.5f, 0, 0.5f);
        BlockPart.rotate(tile.mFacing);
        bindTexture(TEXTURE);
        BASE.render(context);

        GL11.glPushMatrix();

            GL11.glRotatef(-tile.rotateHorizontal, 0, 1, 0);

            GL11.glTranslatef(0, PIVOT_Y, 0);
            GL11.glRotatef(tile.rotateVertical, 0, 0, 1);
            GL11.glTranslatef(0, -MIRROR_Y, 0);
            MIRROR.render(context);
        GL11.glPopMatrix();
        GL11.glPushMatrix();
            GL11.glRotatef(-tile.rotateHorizontal, 0, 1, 0);
            ROTATE.render(context);

        GL11.glPopMatrix();
        GL11.glColor4f(1f, 1f, 1f, 1f);

        GL11.glPopMatrix();
    }
}
