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


package cn.kuzuanpa.ktfruaddon.tile.machine;

import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import gregapi.tileentity.machines.MultiTileEntityBasicMachine;
import net.minecraft.entity.player.EntityPlayer;

import java.util.List;

public class LightMixer extends MultiTileEntityBasicMachine implements IMachineStatus {
    public int checkRecipe(boolean aApplyRecipe, boolean aUseAutoIO) {
        if(!(worldObj.getBlockLightValue(xCoord,yCoord+1,zCoord)>=14))return DID_NOT_FIND_RECIPE;
        return super.checkRecipe(aApplyRecipe,aUseAutoIO);
    }
        @Override public String getTileEntityName() {return "ktfru.multitileentity.machine.lightmixer";}

    @Override public void onMagnifyingGlass(List<String> aChatReturn) {
        super.onMagnifyingGlass(aChatReturn);
        MachineControl.of(this).getStatusReport().renderLines(aChatReturn);
    }


    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, player)) return true;
        return super.onBlockActivated3(player, side, hitX, hitY, hitZ);
    }

}
