package cn.kuzuanpa.ktfruaddon.tile.tank;

import gregapi.block.multitileentity.IMultiTileEntity.IMTE_OnItemUseFirst;
import gregapi.block.multitileentity.MultiTileEntityItemInternal;
import gregapi.code.TagData;
import gregapi.data.FL;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.oredict.OreDictMaterial;
import gregapi.oredict.OreDictMaterialStack;
import gregapi.tileentity.data.ITileEntityTemperature;
import gregapi.tileentity.delegate.DelegatorTileEntity;
import gregapi.tileentity.energy.ITileEntityEnergy;
import gregapi.tileentity.machines.ITileEntityCrucible;
import gregapi.tileentity.machines.ITileEntityMold;
import gregapi.util.UT;
import gregapi.util.WD;
import gregtech.tileentity.tanks.MultiTileEntityBarrelMetal;
import gregtech.tileentity.tools.MultiTileEntityFaucet;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidTank;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import static cn.kuzuanpa.ktfruaddon.ktfruaddon.kTileRegistry0;
import static gregapi.data.CS.*;

/** A portable fluid drum which receives the actual temperature of crucible pours. */
public class ArtisanTank extends MultiTileEntityBarrelMetal implements ITileEntityMold, ITileEntityCrucible, ITileEntityTemperature, ITileEntityEnergy, IMTE_OnItemUseFirst {
    public static final long CAPACITY = 96000;
    public static final long MAX_FLUID_OUTPUT_TEMPERATURE_EXCESS = 100;
    private static final String NBT_COOLING_TICKS = "ktfru.cooling.ticks", NBT_COOLING_TIME = "ktfru.cooling.time";
    private static final List<TagData> ENERGY_TYPES = Collections.unmodifiableList(Arrays.asList(TD.Energy.HU, TD.Energy.CU));
    protected long mTemperature = DEF_ENV_TEMP;
    private long mCoolingTicks = 0, mCoolingTime = -1;

    @Override
    public void readFromNBT2(NBTTagCompound aNBT) {
        super.readFromNBT2(aNBT);
        mTank.setCapacity(CAPACITY);
        if (aNBT.hasKey(NBT_TEMPERATURE)) mTemperature = aNBT.getLong(NBT_TEMPERATURE);
        mCoolingTicks = aNBT.getLong(NBT_COOLING_TICKS);
        mCoolingTime = aNBT.hasKey(NBT_COOLING_TIME) ? aNBT.getLong(NBT_COOLING_TIME) : -1;
    }

    private void writeTemperature(NBTTagCompound aNBT) {
        aNBT.setLong(NBT_TEMPERATURE, mTemperature);
        aNBT.setLong(NBT_COOLING_TICKS, mCoolingTicks);
        aNBT.setLong(NBT_COOLING_TIME, mCoolingTime);
    }

    @Override
    public void writeToNBT2(NBTTagCompound aNBT) {
        super.writeToNBT2(aNBT);
        writeTemperature(aNBT);
    }

    @Override
    public NBTTagCompound writeItemNBT2(NBTTagCompound aNBT) {
        writeTemperature(aNBT);
        return super.writeItemNBT2(aNBT);
    }

    @Override public boolean isMoldInputSide(byte aSide) {return aSide == SIDE_TOP;}
    @Override public long getMoldMaxTemperature() {return mMeltingPoint;}
    @Override public long getMoldRequiredMaterialUnits() {return mTank.isFull() ? 0 : U;}
    @Override public long getTemperatureValue(byte aSide) {return mTemperature;}
    @Override public long getTemperatureMax(byte aSide) {return mMeltingPoint;}
    @Override public boolean canBeSealed() {return F;}
    @Override public byte getMaxStackSize(ItemStack aStack, byte aDefault) {return 1;}

    /** Ordinary fluid transfers discard the stored temperature, so only allow a small excess. */
    private boolean canOutputFluid() {
        if (!mTank.has()) return F;
        long tFluidTemperature = FL.temperature(mTank);
        return mTemperature >= tFluidTemperature && mTemperature - tFluidTemperature <= MAX_FLUID_OUTPUT_TEMPERATURE_EXCESS;
    }

    @Override
    public FluidStack tapDrain(byte aSide, int aMaxDrain, boolean aDoDrain) {
        return canOutputFluid() ? super.tapDrain(aSide, aMaxDrain, aDoDrain) : NF;
    }

    @Override
    protected IFluidTank getFluidTankDrainable2(byte aSide, FluidStack aFluidToDrain) {
        return canOutputFluid() ? super.getFluidTankDrainable2(aSide, aFluidToDrain) : null;
    }

    @Override
    public FluidStack drain(ItemStack aStack, int aMaxDrain, boolean aDoDrain) {
        return canOutputFluid() ? super.drain(aStack, aMaxDrain, aDoDrain) : NF;
    }

    @Override
    public int removeFluidFromConnectedTank(byte aSide, FluidStack aFluid, boolean aOnlyRemoveIfItCanRemoveAllAtOnce) {
        return canOutputFluid() ? super.removeFluidFromConnectedTank(aSide, aFluid, aOnlyRemoveIfItCanRemoveAllAtOnce) : 0;
    }

    @Override public boolean isEnergyType(TagData aEnergyType, byte aSide, boolean aEmitting) {return !aEmitting && ENERGY_TYPES.contains(aEnergyType);}
    @Override public boolean isEnergyAcceptingFrom(TagData aEnergyType, byte aSide, boolean aTheoretical) {return isEnergyType(aEnergyType, aSide, F);}
    @Override public Collection<TagData> getEnergyTypes(byte aSide) {return ENERGY_TYPES;}
    @Override public long getEnergySizeInputMin(TagData aEnergyType, byte aSide) {return 1;}
    @Override public long getEnergySizeInputRecommended(TagData aEnergyType, byte aSide) {return 2048;}
    @Override public long getEnergySizeInputMax(TagData aEnergyType, byte aSide) {return Long.MAX_VALUE;}

    @Override
    public long getEnergyDemanded(TagData aEnergyType, byte aSide, long aSize) {
        if (!isEnergyType(aEnergyType, aSide, F) || aSize == 0 || aSize == Long.MIN_VALUE) return 0;
        return (aEnergyType == TD.Energy.CU ? Math.max(0, mTemperature - 1) : Long.MAX_VALUE - mTemperature) / Math.abs(aSize);
    }

    @Override
    public long doInject(TagData aEnergyType, byte aSide, long aSize, long aAmount, boolean aDoInject) {
        if (aAmount <= 0) return 0;
        long tAccepted = Math.min(aAmount, getEnergyDemanded(aEnergyType, aSide, aSize));
        if (aDoInject && tAccepted > 0) {
            // Match the mold's CU conversion: one energy unit changes temperature by one kelvin.
            long tChange = Math.abs(aSize) * tAccepted;
            mTemperature += aEnergyType == TD.Energy.CU ? -tChange : tChange;
            markDirty();
        }
        return tAccepted;
    }

    @Override
    public long fillMold(OreDictMaterialStack aMaterial, long aTemperature, byte aSide) {
        if (!isMoldInputSide(aSide) || aMaterial == null || aMaterial.mMaterial == null || aMaterial.mAmount <= 0
                || aMaterial.mMaterial.mLiquid == null || aTemperature >= getMoldMaxTemperature()) return 0;
        long tUnits = Math.min(aMaterial.mAmount, UT.Code.units(CAPACITY - mTank.amount(),
                aMaterial.mMaterial.mLiquid.amount, aMaterial.mMaterial.mLiquidUnit, F));
        FluidStack tFluid = aMaterial.mMaterial.liquid(tUnits, F);
        if (FL.zero(tFluid) || !allowFluid(tFluid) || (!mGasProof && FL.gas(tFluid))
                || (!mAcidProof && FL.acid(tFluid)) || (!mMagicProof && FL.magic(tFluid)) || (!mPlasmaProof && FL.plasma(tFluid))) return 0;
        int tFilled = mTank.fill(tFluid, T);
        if (tFilled <= 0) return 0;
        mTemperature = aTemperature;
        mCoolingTicks = 0;
        mCoolingTime = worldObj == null ? -1 : worldObj.getTotalWorldTime();
        updateInventory();
        return UT.Code.units(tFilled, aMaterial.mMaterial.mLiquid.amount, aMaterial.mMaterial.mLiquidUnit, T);
    }

    @Override
    public boolean onItemUseFirst(MultiTileEntityItemInternal aItem, ItemStack aStack, EntityPlayer aPlayer, World aWorld,
                                  int aX, int aY, int aZ, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (aWorld.isRemote || aPlayer.isSneaking() || !SIDES_TOP[aSide]) return F;
        TileEntity tTarget = WD.te(aWorld, aX, aY, aZ, F);
        if (!(tTarget instanceof ITileEntityCrucible)) return F;
        if (aStack.stackSize == 1 && aPlayer.canPlayerEdit(aX, aY, aZ, aSide, aStack)) {
            // A crucible can also receive cooled material and reheat it.
            boolean tTransferred = mTank.has()
                    ? tTarget instanceof ITileEntityMold && transferToMold((ITileEntityMold) tTarget, aSide, F)
                    : ((ITileEntityCrucible) tTarget).fillMoldAtSide(this, aSide, SIDE_TOP);
            if (tTransferred) {
                mCoolingTime = aWorld.getTotalWorldTime();
                UT.NBT.set(aStack, writeItemNBT(aStack.hasTagCompound() ? aStack.getTagCompound() : UT.NBT.make()));
                aPlayer.inventory.markDirty();
            }
        }
        // Rejected transfers must not fall through to another transfer via the ordinary fluid-container path.
        return T;
    }

    @Override
    public boolean fillMoldAtSide(ITileEntityMold aMold, byte aSide, byte aSideOfMold) {
        return transferToMold(aMold, aSideOfMold, T);
    }

    private boolean transferToMold(ITileEntityMold aMold, byte aSideOfMold, boolean aRequireMolten) {
        FluidStack tFluid = mTank.getFluid();
        if (aMold == null || aMold == this || FL.zero(tFluid) || !mTank.has()) return F;
        OreDictMaterialStack tData = OreDictMaterial.FLUID_MAP.get(tFluid.getFluid().getName());
        if (tData == null || !FL.equal(tFluid, tData.mMaterial.mLiquid)
                || (aRequireMolten && mTemperature < FL.temperature(tFluid))) return F;
        long tUnits = UT.Code.units(mTank.amount(), tData.mMaterial.mLiquid.amount, tData.mMaterial.mLiquidUnit, F);
        if (tUnits <= 0) return F;
        OreDictMaterialStack tMaterial = new OreDictMaterialStack(tData.mMaterial, tUnits);
        long tUsed = aMold instanceof MultiTileEntityFaucet
                ? ((MultiTileEntityFaucet) aMold).fillMold(tMaterial, mTemperature, aSideOfMold, canOutputFluid())
                : aMold.fillMold(tMaterial, mTemperature, aSideOfMold);
        if (tUsed <= 0 || tUsed > tUnits) return F;
        long tRemaining = mTank.amount() - UT.Code.units(tUsed, tData.mMaterial.mLiquidUnit, tData.mMaterial.mLiquid.amount, T);
        // Casting transfers material independently of the ordinary fluid port's rate limit.
        if (tRemaining <= 0) mTank.setEmpty(); else mTank.setFluid(tFluid, tRemaining);
        markDirty();
        return T;
    }

    /** Retain partial cooling intervals across breaking, placing and inventory moves. */
    private void cool(long aTime, long aAmbient) {
        long tElapsed = mCoolingTime < 0 ? 0 : Math.max(0, aTime - mCoolingTime);
        mCoolingTime = aTime;
        if (mTemperature <= aAmbient) {mCoolingTicks = 0; return;}
        // 20..60 ticks per kelvin: more fluid cools more slowly.
        long tInterval = 20 + 40 * Math.min(CAPACITY, mTank.amount()) / CAPACITY;
        mCoolingTicks += tElapsed;
        mTemperature = Math.max(aAmbient, mTemperature - mCoolingTicks / tInterval);
        mCoolingTicks %= tInterval;
    }

    @Override
    public void onTick2(long aTimer, boolean aIsServerSide) {
        // Route automatic output through the casting API when the destination is a mold.
        byte tAutoOutput = (byte) (mMode & B[0]);
        mMode &= ~B[0];
        try {super.onTick2(aTimer, aIsServerSide);} finally {mMode |= tAutoOutput;}
        if (aIsServerSide) {
            long tOldTemperature = mTemperature;
            cool(worldObj.getTotalWorldTime(), WD.envTemp(worldObj, xCoord, yCoord, zCoord));
            if (mTemperature != tOldTemperature) markDirty();
            if (tAutoOutput != 0 && (mMode & B[1]) == 0 && mTank.has()) {
                byte tSide = FL.lighter(mTank.getFluid()) ? SIDE_TOP : SIDE_BOTTOM;
                DelegatorTileEntity<TileEntity> tTarget = getAdjacentTileEntity(tSide);
                if (tTarget.mTileEntity instanceof ITileEntityMold) fillMoldAtSide((ITileEntityMold) tTarget.mTileEntity, tSide, tTarget.mSideOfTileEntity);
                else if (canOutputFluid() && FL.move(mTank, getAdjacentTank(tSide)) > 0) updateInventory();
            }
        }
    }

    public static boolean coolItem(ItemStack aStack, World aWorld, int aX, int aY, int aZ) {
        if (aWorld.isRemote || aStack == null || aStack.getItem() != Item.getItemFromBlock(kTileRegistry0.mBlock) ||
                !aStack.hasTagCompound() || !aStack.getTagCompound().hasKey(NBT_TEMPERATURE)) return F;
        ArtisanTank tTank = (ArtisanTank) kTileRegistry0.getNewTileEntity(aStack);
        tTank.cool(aWorld.getTotalWorldTime(), WD.envTemp(aWorld, aX, aY, aZ));
        UT.NBT.set(aStack, tTank.writeItemNBT(aStack.getTagCompound()));
        return T;
    }

    @Override
    public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
        super.addToolTips(aList, aStack, aF3_H);
        aList.add(LH.Chat.CYAN + LH.get(LH.TEMPERATURE) + ": " + mTemperature + " K");
    }

    @Override
    public long onToolClick2(String aTool, long aRemainingDurability, long aQuality, Entity aPlayer, List<String> aChatReturn,
                             IInventory aPlayerInventory, boolean aSneaking, ItemStack aStack, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (aTool.equals(TOOL_thermometer)) {
            if (isServerSide() && aChatReturn != null) aChatReturn.add("Temperature: " + mTemperature + "K");
            return 10000;
        }
        return super.onToolClick2(aTool, aRemainingDurability, aQuality, aPlayer, aChatReturn, aPlayerInventory, aSneaking, aStack, aSide, aHitX, aHitY, aHitZ);
    }

    @Override
    public NBTTagCompound getWailaNBT(TileEntity te, NBTTagCompound aNBT) {
        super.getWailaNBT(te, aNBT);
        aNBT.setLong(NBT_TEMPERATURE, mTemperature);
        return aNBT;
    }

    @Override
    public List<String> getWailaBody(List<String> currentTip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        super.getWailaBody(currentTip, accessor, config);
        currentTip.add(LH.get(LH.TEMPERATURE) + ": " + accessor.getNBTData().getLong(NBT_TEMPERATURE) + " K");
        return currentTip;
    }

    @Override public String getTileEntityName() {return "ktfru.multitileentity.tank.artisan";}
}
