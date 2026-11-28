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

package cn.kuzuanpa.ktfruaddon.tile.multiblock.miner;

import cn.kuzuanpa.ktfruaddon.api.fluid.flList;
import cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.IMeterDetectable;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.IMachineMeter;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControlComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineMeterComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.ChangeablePartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import cn.kuzuanpa.ktfruaddon.api.tile.util.utils;
import gregapi.code.TagData;
import gregapi.data.FL;
import gregapi.data.LH;
import gregapi.fluid.FluidTankGT;
import gregapi.tileentity.energy.ITileEntityEnergy;
import gregapi.tileentity.energy.ITileEntityEnergyDataCapacitor;
import gregapi.tileentity.machines.ITileEntitySwitchableOnOff;
import gregapi.tileentity.multiblocks.*;
import gregapi.util.WD;
import gregtech.tileentity.misc.MultiTileEntityFluidSpring;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChunkCoordinates;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidHandler;
import net.minecraftforge.fluids.IFluidTank;
import zmaster587.libVulpes.items.ItemProjector;

import java.util.Collection;
import java.util.List;

import static gregapi.data.CS.*;

public class OilMiner extends TileEntityBase10MultiBlockBase implements IMultiBlockFluidHandler, IMultiBlockInventory, IMultiBlockEnergy, ITileEntityEnergy, IFluidHandler, ChangeablePartPredicate.IChangeablePartSupplier, IMachineStatus, IWailaTile, ITileEntitySwitchableOnOff, ITileEntityEnergyDataCapacitor, IMultiBlockEnergyDataCapacitor, IMachineMeter {
    public short wallID=-1;
    public FluidTankGT mTank = new FluidTankGT(32000);
    public FluidTankGT mTankInput = new FluidTankGT(32000);

    @Override
    public void readFromNBT2(NBTTagCompound aNBT) {
        control.readFromNBT(aNBT);
        super.readFromNBT2(aNBT);
        if(aNBT.hasKey(NBT_DESIGN))wallID=aNBT.getShort(NBT_DESIGN);
        if(aNBT.hasKey(NBT_INPUT_MAX))mInputMax=aNBT.getLong(NBT_INPUT_MAX);
        if(aNBT.hasKey(NBT_INPUT    ))mInput   =aNBT.getLong(NBT_INPUT);
        if(aNBT.hasKey(NBT_INPUT_MIN))mInputMin=aNBT.getLong(NBT_INPUT_MIN);
        if(aNBT.hasKey(NBT_ENERGY))   mEnergy  =aNBT.getLong(NBT_ENERGY);
        if(aNBT.hasKey(NBT_ENERGY_ACCEPTED)) mEnergyTypeAccepted = TagData.createTagData(aNBT.getString(NBT_ENERGY_ACCEPTED));
        mTank.readFromNBT(aNBT, NBT_TANK);
        mTankInput.readFromNBT(aNBT, NBT_TANK+".1");
    }

    @Override
    public void writeToNBT2(NBTTagCompound aNBT) {
        control.writeToNBT(aNBT);
        super.writeToNBT2(aNBT);
        aNBT.setInteger(NBT_DESIGN,wallID);
        aNBT.setLong(NBT_INPUT_MAX,mInputMax);
        aNBT.setLong(NBT_INPUT    ,mInput);
        aNBT.setLong(NBT_INPUT_MIN,mInputMin);
        aNBT.setLong(NBT_ENERGY   ,mEnergy);
        mTank.writeToNBT(aNBT, NBT_TANK);
        mTankInput.writeToNBT(aNBT, NBT_TANK+".1");
    }

    @Override
    public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
        super.addToolTips(aList, aStack, aF3_H);
        LH.addEnergyToolTips(this, aList, mEnergyTypeAccepted, null, null, null);
        aList.add(LH.Chat.CYAN+LH.get(I18nHandler.HAS_PROJECTOR_STRUCTURE));
        aList.add(LH.Chat.WHITE+LH.get(I18nHandler.OIL_MINER_0));
        aList.add(LH.Chat.WHITE+LH.get(I18nHandler.OIL_MINER_1));
        aList.add(LH.Chat.WHITE+LH.get(I18nHandler.OIL_MINER_2));
        aList.add(LH.Chat.WHITE+LH.get(I18nHandler.OIL_MINER_3));
    }

    static {
        LH.add(I18nHandler.OIL_MINER_0,"Walls used in recipes placed on left and right side of main Block, energy input from them");
        LH.add(I18nHandler.OIL_MINER_1,"2*3 Oil Miner Drill in back of main Block, springs should under these drills");
        LH.add(I18nHandler.OIL_MINER_2,"a layer of 3*3 Walls used in recipes placed on top");
        LH.add(I18nHandler.OIL_MINER_3,"fluid input at any top layer wall , fluid auto output at top of the wall below the main block");
    }
    @Override
    public void onTick2(long aTimer, boolean aIsServerSide) {
        super.onTick2(aTimer, aIsServerSide);
        if (aIsServerSide&&mEnergy<0)mEnergy=0;
        if (aIsServerSide&&getStateOnOff()&&mStructureOkay&& mEnergy>mInputMin){
            if(mTankInput.has()) {
            for (int x=0;x<3;x++) for (int z=1;z<3;z++){
                TileEntity t = getWorld().getTileEntity(utils.getRealX(mFacing,utils.getRealX(mFacing,xCoord,-1,0),x,z),yCoord-1,utils.getRealZ(mFacing,utils.getRealZ(mFacing,zCoord,-1,0),x,z));
                if(!(t instanceof MultiTileEntityFluidSpring))continue;
                int amount = (int) Math.min(mTankInput.amount(),mEnergy/16);
                if(amount<1)return;
                Fluid fl = getOutputFluid(mTankInput.get(),((MultiTileEntityFluidSpring) t).mFluid);
                if(fl == null)continue;
                int moved = mTank.fill(new FluidStack(fl, amount));
                mTankInput.remove(moved);
                if (moved > 0) lastExtractionTick = getTimer();
            }
            FL.move(mTank, WD.te(getWorld(),xCoord,yCoord+2,zCoord,SIDE_BOTTOM,false));
            }
            mEnergy=0;
        }
    }
    private Fluid getOutputFluid(FluidStack inputFluid,FluidStack springFluid) {
        if(inputFluid.getFluid().equals(FL.Water.fluid())) {
            if (springFluid.getFluid().equals(FL.Oil_ExtraHeavy.fluid())) return flList.AqueousOilExtraHeavy.fluid;
            if (springFluid.getFluid().equals(FL.Oil_Heavy.fluid()))  return flList.AqueousOilHeavy.fluid;
            if (springFluid.getFluid().equals(FL.Oil_Medium.fluid())) return flList.AqueousOilMedium.fluid;
            if (springFluid.getFluid().equals(FL.Oil_Normal.fluid())) return flList.AqueousOilNormal.fluid;
            if (springFluid.getFluid().equals(FL.Oil_Light.fluid()))  return flList.AqueousOilLight.fluid;
            if (FL.Lava.is(springFluid)) return null;
            if (!springFluid.getFluid().isGaseous())return springFluid.getFluid();
            return null;
        }
        if(inputFluid.getFluid().equals(FL.Air.fluid())) {
            if (springFluid.getFluid().isGaseous())return springFluid.getFluid();
            return null;
        }
        return null;
    }

    @Override
    public IFluidTank getFluidTankFillable2(byte aSide, FluidStack aFluidToFill) {
        return mTankInput;
    }
    @Override
    protected IFluidTank[] getFluidTanks2(byte aSide) {return mTankInput.AS_ARRAY;}

    @Override
    public void onMagnifyingGlass2(List<String> aChatReturn) {
        super.onMagnifyingGlass2(aChatReturn);
        aChatReturn.add(LH.get(I18nHandler.INPUT )+" "+LH.get(I18nHandler.TANK)+": "+ (mTankInput.isEmpty()? LH.get(I18nHandler.EMPTY) :mTankInput.fluid().getLocalizedName(mTankInput.get())+" "+mTankInput.amount()+"L"));
        aChatReturn.add(LH.get(I18nHandler.OUTPUT)+" "+LH.get(I18nHandler.TANK)+": "+ (mTank.isEmpty()? LH.get(I18nHandler.EMPTY) : mTank.fluid().getLocalizedName(mTank.get())+" "+mTank.amount()+"L"));
    }

    //Energy
    long mInputMin=-1,mInputMax=-1,mInput =-1,mEnergy=0;
    TagData mEnergyTypeAccepted;
    protected long doInjectUnmetered(TagData aEnergyType, byte aSide, long aSize, long aAmount, boolean aDoInject ) {
        if (!getStateOnOff()) return 0;
        if (mStructureOkay&&aEnergyType == mEnergyTypeAccepted) {
            long tInput = Math.min(mInputMax - mEnergy, aSize * aAmount), tConsumed = Math.min(aAmount, (tInput/aSize) + (tInput%aSize!=0?1:0));
            if (aDoInject) mEnergy += tConsumed * aSize;
            return tConsumed;
        }
        return 0;
    }
    public boolean isEnergyAcceptingFrom(TagData aEnergyType, byte aSide, boolean aTheoretical) {return aEnergyType.equals(mEnergyTypeAccepted);}
    @Override public long getEnergySizeInputMin             (TagData aEnergyType, byte aSide) {return mInputMin;}
    @Override public long getEnergySizeInputRecommended     (TagData aEnergyType, byte aSide) {return mInput;}
    @Override public long getEnergySizeInputMax             (TagData aEnergyType, byte aSide) {return mInputMax;}
    @Override public Collection<TagData> getEnergyTypes(byte aSide) {return mEnergyTypeAccepted.AS_LIST;}

    //Structure
    ChunkCoordinates lastFailedPos=null;
    @CheckStringLayout
    static IStringBaseStructure structure = new LayerStructure(StructureContext.Axis.Y).layerRule("AB")
            .fixedLayer('A',
                    "WAA",
                    " AA",
                    "WAA"
            ).fixedLayer('B',
                    "WOO",
                    "OOO",
                    "WOO"
            )
            .where('A', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31014)))
            .where('W', new ChangeablePartPredicate())
            .where('O', new ChangeablePartPredicate())
            .setOffset(-1,0,0);

    @Override
    public TileDesc[] getChangeablePartDesc(char identifier) {
        return new TileDesc[]{new TileDesc(GTTileEntityRegistry.gregtech, wallID, identifier == 'W'? MultiTileEntityMultiBlockPart.ONLY_ITEM_FLUID_ENERGY_IN : MultiTileEntityMultiBlockPart.ONLY_ITEM_FLUID_ENERGY_OUT)};
    }
    @Override
    public boolean checkStructure2(ChunkCoordinates aClickedAt, Entity aPlayer, IInventory aInventory) {
        int tX = xCoord, tY = yCoord, tZ = zCoord;
        if (!worldObj.blockExists(tX, tY, tZ)) return mStructureOkay;
        lastFailedPos = structure.checkStructure(new StructureContext(this, (aPlayer != null || aInventory != null)? StructureContext.StringBaseMode.SET: StructureContext.StringBaseMode.CHECK, worldObj, xCoord, yCoord, zCoord, mFacing, aPlayer, aInventory));
        return lastFailedPos==null;
    }
    public boolean onBlockActivated3(EntityPlayer aPlayer, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, aPlayer)) return true;
        if (!isServerSide())return true;

        if(!mStructureOkay)aPlayer.addChatMessage(new ChatComponentText(LH.Chat.RED+LH.get(I18nHandler.STRUCTURE_ERR)));

        ItemStack equippedItem=aPlayer.getCurrentEquippedItem();
        if (equippedItem!=null && equippedItem.getItem() instanceof ItemProjector) {
            structure.checkStructure(new StructureContext(this, StructureContext.StringBaseMode.PROJECT, worldObj, xCoord, yCoord, zCoord, mFacing, aPlayer, null));
            return true;
        }
        return super.onBlockActivated3(aPlayer, aSide, aHitX, aHitY, aHitZ);
    }

    @Override
    public String getTileEntityName() {
        return "ktfru.multitileentity.multiblock.oilMiner";
    }

    @Override
    public boolean isInsideStructure(int aX, int aY, int aZ) {
        return structure.isInsideStructure(this, mFacing, aX, aY, aZ);
    }
    @Override public byte getDefaultSide() {return SIDE_FRONT;}
    @Override
    public boolean[] getValidSides() {
        return SIDES_HORIZONTAL;
    }

    @Override public void onMagnifyingGlass(List<String> aChatReturn) {
        super.onMagnifyingGlass(aChatReturn);
        MachineControl.of(this).getStatusReport().renderLines(aChatReturn);
    }


    public final MachineControlComponent control = new MachineControlComponent(this, this::updateClientData);
    @Override public boolean getStateOnOff() {return control.getStateOnOff();}
    @Override public boolean setStateOnOff(boolean on) {control.setStateOnOff(on); markDirty(); return getStateOnOff();}


    @Override public boolean isRunningPossible() {return mTankInput.has();}
    @Override public boolean isRunning() {return getStateOnOff() && lastExtractionTick == getTimer();}


    @Override public boolean isEnergyCapacitorType(TagData type, byte side) {return type == mEnergyTypeAccepted;}
    @Override public Collection<TagData> getEnergyCapacitorTypes(byte side) {return mEnergyTypeAccepted.AS_LIST;}
    @Override public long getEnergyStored(TagData type, byte side) {return isEnergyCapacitorType(type, side) ? mEnergy : 0;}
    @Override public long getEnergyCapacity(TagData type, byte side) {return isEnergyCapacitorType(type, side) ? mInputMax : 0;}


    @Override public List<IWailaInfoProvider> getWailaInfos(List<IWailaInfoProvider> current) {
        current.add(new InfoTank("", "", mTankInput, mTank));
        return current;
    }


    protected final MachineMeterComponent meter = new MachineMeterComponent(this);
    @Override public IMeterDetectable.MeterData[] getMeterReceived() {return meter.getMeterReceived();}
    @Override public IMeterDetectable.MeterData[] getMeterEmitted() {return meter.getMeterEmitted();}


    @Override public long onToolClick2(String aTool, long aRemainingDurability, long aQuality, Entity aPlayer, List<String> aChatReturn, IInventory aPlayerInventory, boolean aSneaking, ItemStack aStack, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && MachineControl.of(this).handleMeterTool(aTool, aChatReturn)) return 1;
        return super.onToolClick2(aTool, aRemainingDurability, aQuality, aPlayer, aChatReturn, aPlayerInventory, aSneaking, aStack, aSide, aHitX, aHitY, aHitZ);
    }


    @Override public long doInject(TagData type, byte side, long size, long amount, boolean inject) {
        long accepted = doInjectUnmetered(type, side, size, amount, inject);
        if (inject) meter.received(type, size, accepted);
        return accepted;
    }


    @Override public MachineStatus getStatusOverride() {
        if (!getStateOnOff() || !mStructureOkay || lastExtractionTick == getTimer()) return null;
        if (!mTankInput.has()) return MachineStatus.FLUID_SHORTAGE;
        if (mEnergy <= mInputMin) return MachineStatus.ENERGY_SHORTAGE;
        return null;
    }


    private long lastExtractionTick = Long.MIN_VALUE;
    @Override public boolean isSuccess() {return lastExtractionTick == getTimer();}

}
