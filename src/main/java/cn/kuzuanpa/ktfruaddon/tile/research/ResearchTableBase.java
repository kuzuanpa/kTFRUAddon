/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * kTFRUAddon is Open Source and distributed under the
 * AGPLv3 License: https://www.gnu.org/licenses/agpl-3.0.txt
 */

package cn.kuzuanpa.ktfruaddon.tile.research;

import cn.kuzuanpa.ktfruaddon.api.research.ResearchProject;
import cn.kuzuanpa.ktfruaddon.api.research.task.IResearchTask;
import cn.kuzuanpa.ktfruaddon.api.tile.IResearchTable;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControlComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.part.IMultiBlockPart;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import gregapi.data.CS;
import gregapi.tileentity.base.TileEntityBase09FacingSingle;
import gregapi.tileentity.machines.ITileEntitySwitchableOnOff;
import gregapi.tileentity.multiblocks.ITileEntityMultiBlockController;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import gregapi.util.WD;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public abstract class ResearchTableBase extends TileEntityBase09FacingSingle implements IResearchTable, IMachineStatus, IWailaTile, ITileEntitySwitchableOnOff {
    protected @Nullable ChunkCoordinates monitorCoord;
    protected @Nullable ResearchTreeMonitor monitor;
    protected long lastUsedTime = 0;
    @Override
    public boolean onBlockActivated3(EntityPlayer aPlayer, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, aPlayer)) return true;
        if (isServerSide()) {
            openGUI(aPlayer, aSide);
            return true;
        }
        return false;
    }
    @Override
    public boolean[] getValidSides() {
        return CS.SIDES_HORIZONTAL;
    }
    @Override
    public byte getDefaultSide() {
        return CS.SIDE_FRONT;
    }

    @Override
    public boolean allowInteraction(Entity aEntity) {
        if ((getTimer() - lastUsedTime) > 10 && aEntity != null) {
            mOwner = aEntity.getUniqueID();
        }
        lastUsedTime = getTimer();
        return super.allowInteraction(aEntity);
    }

    @Override
    public boolean canDrop(int aSlot) {
        return true;
    }

    @Override
    public void onTick2(long aTimer, boolean aIsServerSide) {
        super.onTick2(aTimer, aIsServerSide);
        updateMonitor();
    }

    @Override
    public @Nullable ResearchTreeMonitor getMonitor() {
        return monitor;
    }

    public void updateMonitor(){
        if(monitor != null && !monitor.isInvalid())return;
        monitor = null;
        monitorCoord = new ChunkCoordinates(xCoord+1,yCoord,zCoord);
        if(checkMonitorByCoord())return;
        monitorCoord = new ChunkCoordinates(xCoord-1,yCoord,zCoord);
        if(checkMonitorByCoord())return;
        monitorCoord = new ChunkCoordinates(xCoord,yCoord,zCoord+1);
        if(checkMonitorByCoord())return;
        monitorCoord = new ChunkCoordinates(xCoord,yCoord,zCoord-1);
        if(checkMonitorByCoord())return;
        monitorCoord = null;
    }

    public boolean checkMonitorByCoord(){
        if(monitorCoord == null)return false;
        TileEntity tile = WD.te(getWorldObj(),monitorCoord, false);
        if(tile instanceof IResearchTable) monitor = ((IResearchTable) tile).getMonitor();
        else if(tile instanceof MultiTileEntityMultiBlockPart){
            ITileEntityMultiBlockController multi = ((MultiTileEntityMultiBlockPart) tile).getTarget(true);
            if(multi instanceof IResearchTable)monitor = ((IResearchTable) multi).getMonitor();
        }
        else if(tile instanceof IMultiBlockPart){
            ITileEntityMultiBlockController multi = ((IMultiBlockPart) tile).getTarget(true);
            if(multi instanceof IResearchTable)monitor = ((IResearchTable) multi).getMonitor();
        }
        else monitor = null;
        return monitor != null;
    }

    public long tryPromoteCurrentProjectProgress(Class<? extends IResearchTask> taskType, @Nullable Object consume, boolean dryRun){
        if (!getStateOnOff()) return 0;
        if (!cn.kuzuanpa.ktfruaddon.space.dyson.DysonResearch.permitsResearch(getCurrentProject(), worldObj, xCoord, yCoord, zCoord)) return 0;
        long promoted = getCurrentProject() == null?0: getCurrentProject().tryPromoteResearchProgress(taskType,consume, dryRun);
        if (!dryRun && promoted > 0) lastResearchWorkTick = getTimer();
        return promoted;
    }

    public @Nullable ResearchProject getCurrentProject(){
        if(monitorCoord == null || monitor == null || monitor.isInvalid())return null;
        return monitor.theTree.getCurrentProject();
    }


    @Override public long onToolClick2(String aTool, long aRemainingDurability, long aQuality, Entity aPlayer, List<String> aChatReturn, IInventory aPlayerInventory, boolean aSneaking, ItemStack aStack, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && gregapi.data.CS.TOOL_magnifyingglass.equals(aTool) && aChatReturn != null) {
            MachineControl.of(this).getStatusReport().renderLines(aChatReturn);
            return 1;
        }
        return super.onToolClick2(aTool, aRemainingDurability, aQuality, aPlayer, aChatReturn, aPlayerInventory, aSneaking, aStack, aSide, aHitX, aHitY, aHitZ);
    }


    public final MachineControlComponent control = new MachineControlComponent(this, this::updateClientData);
    @Override public boolean getStateOnOff() {return control.getStateOnOff();}
    @Override public boolean setStateOnOff(boolean on) {control.setStateOnOff(on); markDirty(); return getStateOnOff();}


    @Override public void readFromNBT2(NBTTagCompound aNBT) {
        super.readFromNBT2(aNBT);
        control.readFromNBT(aNBT);
    }


    @Override public void writeToNBT2(NBTTagCompound aNBT) {
        super.writeToNBT2(aNBT);
        control.writeToNBT(aNBT);
    }


    protected long lastResearchWorkTick = Long.MIN_VALUE;
    @Override public boolean isRunningPossible() {return getCurrentProject() != null;}
    @Override public boolean isRunning() {return getStateOnOff() && lastResearchWorkTick == getTimer();}
    @Override public boolean isSuccess() {return isRunning();}

}
