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
 */

package cn.kuzuanpa.ktfruaddon.compat.waila;

import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cpw.mods.fml.common.event.FMLInterModComms;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import mcp.mobius.waila.api.IWailaDataProvider;
import mcp.mobius.waila.api.IWailaRegistrar;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import java.util.List;

public final class CompatWaila implements IWailaDataProvider {
    private static final CompatWaila INSTANCE = new CompatWaila();

    private CompatWaila() {
    }

    /** Sends the WAILA IMC request. WAILA resolves the callback after all mods have initialized. */
    public static void register() {
        FMLInterModComms.sendMessage("Waila", "register",
                CompatWaila.class.getName() + ".callbackRegister");
    }

    public static void callbackRegister(IWailaRegistrar registrar) {
        registrar.registerStackProvider(INSTANCE, IWailaTile.class);
        registrar.registerHeadProvider(INSTANCE, IWailaTile.class);
        registrar.registerBodyProvider(INSTANCE, IWailaTile.class);
        registrar.registerTailProvider(INSTANCE, IWailaTile.class);
        registrar.registerNBTProvider(INSTANCE, IWailaTile.class);
    }

    @Override
    public ItemStack getWailaStack(IWailaDataAccessor accessor, IWailaConfigHandler config) {
        TileEntity tileEntity = accessor.getTileEntity();
        if (!(tileEntity instanceof IWailaTile)) return null;
        return ((IWailaTile) tileEntity).getWailaStack(accessor, config);
    }

    @Override
    public List<String> getWailaHead(ItemStack itemStack, List<String> currentTip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        TileEntity tileEntity = accessor.getTileEntity();
        if (!(tileEntity instanceof IWailaTile)) return currentTip;
        return ((IWailaTile) tileEntity).getWailaHead(currentTip, accessor, config);
    }

    @Override
    public List<String> getWailaBody(ItemStack itemStack, List<String> currentTip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        TileEntity tileEntity = accessor.getTileEntity();
        if (!(tileEntity instanceof IWailaTile)) return currentTip;
        return ((IWailaTile) tileEntity).getWailaBody(currentTip, accessor, config);
    }

    @Override
    public List<String> getWailaTail(ItemStack itemStack, List<String> currentTip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        TileEntity tileEntity = accessor.getTileEntity();
        if (!(tileEntity instanceof IWailaTile)) return currentTip;
        return ((IWailaTile) tileEntity).getWailaTail(currentTip, accessor, config);
    }

    @Override
    public NBTTagCompound getNBTData(EntityPlayerMP player, TileEntity tileEntity, NBTTagCompound tag, World world, int x, int y, int z) {
        if (tileEntity instanceof IWailaTile) return ((IWailaTile) tileEntity).getWailaNBT(tileEntity, tag);
        return tag;
    }
}
