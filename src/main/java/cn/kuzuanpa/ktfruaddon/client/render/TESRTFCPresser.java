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

import cn.kuzuanpa.ktfruaddon.tile.machine.TFCPresser;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

import static net.minecraftforge.common.util.ForgeDirection.VALID_DIRECTIONS;

public class TESRTFCPresser extends WorldLitTESR {
    WorldLitModel model = new WorldLitModel(new ResourceLocation("ktfruaddon:models/tfc_presser.obj"));
    ResourceLocation texture = new ResourceLocation("ktfruaddon:textures/specialRend/TFCPresser.png");

    @Override
    protected void renderTileEntity(TileEntity til, double x, double y, double z, float f, WorldRenderContext context) {
        if (! (til instanceof TFCPresser)) return;
        TFCPresser tile = (TFCPresser)til;
        GL11.glPushMatrix();

        //Rotate and move the model into position
        GL11.glTranslated(x + .5f, y+ .6f, z + .5f);
        ForgeDirection front = VALID_DIRECTIONS[tile.mFacing];
        GL11.glRotatef((front.offsetX == 1 ? 180 : 0) + front.offsetZ*90f, 0, 1, 0);

        bindTexture(texture);
        model.renderPart(context, "body");

        if(tile.raisingTimer > -40){
            float interpolated = tile.prevTESRRasingTimer + (tile.TESRRasingTimer - tile.prevTESRRasingTimer) * f;
            float timer = (interpolated + 42) / 40F;
            float factorDown = (float) Math.max(0.0f, Math.min(1.0f, 1-Math.pow(timer, 4f))) * .5f;
            float factorUp = Math.max(0.0f, Math.min(1.0f, timer* 1.3f - 1.6f)) * .5f;
            GL11.glTranslated(0, timer>1?factorUp-0.5 :factorDown - 0.5, 0);
        }
        model.renderPart(context, "rod");

        GL11.glColor4f(1f, 1f, 1f, 1f);

        GL11.glPopMatrix();
    }
}
