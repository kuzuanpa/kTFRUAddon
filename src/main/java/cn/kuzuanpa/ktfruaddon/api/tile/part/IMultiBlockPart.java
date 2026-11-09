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


package cn.kuzuanpa.ktfruaddon.api.tile.part;

import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import gregapi.block.multitileentity.IMultiTileEntity;
import gregapi.code.TagData;
import gregapi.data.CS;
import gregapi.data.LH;
import gregapi.random.IHasWorldAndCoords;
import gregapi.tileentity.base.TileEntityBase01Root;
import gregapi.tileentity.data.ITileEntityProgress;
import gregapi.tileentity.delegate.DelegatorTileEntity;
import gregapi.tileentity.energy.ITileEntityEnergyDataCapacitor;
import gregapi.tileentity.machines.ITileEntityRunningPowerSaving;
import gregapi.tileentity.machines.ITileEntityRunningSuccessfully;
import gregapi.tileentity.machines.ITileEntitySwitchableMode;
import gregapi.tileentity.machines.ITileEntitySwitchableOnOff;
import gregapi.tileentity.multiblocks.ITileEntityMultiBlockController;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import gregapi.util.UT;
import gregapi.util.WD;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;

import java.util.Collection;
import java.util.List;

import static gregapi.data.CS.*;

/**Any part that don't extend Gt's MultiTileEntityMultiBlockPart.
 * You should call writeToNBT() and readTargetPosFromNBT() from Tile to save part infomations,
 * and call notifyTarget() when breakBlock() or onBlockAdded()**/
public interface IMultiBlockPart extends IHasWorldAndCoords, IWailaTile, ITileEntityRunningSuccessfully, ITileEntityRunningPowerSaving, IMultiTileEntity.IMTE_BreakBlock, IMultiTileEntity.IMTE_OnBlockAdded,
        ITileEntitySwitchableOnOff, ITileEntitySwitchableMode, ITileEntityProgress, ITileEntityEnergyDataCapacitor {
    ChunkCoordinates getTargetPos();
    default void notifyTarget(){
        ITileEntityMultiBlockController tTarget = getTarget(false);
        if (tTarget != null) tTarget.onStructureChange();
    }
    default void notifyAround(){
        for(byte tSide : CS.ALL_SIDES_VALID) {
            DelegatorTileEntity<TileEntity> tDelegator = this.getAdjacentTileEntity(tSide);
            if (tDelegator.mTileEntity instanceof MultiTileEntityMultiBlockPart) {
                ITileEntityMultiBlockController tController = ((MultiTileEntityMultiBlockPart)tDelegator.mTileEntity).getTarget(false);
                if (tController != null) {
                    tController.onStructureChange();
                }
            } else if (tDelegator.mTileEntity instanceof ITileEntityMultiBlockController) {
                ((ITileEntityMultiBlockController)tDelegator.mTileEntity).onStructureChange();
            }
        }
    }
    void setTargetPos(ChunkCoordinates pos);

    static void writeToNBT(NBTTagCompound aNBT, ChunkCoordinates targetPos, int design){
        if (design != 0) aNBT.setByte(NBT_DESIGN, (byte)design);
        if (targetPos != null) {
            UT.NBT.setBoolean(aNBT, NBT_TARGET, true);
            UT.NBT.setNumber(aNBT, NBT_TARGET_X, targetPos.posX);
            UT.NBT.setNumber(aNBT, NBT_TARGET_Y, targetPos.posY);
            UT.NBT.setNumber(aNBT, NBT_TARGET_Z, targetPos.posZ);
        }
    }
    static ChunkCoordinates readTargetPosFromNBT(NBTTagCompound aNBT){
        return new ChunkCoordinates(UT.Code.bindInt(aNBT.getLong(NBT_TARGET_X)), UT.Code.bindInt(aNBT.getLong(NBT_TARGET_Y)), UT.Code.bindInt(aNBT.getLong(NBT_TARGET_Z)));
    }
    /**@param aCheckValidity send checkStructure request to target to ensure structure is valid**/
    default ITileEntityMultiBlockController getTarget(boolean aCheckValidity) {
        if (getTargetPos() == null) return null;

        if (getTarget2() == null || getTarget2().isDead()) {
            setTarget(null);
            if (getWorld().blockExists(getTargetPos().posX, getTargetPos().posY, getTargetPos().posZ)) {
                TileEntity tTarget = WD.te(getWorld(), getTargetPos(), true);
                if (tTarget instanceof ITileEntityMultiBlockController && ((ITileEntityMultiBlockController) tTarget).isInsideStructure(getX(), getY(), getZ())) {
                    setTarget((ITileEntityMultiBlockController) tTarget);
                } else {
                    setTarget(null);
                }
            }
        }
        return aCheckValidity && getTarget2() != null && !getTarget2().checkStructure(false) ? null : getTarget2();
    }
    void setTarget(ITileEntityMultiBlockController target);
    default MachineControl machineControl() {return MachineControl.of(this);}

    default void setTarget(ITileEntityMultiBlockController target, int aDesign, int aMode){
        setTarget(target);
        setTargetPos(target == null ? null : target.getCoords());
        setDesign(aDesign);
    }

    void setDesign(int design);
    int getDesign();
    ITileEntityMultiBlockController getTarget2();
    short getMultiTileEntityID();
    short getMultiTileEntityRegistryID();

    @Override default boolean getStateRunningPossible() {return machineControl().isRunningPossible();}
    @Override default boolean getStateRunningPassively() {return machineControl().isRunning();}
    @Override default boolean getStateRunningActively() {return machineControl().isProcessing();}
    @Override default boolean getStateRunningSuccessfully() {return machineControl().isSuccess();}
    @Override default boolean getStateRunningPowerSaving() {return machineControl().isPowerSaving();}

    @Override default boolean getStateOnOff() {return machineControl().getStateOnOff();}
    @Override default boolean setStateOnOff(boolean aOnOff) {return machineControl().setStateOnOff(aOnOff);}
    @Override default byte getStateMode() {return machineControl().getStateMode();}
    @Override default byte setStateMode(byte aMode) {return machineControl().setStateMode(aMode);}

    @Override default long getProgressValue(byte aSide) {return machineControl().getProgressValue(aSide);}
    @Override default long getProgressMax(byte aSide) {return machineControl().getProgressMax(aSide);}

    @Override default long getEnergyStored(TagData aEnergyType, byte aSide) {return machineControl().getEnergyStored(aEnergyType, aSide);}
    @Override default long getEnergyCapacity(TagData aEnergyType, byte aSide) {return machineControl().getEnergyCapacity(aEnergyType, aSide);}
    @Override default boolean isEnergyCapacitorType(TagData aEnergyType, byte aSide) {return machineControl().isEnergyCapacitorType(aEnergyType, aSide);}
    @Override default Collection<TagData> getEnergyCapacitorTypes(byte aSide) {return machineControl().getEnergyCapacitorTypes(aSide);}

    default NBTTagCompound getWailaNBT(TileEntity te, NBTTagCompound aNBT) {
        if (getTargetPos() != null) {
            ITileEntityMultiBlockController tTileEntity = getTarget(F);
            if(!tTileEntity.checkStructure(F))return aNBT;

            UT.NBT.setBoolean(aNBT, "part."+NBT_TARGET, T);
            UT.NBT.setNumber (aNBT, "part."+NBT_TARGET_X, getTargetPos().posX);
            UT.NBT.setNumber (aNBT, "part."+NBT_TARGET_Y, getTargetPos().posY);
            UT.NBT.setNumber (aNBT, "part."+NBT_TARGET_Z, getTargetPos().posZ);

            if(!(tTileEntity instanceof IWailaTile))return aNBT;
            ((IWailaTile)tTileEntity).getWailaNBT((TileEntity) tTileEntity, aNBT);
        }
        return aNBT;
    }

    default List<String> getWailaBody(List<String> currentTip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        NBTTagCompound aNBT = accessor.getNBTData();
        if (aNBT.hasKey("part."+NBT_TARGET)) {setTargetPos(new ChunkCoordinates(UT.Code.bindInt(aNBT.getLong("part."+NBT_TARGET_X)), UT.Code.bindInt(aNBT.getLong("part."+NBT_TARGET_Y)), UT.Code.bindInt(aNBT.getLong("part."+NBT_TARGET_Z))));}
        else setTargetPos(null);
        ITileEntityMultiBlockController tTileEntity = getTarget(F);
        if(tTileEntity instanceof TileEntityBase01Root) currentTip.add(LH.get(LH.FORMED)+ " " + LH.Chat.WHITE + LH.get(((TileEntityBase01Root) tTileEntity).getTileEntityName()));
        if(tTileEntity instanceof IWailaTile) ((IWailaTile)tTileEntity).getWailaBody(currentTip, accessor, config);
        return currentTip;
    }
}
