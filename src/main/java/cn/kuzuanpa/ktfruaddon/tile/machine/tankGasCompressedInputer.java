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

import cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler;
import cn.kuzuanpa.ktfruaddon.api.tile.ICompressGasTank;
import cn.kuzuanpa.ktfruaddon.api.tile.IMeterDetectable;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.IMachineMeter;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControlComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineMeterComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import gregapi.code.TagData;
import gregapi.data.FL;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.fluid.FluidTankGT;
import gregapi.old.Textures;
import gregapi.render.BlockTextureDefault;
import gregapi.render.BlockTextureMulti;
import gregapi.render.IIconContainer;
import gregapi.render.ITexture;
import gregapi.tileentity.base.TileEntityBase09FacingSingle;
import gregapi.tileentity.delegate.DelegatorTileEntity;
import gregapi.tileentity.energy.ITileEntityEnergy;
import gregapi.tileentity.machines.ITileEntitySwitchableOnOff;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidHandler;
import net.minecraftforge.fluids.IFluidTank;

import java.util.Collection;
import java.util.List;

import static gregapi.data.CS.*;

public class tankGasCompressedInputer extends TileEntityBase09FacingSingle implements ITileEntityEnergy,IFluidHandler, IMachineStatus, IWailaTile, ITileEntitySwitchableOnOff, IMachineMeter {
    public static TagData mEnergyTypeAccepted = TD.Energy.KU;
    public long mInput=0,mInputMin=0,mInputMax=0;
    public boolean hasEnergyInput = false;
    public byte mState = 0, mStateOld = 0;
    FluidTankGT mTank = new FluidTankGT(64000);
    public static IIconContainer mTexturesMaterial = null, mOverlayBack = null, mOverlayFrontInactive = null,mOverlayFrontRunning = null, mOverlayFrontActive = null;

    static {
        mTexturesMaterial     = new Textures.BlockIcons.CustomIcon("machines/tankgascompressedinputer/material");
        mOverlayBack          = new Textures.BlockIcons.CustomIcon("machines/tankgascompressedinputer/back");
        mOverlayFrontInactive = new Textures.BlockIcons.CustomIcon("machines/tankgascompressedinputer/front");
        mOverlayFrontRunning  = new Textures.BlockIcons.CustomIcon("machines/tankgascompressedinputer/front_running");
        mOverlayFrontActive   = new Textures.BlockIcons.CustomIcon("machines/tankgascompressedinputer/front_active");
    }
    @Override
    public void readFromNBT2(NBTTagCompound aNBT) {
        control.readFromNBT(aNBT);
        super.readFromNBT2(aNBT);

        if (aNBT.hasKey(NBT_INPUT)) {mInput = aNBT.getLong(NBT_INPUT); mInputMin = mInput / 2; mInputMax = mInput * 2;}
        if (aNBT.hasKey(NBT_INPUT_MIN)) {mInputMin = aNBT.getLong(NBT_INPUT_MIN);}
        if (aNBT.hasKey(NBT_INPUT_MAX)) {mInputMax = aNBT.getLong(NBT_INPUT_MAX);}
        if (aNBT.hasKey(NBT_TANK_CAPACITY)) {mTank.setCapacity(aNBT.getLong(NBT_TANK_CAPACITY));}

    }

    @Override
    public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
        LH.addEnergyToolTips(this, aList, mEnergyTypeAccepted, null, null, null);
        aList.add(LH.Chat.CYAN    + LH.get(I18nHandler.TANK_GAS_COMPRESSED_INPUTER_0));
        aList.add(LH.Chat.CYAN    + LH.get(I18nHandler.TANK_GAS_COMPRESSED_INPUTER_1));
        aList.add(LH.Chat.DGRAY    + LH.get(LH.TOOL_TO_DETAIL_MAGNIFYINGGLASS));
    }

    @Override
    public void onTick2(long aTimer, boolean aIsServerSide) {
        if(hasEnergyInput)hasEnergyInput=false;
        else if (aIsServerSide)mState = (byte) (mTank.isEmpty()?0:1);
    }

    @Override
    public boolean onTickCheck(long aTimer) {
        if(mStateOld != mState){
            mStateOld=mState;
            return true;
        }
        return false;
    }

    public void doOutputFluids(int inputSpeed) {
        DelegatorTileEntity<IFluidHandler> aTo = getAdjacentTank(OPOS[mFacing]);
        if (aTo == null||mTank.getFluid()==null)return;
        hasEnergyInput=true;
        ICompressGasTank target = null;
        if (aTo.mTileEntity instanceof ICompressGasTank) target= (ICompressGasTank) aTo.mTileEntity;
        if ((aTo.mTileEntity instanceof MultiTileEntityMultiBlockPart)&& ((MultiTileEntityMultiBlockPart)aTo.mTileEntity).getTarget(F) instanceof ICompressGasTank) target=(ICompressGasTank)((MultiTileEntityMultiBlockPart)aTo.mTileEntity).getTarget(F);
        if (target==null) return;
        FluidStack fluidStack = mTank.getFluid().copy();
        fluidStack.amount=Math.min(fluidStack.amount, inputSpeed);
        long used = (target.fillCompressedGas(fluidStack));
        if (used <= 0) return;
        mState = 2;
        mTank.remove(used);
        updateInventory();
    }

    @Override
    public boolean onBlockActivated3(EntityPlayer aPlayer, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, aPlayer)) return true;
        return false;
    }

    @Override
    public IFluidTank getFluidTankFillable2(byte aSide, FluidStack aFluidToFill) {
        if (!FL.gas(aFluidToFill)) return null;
        if (mTank.isEmpty() || mTank.contains(aFluidToFill)) return mTank;
        return null;
    }
    public IFluidTank[] getFluidTanks2(byte aSide) {
        return mTank.AS_ARRAY;
    }
    protected long doInjectUnmetered(TagData aEnergyType, byte aSide, long aSize, long aAmount, boolean aDoInject) {
        if (!getStateOnOff()) return 0;
        aSize = Math.abs(aSize);
        if (aSize > getEnergySizeInputMax(aEnergyType, aSide)) {
            if (aDoInject) overcharge(aSize, aEnergyType);
            return aAmount;
        }
        if (aEnergyType == mEnergyTypeAccepted) {
            long tInput = Math.min(mInputMax, aSize * aAmount), tConsumed = Math.min(aAmount, (tInput/aSize) + (tInput%aSize!=0?1:0));
            if (aDoInject) doOutputFluids((int) (tConsumed * aSize * 10));
            return tConsumed;
        }
        return 0;
    }

    @Override public ITexture getTexture2(Block aBlock, int aRenderPass, byte aSide, boolean[] aShouldSideBeRendered) {
        return aShouldSideBeRendered[aSide] ? BlockTextureMulti.get(BlockTextureDefault.get(mTexturesMaterial, mRGBa),BlockTextureDefault.get(aSide == OPOS[mFacing]? mOverlayBack : aSide == mFacing ? mState==2? mOverlayFrontActive : mState ==1? mOverlayFrontRunning : mOverlayFrontInactive: null)) : null;
    }

    @Override
    public byte getVisualData() {
        return mState;
    }

    @Override
    public void setVisualData(byte aData) {
        mState = aData;
    }

    @Override
    public byte getDefaultSide() {
        return SIDE_FRONT;
    }

    @Override public boolean isEnergyType                   (TagData aEnergyType, byte aSide, boolean aEmitting) {return  aEnergyType == mEnergyTypeAccepted;}
    @Override public long getEnergySizeInputMin             (TagData aEnergyType, byte aSide) {return mInputMin;}
    @Override public long getEnergySizeInputRecommended     (TagData aEnergyType, byte aSide) {return mInput;}
    @Override public long getEnergySizeInputMax             (TagData aEnergyType, byte aSide) {return mInputMax;}

    @Override public Collection<TagData> getEnergyTypes(byte aSide) {return mEnergyTypeAccepted.AS_LIST;}

    @Override public String getTileEntityName() {return "ktfru.multitileentity.machine.compressedgasinputer";}

    @Override
    public boolean canDrop(int aSlot) {
        return false;
    }

    @Override public long onToolClick2(String aTool, long aRemainingDurability, long aQuality, Entity aPlayer, List<String> aChatReturn, IInventory aPlayerInventory, boolean aSneaking, ItemStack aStack, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && MachineControl.of(this).handleMeterTool(aTool, aChatReturn)) return 1;
        if (isServerSide() && gregapi.data.CS.TOOL_magnifyingglass.equals(aTool) && aChatReturn != null) {
            MachineControl.of(this).getStatusReport().renderLines(aChatReturn);
            return 1;
        }
        return super.onToolClick2(aTool, aRemainingDurability, aQuality, aPlayer, aChatReturn, aPlayerInventory, aSneaking, aStack, aSide, aHitX, aHitY, aHitZ);
    }


    public final MachineControlComponent control = new MachineControlComponent(this, this::updateClientData);
    @Override public boolean getStateOnOff() {return control.getStateOnOff();}
    @Override public boolean setStateOnOff(boolean on) {control.setStateOnOff(on); markDirty(); return getStateOnOff();}


    @Override public void writeToNBT2(NBTTagCompound aNBT) {
        super.writeToNBT2(aNBT);
        control.writeToNBT(aNBT);
    }


    @Override public boolean isRunningPossible() {return mTank.has();}
    @Override public boolean isRunning() {return getStateOnOff() && (mState == 2);}


    @Override public List<IWailaInfoProvider> getWailaInfos(List<IWailaInfoProvider> current) {
        current.add(new InfoTank("", "", mTank));
        return current;
    }


    protected final MachineMeterComponent meter = new MachineMeterComponent(this);
    @Override public IMeterDetectable.MeterData[] getMeterReceived() {return meter.getMeterReceived();}
    @Override public IMeterDetectable.MeterData[] getMeterEmitted() {return meter.getMeterEmitted();}


    @Override public long doInject(TagData type, byte side, long size, long amount, boolean inject) {
        long accepted = doInjectUnmetered(type, side, size, amount, inject);
        if (inject) meter.received(type, size, accepted);
        return accepted;
    }

}
