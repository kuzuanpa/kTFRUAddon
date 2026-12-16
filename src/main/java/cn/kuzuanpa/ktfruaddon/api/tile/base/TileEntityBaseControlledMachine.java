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


package cn.kuzuanpa.ktfruaddon.api.tile.base;

import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.part.IConditionParts;
import cn.kuzuanpa.ktfruaddon.api.tile.part.IMultiBlockPart;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import gregapi.tileentity.multiblocks.TileEntityBase10MultiBlockMachine;
import gregapi.util.WD;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;

import java.util.ArrayList;
import java.util.List;

public abstract class TileEntityBaseControlledMachine extends TileEntityBase10MultiBlockMachine implements IMachineStatus, IWailaTile {
    public List<ChunkCoordinates> ConditionPartsPos = new ArrayList<>();

    public void addInputSubSource(ChunkCoordinates p){
        this.ConditionPartsPos.add(p);
    }

    private IConditionParts getConditionPart(ChunkCoordinates aPos) {
        TileEntity tPart = WD.te(getWorld(), aPos, false);
        if (tPart instanceof IMultiBlockPart && ((IMultiBlockPart) tPart).getTarget(false) != this) return null;
        return tPart instanceof IConditionParts ? (IConditionParts) tPart : null;
    }

    public boolean isControllerAllValid() {
        for (ChunkCoordinates tPos : ConditionPartsPos) {
            IConditionParts tPart = getConditionPart(tPos);
            if (tPart == null || !tPart.canMachineRun()) return false;
        }
        return true;
    }

    @Override
    public void doWork(long aTimer) {
        if (!checkStructure(false) || !getStateOnOff() || !isControllerAllValid()) {
            // Keep GT's idle recipe probe alive so an automatic switch can restart the machine.
            if (mStructureOkay && mMaxProgress <= 0 && (mRunning || mIgnited > 0 || mInventoryChanged || aTimer % 1200 == 5)) {
                checkRecipe(false, true);
            }
            mActive = mRunning = mSuccessful = false;
            if (mIgnited > 0) mIgnited--;
            return;
        }
        super.doWork(aTimer);
    }

    @Override
    public boolean doActive(long aTimer, long aEnergy) {
        if (!super.doActive(aTimer, aEnergy)) return false;
        for (ChunkCoordinates tPos : ConditionPartsPos) {
            IConditionParts tPart = getConditionPart(tPos);
            if (tPart != null) tPart.onMachineWork();
        }
        return true;
    }

    @Override public void onMagnifyingGlass(List<String> aChatReturn) {
        super.onMagnifyingGlass(aChatReturn);
        MachineControl.of(this).getStatusReport().renderLines(aChatReturn);
    }


    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, player)) return true;
        return super.onBlockActivated3(player, side, hitX, hitY, hitZ);
    }

}

