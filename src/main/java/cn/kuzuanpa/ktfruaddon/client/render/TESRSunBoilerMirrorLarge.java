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

import cn.kuzuanpa.ktfruaddon.tile.multiblock.energy.generator.SunHeaterMirrorLarge;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

import static net.minecraftforge.common.util.ForgeDirection.VALID_DIRECTIONS;

public class TESRSunBoilerMirrorLarge extends WorldLitTESR {
    WorldLitModel model = new WorldLitModel(new ResourceLocation("ktfruaddon:models/sunboiler/mirror_large.obj"));
    ResourceLocation texture = new ResourceLocation("ktfruaddon:textures/specialRend/sunboiler/mirror.png");

    @Override
    protected void renderTileEntity(TileEntity til, double x,
                                   double y, double z, float f, WorldRenderContext context) {
        if (! (til instanceof SunHeaterMirrorLarge)) return;
        SunHeaterMirrorLarge tile = (SunHeaterMirrorLarge)til;
        if(!tile.checkStructure(false))return;
        GL11.glPushMatrix();

        //Rotate and move the model into position
        GL11.glTranslated(x, y, z );
        GL11.glTranslatef(0.5f, 0, 0.5f);
        ForgeDirection front = VALID_DIRECTIONS[tile.mFacing];
        GL11.glRotatef((front.offsetX == 1 ? 180 : 0) + front.offsetZ*90f, 0, 1, 0);
            bindTexture(texture);
            model.renderPart(context, "base");

        GL11.glPushMatrix();

            GL11.glRotatef(-tile.rotateHorizontal, 0, 1, 0);

            GL11.glTranslatef(0, 1.79f, 0);
            GL11.glRotatef(tile.rotateVertical, 0, 0, 1);
            GL11.glTranslatef(0, -1.79f, 0);
            model.renderPart(context, "mirror");
        GL11.glPopMatrix();
        GL11.glPushMatrix();
            GL11.glRotatef(-tile.rotateHorizontal, 0, 1, 0);
            model.renderPart(context, "rotate");

        GL11.glPopMatrix();
        GL11.glColor4f(1f, 1f, 1f, 1f);

        GL11.glPopMatrix();
    }
}
