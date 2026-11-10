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

import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.client.gui.ContainerClientDysonSphereMonitor;
import cn.kuzuanpa.ktfruaddon.client.gui.ContainerCommonDysonSphereMonitor;
import gregapi.tileentity.machines.MultiTileEntityBasicMachineElectric;
import net.minecraft.entity.player.EntityPlayer;

import java.util.List;

public class dysonSphereMonitor extends MultiTileEntityBasicMachineElectric implements IMachineStatus {
    @Override public String getTileEntityName() {return "ktfru.multitileentity.space.dysonSphere.monitor";}
    @Override public Object getGUIClient2(int aGUIID, EntityPlayer aPlayer) {
        return new ContainerClientDysonSphereMonitor(aPlayer.inventory, this, mRecipes, aGUIID, mGUITexture);
    }
    @Override public Object getGUIServer2(int aGUIID, EntityPlayer aPlayer) {
        return new ContainerCommonDysonSphereMonitor(aPlayer.inventory, this, aGUIID);
    }

    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, player)) return true;
        return super.onBlockActivated3(player, side, hitX, hitY, hitZ);
    }


    @Override public void onMagnifyingGlass(List<String> lines) {
        super.onMagnifyingGlass(lines);
        MachineControl.of(this).getStatusReport().renderLines(lines);
    }

}
