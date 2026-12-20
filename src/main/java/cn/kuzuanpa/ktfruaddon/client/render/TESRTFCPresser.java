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
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.IBlockAccess;

import static org.lwjgl.opengl.GL11.glTranslated;

public class TESRTFCPresser extends WorldLitTESR {
    private static final WorldLitModel MODEL = new WorldLitModel(new ResourceLocation("ktfruaddon:models/tfc_presser.obj"));
    private static final ResourceLocation TEXTURE = new ResourceLocation("ktfruaddon:textures/specialRend/TFCPresser.png");
    private static final BlockPart BODY = new BlockPart(MODEL.part("body"), TEXTURE, .6f);
    private static final WorldLitModel.Part ROD = MODEL.part("rod");
    static final ItemModel ITEM = BODY.item(ROD);

    public static boolean bake(RenderBlocks renderer, IBlockAccess world, int x, int y, int z, byte facing) {
        return BODY.bake(renderer, world, x, y, z, facing);
    }

    public static boolean renderItem(byte facing) {
        ITEM.render(facing);
        return true;
    }

    @Override
    protected void renderTileEntity(TileEntity til, double x, double y, double z, float f, WorldRenderContext context) {
        if (!(til instanceof TFCPresser)) return;
        TFCPresser tile = (TFCPresser) til;
        bindTexture(TEXTURE);
        BODY.pose(x, y, z, tile.mFacing);
        BODY.renderIfNotBaked(context);

        if (tile.raisingTimer > -40) {
            float interpolated = tile.prevTESRRasingTimer + (tile.TESRRasingTimer - tile.prevTESRRasingTimer) * f;
            float timer = (interpolated + 42) / 40F;
            float factorDown = (float) Math.max(0, Math.min(1, 1 - Math.pow(timer, 4))) * .5f;
            float factorUp = Math.max(0, Math.min(1, timer * 1.3f - 1.6f)) * .5f;
            glTranslated(0, (timer > 1 ? factorUp : factorDown) - .5, 0);
        }
        ROD.render(context);
    }
}
