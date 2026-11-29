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

package cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere;

import cn.kuzuanpa.ktfruaddon.api.recipe.recipeMaps;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.client.gui.ContainerClientDysonSphereMonitor;
import cn.kuzuanpa.ktfruaddon.client.gui.ContainerCommonDysonSphereMonitor;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonMonitorNetwork;
import gregapi.tileentity.machines.MultiTileEntityBasicMachineElectric;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;

import static gregapi.data.CS.NBT_RECIPEMAP;

import java.util.List;

public class dysonSphereMonitor extends MultiTileEntityBasicMachineElectric implements IMachineStatus {
    @Override public String getTileEntityName() {return "ktfru.multitileentity.space.dysonSphere.monitor";}
    @Override public Object getGUIClient2(int aGUIID, EntityPlayer aPlayer) {
        return new ContainerClientDysonSphereMonitor(aPlayer.inventory, this, aGUIID);
    }
    @Override public Object getGUIServer2(int aGUIID, EntityPlayer aPlayer) {
        return new ContainerCommonDysonSphereMonitor(aPlayer.inventory, this, aGUIID);
    }

    @Override public ItemStack[] getDefaultInventory(NBTTagCompound nbt) {
        // Reserve the original slot layout so existing machines can still drop their stored items.
        NBTTagCompound config = (NBTTagCompound) nbt.copy();
        config.setString(NBT_RECIPEMAP, recipeMaps.DysonMonitor.mNameInternal);
        return super.getDefaultInventory(config);
    }

    @Override public int checkRecipe(boolean apply, boolean autoIO) {return DID_NOT_FIND_RECIPE;}

    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        if (!DysonMonitorNetwork.isAvailable()) {
            if (isServerSide()) player.addChatMessage(new ChatComponentTranslation("ktfru.dyson.missing_ar"));
            return true;
        }
        if (isServerSide() && MachineControl.onFishRightClick(this, player)) return true;
        return super.onBlockActivated3(player, side, hitX, hitY, hitZ);
    }


    @Override public void onMagnifyingGlass(List<String> lines) {
        super.onMagnifyingGlass(lines);
        MachineControl.of(this).getStatusReport().renderLines(lines);
    }

}
