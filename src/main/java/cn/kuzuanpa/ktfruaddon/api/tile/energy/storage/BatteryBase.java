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


package cn.kuzuanpa.ktfruaddon.api.tile.energy.storage;

import cn.kuzuanpa.ktfruaddon.api.tile.IMeterDetectable;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import gregapi.code.ArrayListNoNulls;
import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.gui.ContainerClientDefault;
import gregapi.gui.ContainerCommonDefault;
import gregapi.tileentity.base.TileEntityBase09FacingSingle;
import gregapi.tileentity.data.ITileEntityProgress;
import gregapi.tileentity.energy.ITileEntityEnergy;
import gregapi.tileentity.energy.ITileEntityEnergyDataCapacitor;
import gregapi.tileentity.machines.ITileEntityRunningActively;
import gregapi.tileentity.machines.ITileEntitySwitchableMode;
import gregapi.tileentity.machines.ITileEntitySwitchableOnOff;
import gregapi.util.UT;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static cn.kuzuanpa.ktfruaddon.api.tile.util.kTileNBT.LOSS_PERCENT;
import static cn.kuzuanpa.ktfruaddon.api.tile.util.kTileNBT.MAX_AMPERE;
import static gregapi.data.CS.*;

public abstract class BatteryBase extends TileEntityBase09FacingSingle implements ITileEntityEnergy, ITileEntityEnergyDataCapacitor, ITileEntityRunningActively, ITileEntitySwitchableOnOff, ITileEntitySwitchableMode, ITileEntityProgress, IMeterDetectable, IMachineStatus, IWailaTile {
    public long mEnergyStored=0, mCapacity=0, mMaxAmpere=1, mInputMin, mInputMax, mOutput,mOutputAmpereLast=0;
    public float mLossPercent =0;
    public byte mMode = 0;
    public boolean mActive=false, mForceStopped=false;
    public ArrayList<MeterData> receivedEnergy=new ArrayList<>(),receivedEnergyLast = new ArrayList<>();

    public TagData mEnergyType = TD.Energy.QU;
    public TagData mEnergyTypeOut = TD.Energy.QU;

    @Override
    public void readFromNBT2(NBTTagCompound aNBT) {
        if (aNBT.hasKey(NBT_STOPPED)) mForceStopped = aNBT.getBoolean(NBT_STOPPED);
        if (aNBT.hasKey(NBT_MODE)) mMode = aNBT.getByte(NBT_MODE);
        super.readFromNBT2(aNBT);
        if (aNBT.hasKey(MAX_AMPERE)) mMaxAmpere = aNBT.getLong(MAX_AMPERE);
        if (aNBT.hasKey(LOSS_PERCENT)) mLossPercent = aNBT.getFloat(LOSS_PERCENT);
        if (aNBT.hasKey(NBT_OUTPUT)) mOutput = aNBT.getLong(NBT_OUTPUT);
        if (aNBT.hasKey(NBT_INPUT_MIN)) mInputMin = aNBT.getLong(NBT_INPUT_MIN);
        if (aNBT.hasKey(NBT_INPUT_MAX)) mInputMax = aNBT.getLong(NBT_INPUT_MAX);

        if (aNBT.hasKey(NBT_CAPACITY)) mCapacity = aNBT.getLong(NBT_CAPACITY);
        if (aNBT.hasKey(NBT_ENERGY)) mEnergyStored = aNBT.getLong(NBT_ENERGY);
    }

    public void writeToNBT2(NBTTagCompound aNBT) {
        aNBT.setBoolean(NBT_STOPPED, mForceStopped);
        aNBT.setByte(NBT_MODE, mMode);
        super.writeToNBT2(aNBT);
        UT.NBT.setNumber(aNBT, NBT_CAPACITY, mCapacity);
        UT.NBT.setNumber(aNBT, NBT_ENERGY, mEnergyStored);
    }

    @Override
    public long onToolClick2(String aTool, long aRemainingDurability, long aQuality, Entity aPlayer, List<String> aChatReturn, IInventory aPlayerInventory, boolean aSneaking, ItemStack aStack, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && gregapi.data.CS.TOOL_magnifyingglass.equals(aTool) && aChatReturn != null) MachineControl.of(this).getStatusReport().renderLines(aChatReturn);
        if (aTool.equals(TOOL_unimeter) && isServerSide() && aChatReturn!=null) {
            aChatReturn.add(LH.Chat.CYAN + LH.get(LH.ENERGY_CONTAINED)+ ": "  + LH.Chat.WHITE + mEnergyStored + " / " + mCapacity + " EU");
            IMeterDetectable.sendReceiveEmitMessage(receivedEnergyLast,mEnergyTypeOut,mOutput,mOutputAmpereLast,aChatReturn);
            return 1;
        }
        if(aTool.equals(TOOL_magnifyingglass)&& isServerSide() && aChatReturn!=null){
            aChatReturn.add(LH.Chat.CYAN + LH.get(LH.ENERGY_CONTAINED)+ ": "  + LH.Chat.WHITE + mEnergyStored + " / " + mCapacity + " EU");
            return 1;
        }
        return super.onToolClick2(aTool, aRemainingDurability, aQuality, aPlayer, aChatReturn, aPlayerInventory, aSneaking, aStack, aSide, aHitX, aHitY, aHitZ);
    }
    @Override
    public void onTick2(long aTimer, boolean aIsServerSide) {
        if (!aIsServerSide) return;
        mActive = (mEnergyStored > mOutput);

        mOutputAmpereLast=0;
        receivedEnergyLast = receivedEnergy;
        receivedEnergy = new ArrayList<>();

        if (mTimer % 600 == 5) doDefaultStructuralChecks();

        if (!mActive) return;

        if (!mForceStopped) doOutputEnergy();
        if (mTimer % 200 == 5) mEnergyStored=(long)Math.floor(mEnergyStored*(1.0D-(mLossPercent /100D)));
    }

    protected void doOutputEnergy(){
        long amount = (long) Math.ceil(mMaxAmpere*mEnergyStored*1F/mCapacity)+ (mEnergyStored==mCapacity?0:1);
        long outputAmpere = (mMode == 0 ? amount : Math.min(mMode, amount));
        if (outputAmpere > 0) {
            long tAmountUsed = ITileEntityEnergy.Util.emitEnergyToNetwork(mEnergyTypeOut, mOutput, outputAmpere, this);
            mOutputAmpereLast = tAmountUsed;
            mEnergyStored -= mOutput * tAmountUsed;
        }else mOutputAmpereLast=0;
    }

    @Override
    public long doInject(TagData aEnergyType, byte aSide, long aSize, long aAmount, boolean aDoInject) {
        if(mCapacity==0)return 0;
        aSize = Math.abs(aSize);
        if (aSize > getEnergySizeInputMax(aEnergyType, aSide)) {
            if (aDoInject) overcharge(aSize, aEnergyType);
            return aAmount;
        }
        long canReceiveAmount = Math.min( (long) Math.ceil((mCapacity-mEnergyStored)*1F/aSize) , mMaxAmpere);
        long receiveAmount = Math.min(canReceiveAmount,aAmount);
        if (aDoInject) {
            mEnergyStored += receiveAmount * aSize;
            this.receivedEnergy.add(new MeterData(aEnergyType, aSize, receiveAmount));
            if(mEnergyStored>mCapacity){
                mEnergyStored=mCapacity;
            }
        }
        return receiveAmount;
    }

    @Override
    public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
        super.addToolTips(aList, aStack, aF3_H);
        addEnergyToolTips(aList, aStack, aF3_H);
    }

    public void addEnergyToolTips(List<String> aList, ItemStack aStack, boolean aF3_H){
        aList.add(LH.Chat.GREEN + LH.get(LH.ENERGY_INPUT)  + ": " + LH.Chat.WHITE + mInputMin  + " - " +mInputMax  + mEnergyType.getLocalisedChatNameShort() + LH.Chat.WHITE + "/A * max " + LH.Chat.CYAN + mMaxAmpere + "A/t");
        aList.add(LH.Chat.RED   + LH.get(LH.ENERGY_OUTPUT) + ": " + LH.Chat.WHITE + mOutput + mEnergyType.getLocalisedChatNameShort() + LH.Chat.WHITE + "/A * max " + LH.Chat.CYAN + mMaxAmpere + "A/t");
    }

    @Override public Object getGUIClient2(int aGUIID, EntityPlayer aPlayer) {return new ContainerClientDefault(aPlayer.inventory, this, aGUIID);}
    @Override public Object getGUIServer2(int aGUIID, EntityPlayer aPlayer) {return new ContainerCommonDefault(aPlayer.inventory, this, aGUIID);}

    @Override public int[] getAccessibleSlotsFromSide2(byte aSide) {return UT.Code.getAscendingArray(invsize());}

    @Override public boolean isEnergyType                   (TagData aEnergyType, byte aSide, boolean aEmitting) {return aEnergyType == (aEmitting ? mEnergyTypeOut : mEnergyType);}
    @Override public boolean isEnergyCapacitorType          (TagData aEnergyType, byte aSide) {return aEnergyType == mEnergyType;}
    @Override public boolean isEnergyAcceptingFrom          (TagData aEnergyType, byte aSide, boolean aTheoretical) {return                                      (SIDES_INVALID[aSide] || isInput (aSide)) && super.isEnergyAcceptingFrom(aEnergyType, aSide, aTheoretical);}
    @Override public boolean isEnergyEmittingTo             (TagData aEnergyType, byte aSide, boolean aTheoretical) {return (aTheoretical || !mForceStopped) &&  (SIDES_INVALID[aSide] || isOutput(aSide)) && super.isEnergyEmittingTo   (aEnergyType, aSide, aTheoretical);}

    @Override public long getEnergySizeOutputMin            (TagData aEnergyType, byte aSide) {return mOutput;}
    @Override public long getEnergySizeOutputRecommended    (TagData aEnergyType, byte aSide) {return mOutput;}
    @Override public long getEnergySizeOutputMax            (TagData aEnergyType, byte aSide) {return mOutput;}
    @Override public long getEnergySizeInputMin(TagData aEnergyType, byte aSide) {return mInputMin;}
    @Override public long getEnergySizeInputRecommended     (TagData aEnergyType, byte aSide) {return (mInputMin+mInputMax)/2;}
    @Override public long getEnergySizeInputMax(TagData aEnergyType, byte aSide) {return mInputMax;}

    @Override public long getEnergyStored                   (TagData aEnergyType, byte aSide) {return mEnergyStored;}
    @Override public long getEnergyCapacity                 (TagData aEnergyType, byte aSide) {return mCapacity;}
    @Override public Collection<TagData> getEnergyTypes(byte aSide) {return new ArrayListNoNulls<>(F, mEnergyType, mEnergyTypeOut);}
    @Override public Collection<TagData> getEnergyCapacitorTypes(byte aSide) {return mEnergyType.AS_LIST;}

    @Override public long getProgressValue(byte aSide) {return mEnergyStored;}
    @Override public long getProgressMax(byte aSide) {return mCapacity;}

    @Override public int getInventoryStackLimit() {return 1;}
    @Override public int getMinimumInventorySize() {return 1;}
    @Override public boolean canDrop(int aInventorySlot) {return T;}

    @Override public boolean getStateRunningPossible() {return getStateOnOff() && (mEnergyStored > mOutput);}
    @Override public boolean getStateRunningPassively() {return getStateOnOff() && (mActive);}
    @Override public boolean getStateRunningActively() {return getStateOnOff() && (mActive);}
    @Override public boolean setStateOnOff(boolean aOnOff) {mForceStopped = !aOnOff; return !mForceStopped;}
    @Override public boolean getStateOnOff() {return !mForceStopped;}

    @Override public byte setStateMode(byte aMode) {mMode = aMode; return mMode;}
    @Override public byte getStateMode() {return mMode;}

    public boolean isInput (byte aSide) {return aSide != mFacing;}
    public boolean isOutput(byte aSide) {return aSide == mFacing;}

    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, player)) return true;
        return super.onBlockActivated3(player, side, hitX, hitY, hitZ);
    }

}
