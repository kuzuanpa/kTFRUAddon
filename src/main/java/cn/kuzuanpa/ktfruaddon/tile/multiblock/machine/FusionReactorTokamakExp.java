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


package cn.kuzuanpa.ktfruaddon.tile.multiblock.machine;

import cn.kuzuanpa.ktfruaddon.api.code.StateMgr;
import cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler;
import cn.kuzuanpa.ktfruaddon.api.recipe.IKortexHandler;
import cn.kuzuanpa.ktfruaddon.api.recipe.KortexWorker;
import cn.kuzuanpa.ktfruaddon.api.recipe.recipeMaps;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.IMeterDetectable;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputePower;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ICircuitChangeableTileEntity;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.IComputePart;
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
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.SpecialPartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.special.ComputePartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import cn.kuzuanpa.ktfruaddon.client.gui.ContainerClientFusionTokamakExp;
import cn.kuzuanpa.ktfruaddon.client.gui.ContainerCommonFusionTokamakExp;
import gregapi.block.multitileentity.IMultiTileEntity;
import gregapi.code.TagData;
import gregapi.data.FL;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.fluid.FluidTankGT;
import gregapi.network.INetworkHandler;
import gregapi.network.IPacket;
import gregapi.old.Textures;
import gregapi.recipes.Recipe;
import gregapi.render.BlockTextureDefault;
import gregapi.render.BlockTextureMulti;
import gregapi.render.IIconContainer;
import gregapi.render.ITexture;
import gregapi.tileentity.base.TileEntityBase01Root;
import gregapi.tileentity.data.ITileEntityProgress;
import gregapi.tileentity.energy.ITileEntityEnergy;
import gregapi.tileentity.energy.ITileEntityEnergyDataCapacitor;
import gregapi.tileentity.machines.ITileEntitySwitchableOnOff;
import gregapi.tileentity.multiblocks.*;
import gregapi.util.ST;
import gregapi.util.UT;
import gregapi.util.WD;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChunkCoordinates;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidTank;
import zmaster587.libVulpes.items.ItemProjector;

import java.util.*;

import static cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler.HAS_PROJECTOR_STRUCTURE;
import static gregapi.data.CS.*;

public class FusionReactorTokamakExp extends TileEntityBase10MultiBlockBase implements IMultiTileEntity.IMTE_SyncDataByteArray, ITileEntityEnergy, IMultiBlockEnergy, IMultiBlockFluidHandler, IMultiBlockInventory , SpecialPartPredicate.IReceiveSpecialPart, IKortexHandler, IMachineStatus, ITileEntityProgress, IWailaTile, ITileEntitySwitchableOnOff, IMachineMeter, ITileEntityEnergyDataCapacitor, IMultiBlockEnergyDataCapacitor {
    public static final byte STATE_STOPPED=0,STATE_CHARGING=1,STATE_RUNNING=2, STATE_ERROR=3,STATE_VOID_CHARGING=4;
    public static final short MAX_FIELD_STRENGTH=400, KEEP_CHARGE_EUt=512;
    public static final long MAX_CHARGE =16*1024L*1024L;
    public StateMgr mState= new StateMgr(STATE_STOPPED);
    public boolean isComputePowerEnough=false;
    public short mFieldStrength=0;
    public float dischargeRate=0.2F, progress =0;
    public long mEnergy=0 , mEnergyCharged = 0, mEnergyOutput = 0, mOutputRate = 0, mOutputVoltage = 0, mRate = 32, mRateCharging =0,mRateChargingLast = 0,recipeChargeRequired=0, recipeEUt=0,recipeTotalTime=0,computePowerNeeded=1024L;
    public TagData mEnergyTypeAccepted = TD.Energy.EU, mEnergyTypeCharging = TD.Energy.LU;
    public Recipe.RecipeMap mRecipes = recipeMaps.FusionTokamak;
    /** Recipe core owns the plasma transaction; the charge curve below stays this machine's own mechanic. */
    public KortexWorker kortex;
    public Recipe mCurrentRecipe=null;
    public FluidTankGT[] mTanks = {new FluidTankGT(2000),new FluidTankGT(2000), new FluidTankGT(2000), new FluidTankGT(2000)},
            mTanksInput = {mTanks[0],mTanks[1]}, mTanksOutput ={ mTanks[2],mTanks[3]};
    private final List<ChunkCoordinates> computeNodesCoord= new ArrayList<>();

    /**Resolves the compute node parts of this structure, skipping the ones that are gone or not loaded.**/
    protected List<IComputePart> getComputeNodes(){
        List<IComputePart> nodes = new ArrayList<>();
        for (ChunkCoordinates coord : computeNodesCoord) {
            TileEntity tile = WD.te(worldObj, coord, true);
            if (tile instanceof IComputePart) nodes.add((IComputePart) tile);
        }
        return nodes;
    }

    @Override
    public void readFromNBT2(NBTTagCompound aNBT) {
        control.readFromNBT(aNBT);
        super.readFromNBT2(aNBT);
        if (aNBT.hasKey(NBT_INPUT)) mRate = aNBT.getLong(NBT_INPUT);
        if (aNBT.hasKey(NBT_STATE)) mState.set(aNBT.getByte(NBT_STATE));
        if (aNBT.hasKey(NBT_ENERGY)) mEnergy = aNBT.getLong(NBT_ENERGY);
        if (aNBT.hasKey(NBT_ENERGY+".1")) mEnergyCharged = aNBT.getLong(NBT_ENERGY+".1");
        if (!CODE_CLIENT && aNBT.hasKey(NBT_ENERGY+".out")) mEnergyOutput = aNBT.getLong(NBT_ENERGY+".out");
        if (aNBT.hasKey(NBT_ENERGY+".out.v")) mOutputVoltage = aNBT.getLong(NBT_ENERGY+".out.v");
        if (aNBT.hasKey(NBT_EFFICIENCY)) mFieldStrength = aNBT.getShort(NBT_EFFICIENCY);
        if (aNBT.hasKey(NBT_ENERGY_EU)) recipeChargeRequired = aNBT.getLong(NBT_ENERGY_EU);
        if (aNBT.hasKey(NBT_PROGRESS)) progress = aNBT.getFloat(NBT_PROGRESS);
        if (aNBT.hasKey(NBT_PROGRESS+".req")) recipeTotalTime = aNBT.getLong(NBT_PROGRESS+".req");
        if (aNBT.hasKey(NBT_INPUT_EU)) recipeEUt = aNBT.getLong(NBT_INPUT_EU);
        if (aNBT.hasKey(NBT_ENERGY_ACCEPTED)) mEnergyTypeAccepted = TagData.createTagData(aNBT.getString(NBT_ENERGY_ACCEPTED));
        if (aNBT.hasKey(NBT_ENERGY_ACCEPTED_2)) mEnergyTypeCharging = TagData.createTagData(aNBT.getString(NBT_ENERGY_ACCEPTED_2));
        if (aNBT.hasKey(NBT_FUELMAP)) mRecipes = Recipe.RecipeMap.RECIPE_MAPS.get(aNBT.getString(NBT_FUELMAP));

        Map<ComputePower, Long> requiredCompute = ICircuitChangeableTileEntity.readRequiredCompute(aNBT);
        if (requiredCompute.containsKey(ComputePower.Normal)) computePowerNeeded = requiredCompute.get(ComputePower.Normal);

        mTanks[0].readFromNBT(aNBT, NBT_TANK+".0").setCapacity(2000);
        mTanks[1].readFromNBT(aNBT, NBT_TANK+".1").setCapacity(2000);
        mTanks[2].readFromNBT(aNBT, NBT_TANK+".2").setCapacity(2000);
        mTanks[3].readFromNBT(aNBT, NBT_TANK+".3").setCapacity(2000);

        kortex = new KortexWorker(this, 0, mRecipes, F).setProgressDrivenExternally().dontResetProgressWhenPowerLost();
        kortex.fluidInputs = mTanksInput;
        kortex.readFromNBT(aNBT);
    }

    @Override
    public void writeToNBT2(NBTTagCompound aNBT) {
        control.writeToNBT(aNBT);
        super.writeToNBT2(aNBT);

        aNBT.setByte(NBT_STATE, mState.get());
        UT.NBT.setNumber(aNBT, NBT_ENERGY, mEnergy);
        UT.NBT.setNumber(aNBT, NBT_ENERGY+".1", mEnergyCharged);
        UT.NBT.setNumber(aNBT, NBT_ENERGY+".out", mEnergyOutput);
        UT.NBT.setNumber(aNBT, NBT_ENERGY+".out.v", mOutputVoltage);
        aNBT.setShort(NBT_EFFICIENCY,mFieldStrength);
        UT.NBT.setNumber(aNBT, NBT_ENERGY_EU,recipeChargeRequired);
        aNBT.setFloat(NBT_PROGRESS, progress);
        aNBT.setLong(NBT_PROGRESS+".req", recipeTotalTime);
        UT.NBT.setNumber(aNBT, NBT_INPUT_EU,recipeEUt);
        aNBT.setByte(NBT_FACING, mFacing);
        mTanks[0].writeToNBT(aNBT, NBT_TANK+".0");
        mTanks[1].writeToNBT(aNBT, NBT_TANK+".1");
        mTanks[2].writeToNBT(aNBT, NBT_TANK+".2");
        mTanks[3].writeToNBT(aNBT, NBT_TANK+".3");
        kortex.writeToNBT(aNBT);
    }
    @Override
    public void onTick2(long aTimer, boolean aIsServerSide) {
        super.onTick2(aTimer, aIsServerSide);
        if (!aIsServerSide) return;
        mOutputRate = 0;
        if (!getStateOnOff()) {
            stopNodes();
            mRateCharging = mEnergyCharged = 0;
            setState(STATE_STOPPED);
            return;
        }
        if (!mStructureOkay){
            if(mEnergyCharged>1024)onError();
            return;
        }
        isComputePowerEnough = startNodes();

        if(!isComputePowerEnough){
            mFieldStrength= (short) Math.max(-1,mFieldStrength-1);
            if(mFieldStrength<0&&mEnergyCharged>1024)onError();
            return;
        }
        //refresh state
        if(mState.is(STATE_ERROR)){
            mEnergyCharged=0;
            if(mEnergy < KEEP_CHARGE_EUt)return;
            mFieldStrength = (short) Math.min(mFieldStrength+4,MAX_FIELD_STRENGTH);
            setState(STATE_STOPPED);
        }
        //display fluids
        slot(2, FL.display(mTanksInput [0], T, T));
        slot(3, FL.display(mTanksInput [1], T, T));
        slot(4, FL.display(mTanksOutput[0], T, T));

        //If no plasma in reactor
        boolean isInputEmpty = Arrays.stream(mTanksInput).allMatch(FluidTankGT::isEmpty);
        if(isInputEmpty && !mState.is(STATE_RUNNING)){
            setState(STATE_STOPPED);
            mEnergyCharged=0;
            nullifyCurrentRecipe();
            return;
        }

        //receiveEnergy
        mEnergyCharged +=mRateCharging;
        if (mEnergyCharged < 0) mEnergyCharged = 0;
        if(mEnergyCharged > MAX_CHARGE) onError();
        mRateChargingLast=mRateCharging;
        if(mRateCharging==0)mEnergyCharged= (long) Math.max(0,Math.max(mEnergyCharged-100,mEnergyCharged*(1-dischargeRate)));
        mRateCharging=0;

        //AutoOutput
        if (mTanks[2]!=null) FL.move(mTanks[2], getAdjacentTank(mFacing));
        if (mTanks[3]!=null) FL.move(mTanks[3], getAdjacentTank(OPOS[mFacing]));

        //Field Handle
        if(mEnergy >= (recipeEUt==0? KEEP_CHARGE_EUt : recipeEUt))mFieldStrength= (short) Math.min(MAX_FIELD_STRENGTH,mFieldStrength+4);
        else if(mState.is(STATE_CHARGING)||mState.is(STATE_RUNNING)||mState.is(STATE_VOID_CHARGING))mFieldStrength= (short) Math.max(-1,mFieldStrength-1);
        mEnergy=0;
        if(mFieldStrength<0){
            if(mEnergyCharged>0) onError();
            return;
        }

        //do recipe
        if(mState.is(STATE_RUNNING)&&kortex.hasActiveRecipe()) {
            if (recipeEUt < 0) {
                mOutputRate = -recipeEUt;
                long tBufferMax = Math.max(1, Math.max(mRate, mOutputRate)) * 20;
                mEnergyOutput = Math.min(tBufferMax, mEnergyOutput + mOutputRate);
            }
            progress += mEnergyCharged *1F / recipeChargeRequired;
            boolean tCompleted = progress >= recipeTotalTime;
            // the worker keeps the exact float progress; it only tells us when the products are due
            kortex.mProgress = tCompleted ? kortex.mMaxProgress : Math.min(kortex.mMaxProgress, (long) progress);
            runWorker();
            if (tCompleted) {
                nullifyCurrentRecipe();
                mState.set(STATE_STOPPED);//don't trigger compute node restart if we can find recipe immediately
            }
        }

        if(!isInputEmpty&& (mState.is(STATE_STOPPED) || mState.is(STATE_VOID_CHARGING) || mState.is(STATE_CHARGING))){
            runWorker();
            if (kortex.hasActiveRecipe()) {progress = 0; setState(STATE_RUNNING);}
            else setState(mCurrentRecipe == null ? STATE_VOID_CHARGING : STATE_CHARGING);
        }
    }

    /** One worker step; the charge curve above drives the progress, the start charge is gated in getMaxParallel. */
    private void runWorker(){
        for (int i = 0; i < kortex.itemInputs.length && i < 2; i++) kortex.itemInputs[i] = slot(i) == null ? null : ST.copy(slot(i));
        // The reactor owns the charge gate and progress; the worker only matches inputs and caches outputs.
        kortex.mEnergyStored = 0;
        kortex.mEnergyCapacity = 0;
        kortex.run();
    }

    // Recipe bridge
    /** Records the recipe the machine is charging for; plasma ignites at or above that recipe's start charge. */
    @Override
    public int getMaxParallel(int aKortexID, long aEUT, long aDuration) {
        Recipe tRecipe = kortex.findRecipe();
        mCurrentRecipe = tRecipe;
        recipeEUt = tRecipe == null ? 0 : aEUT;
        if (tRecipe != null && tRecipe.mEUt < 0) mOutputVoltage = -tRecipe.mEUt;
        recipeTotalTime = tRecipe == null ? 0 : aDuration;
        recipeChargeRequired = tRecipe == null ? 0 : tRecipe.mSpecialValue;
        if (tRecipe == null) return 0;
        return mEnergyCharged >= tRecipe.mSpecialValue ? 1 : 0;
    }

    @Override
    public void receiveOutputs(FluidTankGT[] fluidTanks, ItemStack[] items) {
        for (int i = 0; i < kortex.itemInputs.length && i < 2; i++) {
            if (kortex.itemInputs[i] == null) slotKill(i); else slot(i, kortex.itemInputs[i]);
        }
        for (FluidTankGT tTank : fluidTanks) if (tTank.has()) {
            for (FluidTankGT tTarget : mTanksOutput) {
                int tMoved = tTarget.fill(tTank.get(), true);
                if (tMoved <= 0) continue;
                tTank.remove(tMoved);
                if (tTank.isEmpty()) break;
            }
        }
        for (int i = 0; i < items.length; i++) {
            ItemStack tItem = items[i];
            if (tItem == null) continue;
            if (mCurrentRecipe != null && getRandomNumber(10000) > mCurrentRecipe.getOutputChance(i)) {
                items[i] = null;
                continue;
            }
            if (addStackToSlot(1, tItem.copy())) items[i] = null;
        }
    }

    protected void setState(byte state){
        mState.set(state);
        if(state != STATE_STOPPED && state != STATE_ERROR && !nodeStarted && !startNodes()) mState.set(STATE_ERROR);

        if((mState.is(STATE_STOPPED) || mState.is(STATE_ERROR)) && nodeStarted) stopNodes();
    }
    boolean nodeStarted = false;
    public boolean startNodes(){
        nodeStarted = true;
        return IComputePart.tryStartForDemand(getComputeNodes(), ComputePower.Normal, computePowerNeeded);
    }
    public void stopNodes(){
        nodeStarted = false;
        getComputeNodes().forEach(IComputePart::stop);
    }
    protected void nullifyCurrentRecipe(){
        progress =0;
        recipeChargeRequired=0;
        recipeEUt=0;
        recipeTotalTime=0;
        mCurrentRecipe=null;
        if (kortex != null) kortex.resetStatus();
    }

    protected void onError(){
        ((TileEntityBase01Root) WD.te(worldObj, xCoord, yCoord + 2, zCoord, false)).explode(2);
        Arrays.stream(mTanks).forEach(FluidTankGT::setEmpty);
        mEnergyCharged=0;
        mEnergyOutput=0;
        mOutputRate=0;
        mFieldStrength=0;
        nullifyCurrentRecipe();
        setState(STATE_ERROR);
    }

    @Override
    public boolean onTickCheck(long aTimer) {
        return super.onTickCheck(aTimer) || mState.isChangedAndClear();
    }

    protected long doInjectUnmetered(TagData aEnergyType, byte aSide, long aSize, long aAmount, boolean aDoInject ) {
        if (!getStateOnOff()) return 0;
        if(aEnergyType==mEnergyTypeCharging&& !mState.is(STATE_STOPPED) && !mState.is(STATE_ERROR)){
            if (aDoInject) mRateCharging += aSize*aAmount;
            return aAmount;
        }
        if(aEnergyType==mEnergyTypeAccepted&&mEnergy<mRate){
            if(aSize > mRate)return 0;
            long amountNeeded = (long)Math.ceil((mRate-mEnergy*1F)/aSize);
            amountNeeded = Math.min(aAmount, amountNeeded);
            if (aDoInject) mEnergy+=amountNeeded*aSize;
            return amountNeeded;
        }
        return 0;
    }
    @Override
    protected IFluidTank getFluidTankFillable2(byte aSide, FluidStack aFluidToFill) {
        return mTanksInput[0].isEmpty()||aFluidToFill.isFluidEqual(mTanksInput[0].getFluid())?mTanksInput[0]:mTanksInput[1];
    }

    @Override
    protected IFluidTank getFluidTankDrainable2(byte aSide, FluidStack aFluidToDrain) {
        for (FluidTankGT tank:mTanks) if (!tank.isEmpty()) return tank;
        return null;
    }

    @Override
    protected IFluidTank[] getFluidTanks2(byte aSide) {
        return mTanks;
    }

    // Icons
    public final static IIconContainer
            sTextureSides     = new Textures.BlockIcons.CustomIcon("machines/fusion/tokamak/exp/base"),
            sOverlayStop      = new Textures.BlockIcons.CustomIcon("machines/fusion/tokamak/exp/overlay_stop"),
            sOverlayCharge    = new Textures.BlockIcons.CustomIcon("machines/fusion/tokamak/exp/overlay_charging"),
            sOverlayRun       = new Textures.BlockIcons.CustomIcon("machines/fusion/tokamak/exp/overlay_running"),
            sOverlayErr       = new Textures.BlockIcons.CustomIcon("machines/fusion/tokamak/exp/overlay_error"),
            sOverlayVoidCharge= new Textures.BlockIcons.CustomIcon("machines/fusion/tokamak/exp/overlay_void_charging");


    @Override
    public ITexture getTexture2(Block aBlock, int aRenderPass, byte aSide, boolean[] aShouldSideBeRendered) {
        if (!aShouldSideBeRendered[aSide]) return null;
        if(aSide!=mFacing)return BlockTextureDefault.get(sTextureSides);
        switch(mState.get()){
            case STATE_STOPPED      : return BlockTextureMulti.get(BlockTextureDefault.get(sTextureSides),BlockTextureDefault.get(sOverlayStop      ));
            case STATE_CHARGING     : return BlockTextureMulti.get(BlockTextureDefault.get(sTextureSides),BlockTextureDefault.get(sOverlayCharge    ));
            case STATE_RUNNING      : return BlockTextureMulti.get(BlockTextureDefault.get(sTextureSides),BlockTextureDefault.get(sOverlayRun       ));
            case STATE_ERROR        : return BlockTextureMulti.get(BlockTextureDefault.get(sTextureSides),BlockTextureDefault.get(sOverlayErr       ));
            case STATE_VOID_CHARGING: return BlockTextureMulti.get(BlockTextureDefault.get(sTextureSides),BlockTextureDefault.get(sOverlayVoidCharge));
        }
        return null;
    }

    @Override public boolean isEnergyType(TagData aEnergyType, byte aSide, boolean aEmitting) {
        if (aEmitting) return aEnergyType == mEnergyTypeAccepted;
        return aEnergyType == mEnergyTypeAccepted || aEnergyType == mEnergyTypeCharging;
    }
    public long getEnergySizeInputRecommended(TagData aEnergyType, byte aSide) {return mRate;}
    public long getEnergySizeInputMin(TagData aEnergyType, byte aSide) {return 16;}
    @Override public boolean isEnergyEmittingTo(TagData aEnergyType, byte aSide, boolean aTheoretical) {
        return (mOutputRate > 0 || mEnergyOutput > 0) && super.isEnergyEmittingTo(aEnergyType, aSide, aTheoretical);
    }
    @Override public long getEnergySizeOutputRecommended(TagData aEnergyType, byte aSide) {return Math.max(1, mOutputVoltage);}
    @Override public long getEnergySizeOutputMin(TagData aEnergyType, byte aSide) {return Math.max(1, mOutputVoltage);}
    @Override public long getEnergySizeOutputMax(TagData aEnergyType, byte aSide) {return Math.max(1, mOutputVoltage);}
    @Override public long getEnergyOffered(TagData aEnergyType, byte aSide, long aSize) {return aEnergyType == mEnergyTypeAccepted ? mEnergyOutput : 0;}
    @Override public long doExtract(TagData aEnergyType, byte aSide, long aSize, long aAmount, boolean aDoExtract) {
        if (aEnergyType != mEnergyTypeAccepted || aSize <= 0 || aAmount <= 0 || mEnergyOutput <= 0) return 0;
        long tAmount = Math.min(aAmount, mEnergyOutput / aSize);
        if (aDoExtract) mEnergyOutput -= tAmount * aSize;
        return tAmount;
    }
    @Override public Collection<TagData> getEnergyTypes(byte aSide) {return mEnergyTypeAccepted.AS_LIST;}

    public short clientDensity(){
        return mState.is(STATE_RUNNING)||mState.is(STATE_CHARGING)?32767: (short) (((Arrays.stream(mTanksInput).mapToLong(FluidTankGT::amount).sum()*1D) / (Arrays.stream(mTanksInput).mapToLong(FluidTankGT::getCapacity).sum()))*32767);
    }
    public short clientTemp(){
        return (short) ((mEnergyCharged*1D/ MAX_CHARGE)*600);
    }
    public short clientProgress(){
        return mState.is(STATE_RUNNING) ? (short) ((progress * 1D / recipeTotalTime) * 32767) : 0;
    }
    //client
    @Override
    public IPacket getClientDataPacket(boolean aSendAll) {
        return getClientDataPacketByteArray(aSendAll, (byte)UT.Code.getR(mRGBa), (byte)UT.Code.getG(mRGBa), (byte)UT.Code.getB(mRGBa),getDirectionData(),mState.get());
    }

    @Override
    public boolean receiveDataByteArray(byte[] aData, INetworkHandler aNetworkHandler) {
        mRGBa = UT.Code.getRGBInt(new short[] {UT.Code.unsignB(aData[0]), UT.Code.unsignB(aData[1]), UT.Code.unsignB(aData[2])});
        setDirectionData(aData[3]);
        mState.set(aData[4]);
        return T;
    }

    //inventory
    @Override public ItemStack[] getDefaultInventory(NBTTagCompound aNBT) {return new ItemStack[2+mRecipes.mInputFluidCount+mRecipes.mOutputFluidCount];}
    @Override public boolean canDrop(int aInventorySlot) {return T;}

    private static final int[] ACCESSIBLE_SLOTS = new int[] {0, 1};

    @Override public int[] getAccessibleSlotsFromSide2(byte aSide) {return ACCESSIBLE_SLOTS;}

    @Override
    public boolean canInsertItem2(int aSlot, ItemStack aStack, byte aSide) {
        if (aSlot >= 2) return F;
        for (int i = 0; i < 2; i++) if (slot(i)== null) {
            return T;
        }
        return F;
    }
    @Override public boolean canExtractItem2(int aSlot, ItemStack aStack, byte aSide) {
        return T;
    }

    @Override public Object getGUIClient2(int aGUIID, EntityPlayer aPlayer) {
        return new ContainerClientFusionTokamakExp(aPlayer.inventory, this, mRecipes, aGUIID, "");
    }
    @Override public Object getGUIServer2(int aGUIID, EntityPlayer aPlayer) {
        return new ContainerCommonFusionTokamakExp(aPlayer.inventory, this, mRecipes, aGUIID);
    }

    @Override
    public void receiveSpecialPart(ChunkCoordinates partPos, TileEntity part) {
        computeNodesCoord.add(partPos);
    }
    private ChunkCoordinates lastFailedPos=null;
    @Override
    public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
        if (kortex != null) kortex.addOverclockingToolTip(aList);
        aList.add(LH.Chat.CYAN+LH.get(HAS_PROJECTOR_STRUCTURE));
        aList.add(LH.Chat.DGRAY+String.format(LH.get(I18nHandler.TOKAMAK_TOOLTIP_COMPUTE), computePowerNeeded));
        super.addToolTips(aList, aStack, aF3_H);
    }
    @Override
    public boolean isInsideStructure(int aX, int aY, int aZ) {
        return structure.isInsideStructure(this, mFacing, aX, aY, aZ);
    }

    @Override
    public long onToolClick2(String aTool, long aRemainingDurability, long aQuality, Entity aPlayer, List<String> aChatReturn, IInventory aPlayerInventory, boolean aSneaking, ItemStack aStack, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && MachineControl.of(this).handleMeterTool(aTool, aChatReturn)) return 1;
        long rReturn = super.onToolClick2(aTool, aRemainingDurability, aQuality, aPlayer, aChatReturn, aPlayerInventory, aSneaking, aStack, aSide, aHitX, aHitY, aHitZ);
        if (rReturn > 0) return rReturn;
        if (isClientSide()) return 0;
        return 0;
    }

    @Override
    public void onMagnifyingGlass(List<String> aChatReturn) {
        MachineControl.of(this).getStatusReport().renderLines(aChatReturn);
        super.onMagnifyingGlass(aChatReturn);
        if(lastFailedPos != null)aChatReturn.add(LH.get(I18nHandler.STRUCTURE_LAST_FAILED_POS)+" "+ lastFailedPos.toString());
    }

    public void onMagnifyingGlass2(List<String> aChatReturn) {
        aChatReturn.add(LH.get(I18nHandler.STRUCTURE_FORMED));
        if(!isComputePowerEnough)aChatReturn.add(LH.get(I18nHandler.COMPUTE_POWER_INSUFFICIENT));
    }


    @Override public byte getDefaultSide() {return SIDE_FRONT;}
    @Override public boolean[] getValidSides() {return SIDES_HORIZONTAL;}
    @Override public String getTileEntityName() {
        return "ktfru.multitileentity.multiblock.fusion.tokamak.exp";
    }

    @CheckStringLayout
    static IStringBaseStructure structure = new LayerStructure(StructureContext.Axis.Y).layerRule("0123456")
            .fixedLayer('0',
                    "         C        ",
                    "         C        ",
                    "         C        ",
                    "    C    C    C   ",
                    "AAA  C   C   C    ",
                    "FFFFFFC  C  C     ",
                    "AAA    C C C      ",
                    "HW      C C       ",
                    " CCCCCCC   CCCCCCC",
                    "HW      C C       ",
                    "AAA    C C C      ",
                    "FFFFFFC  C  C     ",
                    "AAA  C   C   C    ",
                    "    C    C    C   ",
                    "         C        ",
                    "         C        ",
                    "         C        "
                    ).fixedLayer('1',
                    "         B        ",
                    "                  ",
                    "        DDD       ",
                    "    B DDDDDDD B   ",
                    "     DDDDDDDDD    ",
                    "AAA DDDD   DDDD   ",
                    "    DDD  C  DDD   ",
                    "WW DDD  CCC  DDD  ",
                    "HB DDD CC CC DDD B",
                    "WW DDD  CCC  DDD  ",
                    "    DDD  C  DDD   ",
                    "AAA DDDD   DDDD   ",
                    "     DDDDDDDDD    ",
                    "    B DDDDDDD B   ",
                    "        DDD       ",
                    "                  ",
                    "         B        "
                    ).fixedLayer('2',
                    "         B        ",
                    "        DDD       ",
                    "      DD   DD     ",
                    "    BD       DB   ",
                    "    D         D   ",
                    "   D    DDD    D  ",
                    "   D   D C D   D  ",
                    "GGD   D CCC D   D ",
                    "FBD   DCC CCD   DB",
                    "GGD   D CCC D   D ",
                    "   D   D C D   D  ",
                    "   D    DDD    D  ",
                    "    D         D   ",
                    "    BD       DB   ",
                    "      DD   DD     ",
                    "        DDD       ",
                    "         B        "
                    ).fixedLayer('3',
                    "         B        ",
                    "        DDD       ",
                    "      DD   DD     ",
                    "    BD       DB   ",
                    "    D         D   ",
                    "   D    DDD    D  ",
                    "   D   D C D   D  ",
                    "  D   D CCC D   D ",
                    "GBD   DCC CCD   DB",
                    "  D   D CCC D   D ",
                    "   D   D C D   D  ",
                    "   D    DDD    D  ",
                    "    D         D   ",
                    "    BD       DB   ",
                    "      DD   DD     ",
                    "        DDD       ",
                    "         B        "
                    ).fixedLayer('4',
                    "         B        ",
                    "        DDD       ",
                    "      DD   DD     ",
                    "    BD       DB   ",
                    "    D         D   ",
                    "   D    DDD    D  ",
                    "   D   D C D   D  ",
                    "  D   D CCC D   D ",
                    " BD   DCC CCD   DB",
                    "  D   D CCC D   D ",
                    "   D   D C D   D  ",
                    "   D    DDD    D  ",
                    "    D         D   ",
                    "    BD       DB   ",
                    "      DD   DD     ",
                    "        DDD       ",
                    "         B        "
                    ).fixedLayer('5',
                    "         B        ",
                    "                  ",
                    "        DDD       ",
                    "    B DDDDDDD B   ",
                    "     DDDDDDDDD    ",
                    "    DDDD   DDDD   ",
                    "    DDD  C  DDD   ",
                    "   DDD  CCC  DDD  ",
                    " B DDD CC CC DDD B",
                    "   DDD  CCC  DDD  ",
                    "    DDD  C  DDD   ",
                    "    DDDD   DDDD   ",
                    "     DDDDDDDDD    ",
                    "    B DDDDDDD B   ",
                    "        DDD       ",
                    "                  ",
                    "         B        "
                    ).fixedLayer('6',
                    "         C        ",
                    "         C        ",
                    "         C        ",
                    "    C    C    C   ",
                    "     C   C   C    ",
                    "      C  C  C     ",
                    "       C C C      ",
                    "        C C       ",
                    " CCCCCCC   CCCCCCC",
                    "        C C       ",
                    "       C C C      ",
                    "      C  C  C     ",
                    "     C   C   C    ",
                    "    C    C    C   ",
                    "         C        ",
                    "         C        ",
                    "         C        "
            )
            .where('A', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31015, MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN)))
            .where('B', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31017)))
            .where('C', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31016, MultiTileEntityMultiBlockPart.ONLY_ITEM_FLUID_IN)))
            .where('D', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31018)))
            .where('F', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31019, MultiTileEntityMultiBlockPart.ONLY_ITEM_FLUID_IN)))
            .where('G', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31024)))
            .where('H', new ComputePartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18002)))
            .where('W', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18002, MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN)))
            .setOffset(-8,0,0) ;
    @Override
    public boolean checkStructure2(ChunkCoordinates aClickedAt, Entity aPlayer, IInventory aInventory) {
        int tX = xCoord, tY = yCoord, tZ = zCoord;
        if (!worldObj.blockExists(tX, tY, tZ)) return mStructureOkay;
        computeNodesCoord.clear();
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
        openGUI(aPlayer, aSide);
        return true;
    }

    @Override public KortexWorker[] getKortexWorkers() {return kortex == null ? NO_WORKERS : new KortexWorker[]{kortex};}


    @Override public long getProgressValue(byte side) {return kortex == null ? 0 : kortex.mProgress;}
    @Override public long getProgressMax(byte side) {return Math.max(1, kortex == null ? 0 : kortex.mMaxProgress);}


    public final MachineControlComponent control = new MachineControlComponent(this, this::updateClientData);
    @Override public boolean getStateOnOff() {return control.getStateOnOff();}
    @Override public boolean setStateOnOff(boolean on) {control.setStateOnOff(on); markDirty(); return getStateOnOff();}


    @Override public boolean isRunningPossible() {return mCurrentRecipe != null;}
    @Override public boolean isRunning() {return getStateOnOff() && (mState.is(STATE_RUNNING));}


    @Override public List<IWailaInfoProvider> getWailaInfos(List<IWailaInfoProvider> current) {
        current.add(new InfoTank("", "", mTanks));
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


    @Override public MachineStatus getStatusOverride() {
        if (!getStateOnOff() || !mStructureOkay) return null;
        if (mState.is(STATE_ERROR)) return MachineStatus.CUSTOM;
        if (!isComputePowerEnough) return MachineStatus.COMPUTE_INSUFFICIENT;
        if (mState.is(STATE_CHARGING)) return MachineStatus.IGNITION_REQUIRED;
        if (mState.is(STATE_VOID_CHARGING)) return MachineStatus.NO_RECIPE;
        return null;
    }


    @Override public boolean isEnergyCapacitorType(TagData type, byte side) {return type == mEnergyTypeCharging;}
    @Override public Collection<TagData> getEnergyCapacitorTypes(byte side) {return mEnergyTypeCharging.AS_LIST;}
    @Override public long getEnergyStored(TagData type, byte side) {return type == mEnergyTypeCharging ? mEnergyCharged : 0;}
    @Override public long getEnergyCapacity(TagData type, byte side) {return type == mEnergyTypeCharging ? MAX_CHARGE : 0;}
    @Override public String getStatusDetail() {
        if (!getStateOnOff() || !mStructureOkay) return null;
        if (mState.is(STATE_ERROR)) return LH.get(I18nHandler.TOKAMAK_STATUS_ERROR);
        if (!isComputePowerEnough) return String.format(LH.get(I18nHandler.TOKAMAK_STATUS_COMPUTE), computePowerNeeded);
        if (mState.is(STATE_CHARGING)) return String.format(LH.get(I18nHandler.TOKAMAK_STATUS_IGNITION), mEnergyCharged, recipeChargeRequired);
        return null;
    }

}
