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
import cn.kuzuanpa.ktfruaddon.tile.multiblock.miner.AsteroidMiner;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

import static net.minecraftforge.common.util.ForgeDirection.VALID_DIRECTIONS;

public class TESRAsteroidMiner extends WorldLitTESR {
    WorldLitModel model = new WorldLitModel(new ResourceLocation("ktfruaddon:models/mining_rocket.obj"));
    ResourceLocation texture = new ResourceLocation("ktfruaddon:models/mining_rocket.png");

    @Override
    protected void renderTileEntity(TileEntity til, double x, double y, double z, float f, WorldRenderContext context) {
        if (! (til instanceof AsteroidMiner )) return;
        AsteroidMiner tile = (AsteroidMiner)til;
        if(!tile.mStructureOkay || (!tile.isSlotRocket && tile.clientRocketSendTimer == 0) || tile.clientRocketSendTimer > AsteroidMiner.CLIENT_FLIGHT_TICKS)return;
        GL11.glPushMatrix();

        GL11.glTranslatef((float) utils.getXOffset(tile.mFacing,0.5D,4D),1.9F,(float)utils.getZOffset(tile.mFacing,0.5D,4D));
        GL11.glTranslated(x, y, z );

        float rocketFlyHeight = tile.getClientRocketHeight(f);
        GL11.glTranslatef(0.5f, rocketFlyHeight, 0.5f);

        ForgeDirection front = VALID_DIRECTIONS[tile.mFacing];
        GL11.glRotatef((front.offsetX == 1 ? 180 : 0) + front.offsetZ*90f, 0, 1, 0);
        GL11.glRotatef(-90,0,1,0);

        bindTexture(texture);
        model.renderPart(context, "main");
        model.renderPart(context, "head");
        if(tile.clientRocketSendTimer >= 0){ model.renderPart(context, "left"); model.renderPart(context, "right"); model.renderPart(context, "norse"); }

        GL11.glColor4f(1,1,1,1);

        GL11.glPopMatrix();
    }
}
