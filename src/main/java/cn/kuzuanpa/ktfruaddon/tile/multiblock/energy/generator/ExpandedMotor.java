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


package cn.kuzuanpa.ktfruaddon.tile.multiblock.energy.generator;

import cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler;
import cn.kuzuanpa.ktfruaddon.api.recipe.IKortexHandler;
import cn.kuzuanpa.ktfruaddon.api.recipe.KortexWorker;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.IMeterDetectable;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.IMachineMeter;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineMeterComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import cn.kuzuanpa.ktfruaddon.api.tile.util.kTileNBT;
import gregapi.block.multitileentity.IMultiTileEntity;
import gregapi.code.TagData;
import gregapi.data.FM;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.fluid.FluidTankGT;
import gregapi.gui.ContainerClientDefault;
import gregapi.gui.ContainerCommonDefault;
import gregapi.network.INetworkHandler;
import gregapi.network.IPacket;
import gregapi.old.Textures;
import gregapi.recipes.Recipe;
import gregapi.render.BlockTextureDefault;
import gregapi.render.IIconContainer;
import gregapi.render.ITexture;
import gregapi.tileentity.ITileEntityUnloadable;
import gregapi.tileentity.data.ITileEntityProgress;
import gregapi.tileentity.energy.ITileEntityEnergy;
import gregapi.tileentity.energy.ITileEntityEnergyDataCapacitor;
import gregapi.tileentity.machines.ITileEntitySwitchableOnOff;
import gregapi.tileentity.multiblocks.*;
import gregapi.util.UT;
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
import net.minecraftforge.fluids.IFluidHandler;
import net.minecraftforge.fluids.IFluidTank;
import zmaster587.libVulpes.items.ItemProjector;

import java.util.Collection;
import java.util.List;

import static gregapi.data.CS.*;

public class ExpandedMotor extends TileEntityBase10MultiBlockBase implements IMultiBlockFluidHandler,IMultiBlockEnergy, IFluidHandler, ITileEntitySwitchableOnOff, IMultiBlockInventory, IMultiTileEntity.IMTE_SyncDataByte, IKortexHandler, IMachineStatus, ITileEntityProgress, IWailaTile, ITileEntityEnergyDataCapacitor, IMultiBlockEnergyDataCapacitor, IMachineMeter, ITileEntityEnergy {
	public short mTurbineWalls = 18022;
	public long mEnergyStored=0,mRate=0,mRateMax=0, mAmpere = 0;
	public boolean mActive=false,mForcedStopped=false;
	public static final IIconContainer mTextureActive   = new Textures.BlockIcons.CustomIcon("machines/multiblockmains/ktfru/expanded_motor/rotor_active");
	public static final IIconContainer mTextureInactive = new Textures.BlockIcons.CustomIcon("machines/multiblockmains/ktfru/expanded_motor/rotor");
	protected TagData mEnergyTypeEmitted= TD.Energy.RU;

	public FluidTankGT mInputTank = new FluidTankGT(), mTanksOutput[] = new FluidTankGT[] {new FluidTankGT(), new FluidTankGT(), new FluidTankGT()};
	public FluidTankGT[] mTanks = new FluidTankGT[] {mInputTank, mTanksOutput[0], mTanksOutput[1], mTanksOutput[2]};
	/** Recipe core; burning one batch of fuel converts straight into this machine's energy and output tanks. */
	public KortexWorker kortex;

	@Override
	public void readFromNBT2(NBTTagCompound aNBT) {
        mForcedStopped = aNBT.getBoolean(gregapi.data.CS.NBT_STOPPED);
		super.readFromNBT2(aNBT);

		if (aNBT.hasKey(NBT_DESIGN)) mTurbineWalls = aNBT.getShort(NBT_DESIGN);
		if (aNBT.hasKey(NBT_OUTPUT)) mRate = aNBT.getLong(NBT_OUTPUT);
		if (aNBT.hasKey(NBT_OUTPUT_MAX)) mRateMax = aNBT.getLong(NBT_OUTPUT_MAX);
		else mRateMax=mRate;
		if (aNBT.hasKey(kTileNBT.MAX_AMPERE)) mAmpere = aNBT.getLong(kTileNBT.MAX_AMPERE);
		if (aNBT.hasKey(NBT_ENERGY)) mEnergyStored = aNBT.getLong(NBT_ENERGY);
		Recipe.RecipeMap mRecipes = FM.Gas;
		if (aNBT.hasKey(NBT_FUELMAP)) mRecipes = Recipe.RecipeMap.RECIPE_MAPS.get(aNBT.getString(NBT_FUELMAP));
		boolean kRegistry = false;
		if (aNBT.hasKey("ktfru.use.kRegistry")) kRegistry = true;
		for (int i = 0; i < mTanksOutput.length; i++) mTanksOutput[i].readFromNBT(aNBT, NBT_TANK+"."+i).setCapacity(mRateMax*16);
		mInputTank.readFromNBT(aNBT, NBT_TANK).setCapacity(mRateMax*4);
		kortex = new KortexWorker(this, 0, mRecipes, true);
		kortex.fluidInputs[0].setCapacity(mInputTank.capacity());
		kortex.readFromNBT(aNBT);
		structure = createLayout(kRegistry);
	}

	@CheckStringLayout
	private IStringBaseStructure createLayout(boolean kRegistry) {
		return new LayerStructure(StructureContext.Axis.Y).layerRule("AB")
				.fixedLayer('A',
						"AAA",
						"AAA"
				).fixedLayer('B',
						"AAA",
						"AAA"
				)
				.where('A', new PartPredicate(new TileDesc(kRegistry?GTTileEntityRegistry.ktfruaddon:GTTileEntityRegistry.gregtech, mTurbineWalls, MultiTileEntityMultiBlockPart.ONLY_ITEM_FLUID_ENERGY)))
				.setOffset(0,0,0) ;
	}
	@Override
	public void writeToNBT2(NBTTagCompound aNBT) {
        aNBT.setBoolean(gregapi.data.CS.NBT_STOPPED, mForcedStopped);
		super.writeToNBT2(aNBT);
		UT.NBT.setNumber(aNBT, NBT_ENERGY, mEnergyStored);
		for (int i = 0; i < mTanksOutput.length; i++) mTanksOutput[i].writeToNBT(aNBT, NBT_TANK+"."+i);
		mInputTank.writeToNBT(aNBT, NBT_TANK);
		kortex.writeToNBT(aNBT);
	}
	//Structure
	ChunkCoordinates lastFailedPos=null;
	IStringBaseStructure structure;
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
	public boolean allowCovers(byte aSide) {
		return aSide != mFacing;
	}

	@Override
	public boolean isInsideStructure(int aX, int aY, int aZ) {
		return structure.isInsideStructure(this, mFacing, aX, aY, aZ);
	}
	
	@Override
	public int getRenderPasses2(Block aBlock, boolean[] aShouldSideBeRendered) {
		return mStructureOkay ? 2 : 1;
	}
	
	@Override
	public ITexture getTexture2(Block aBlock, int aRenderPass, byte aSide, boolean[] aShouldSideBeRendered) {
		return aRenderPass == 0 ? super.getTexture2(aBlock, aRenderPass, aSide, aShouldSideBeRendered) : aSide != mFacing ? null : BlockTextureDefault.get(mActive ? mTextureActive : mTextureInactive);
	}


	public void onTick2(long aTimer, boolean aIsServerSide) {
		super.onTick2(aTimer, aIsServerSide);
		if (!aIsServerSide)return;
		if(!mStructureOkay || mForcedStopped) {setActive(false); return;}
		updateClientData();

		if(mEnergyStored<0)mEnergyStored=0;
		doConversion(aTimer);
		long ampere = 4;
		if(mEnergyStored >= mRate*ampere){
			setActive(true);
			long consumed = meter.insertEnergyInto(mEnergyTypeEmitted, getEmittingSide(), Math.min(mRate,mEnergyStored), ampere, this, getEmittingTileEntity());
			mEnergyStored-= (long) (mRate*consumed);
		}else setActive(false);
	}

	public void doConversion(long aTimer) {
		if (mForcedStopped) return;
		// The buffered energy headroom is the worker's energy budget, so one run only burns what still fits.
		kortex.mEnergyStored = 0;
		kortex.mEnergyCapacity = Math.max(0, mRate * mAmpere - mEnergyStored);
		kortex.run();
		kortex.mEnergyStored = 0;
		if (mEnergyStored < 0) mEnergyStored = 0;
	}

	// Recipe bridge
	@Override
	public int getMaxParallel(int aKortexID, long aEUT, long aDuration) {
		if (aEUT >= 0 || aDuration <= 0) return 0;
		Recipe tRecipe = kortex.findRecipe();
		if (tRecipe == null) return 0;
		long tMax = Integer.MAX_VALUE;
		for (int i = 0; i < tRecipe.mFluidOutputs.length && i < kortex.fluidOutputs.length; i++) {
			FluidStack tOutput = tRecipe.mFluidOutputs[i];
			if (tOutput == null || tOutput.amount <= 0) continue;
			FluidTankGT tTarget = mTanksOutput[i];
			if (!tTarget.isEmpty() && !tTarget.contains(tOutput)) return 0;
			tMax = Math.min(tMax, (tTarget.capacity() - tTarget.amount()) / tOutput.amount);
		}
		return (int) Math.min(tMax, Integer.MAX_VALUE);
	}

	@Override
	public void receiveOutputs(FluidTankGT[] fluidTanks, ItemStack[] items) {
		for (int i = 0; i < fluidTanks.length && i < mTanksOutput.length; i++) transferFluid(fluidTanks[i], mTanksOutput[i]);
		mEnergyStored += kortex.mEnergyStored;
		kortex.mEnergyStored = 0;
	}

	private static void transferFluid(FluidTankGT aFrom, FluidTankGT aTo) {
		if (aFrom == null || aTo == null || !aFrom.has()) return;
		int tMoved = aTo.fill(aFrom.get(aFrom.amount()), T);
		if (tMoved > 0) aFrom.remove(tMoved);
	}

	public ITileEntityUnloadable mEmittingTo = null;

	public TileEntity getEmittingTileEntity() {if (mEmittingTo == null || mEmittingTo.isDead()) {mEmittingTo = null; TileEntity tTileEntity = getTileEntityAtSideAndDistance(OPOS[mFacing], 3); if (tTileEntity instanceof ITileEntityUnloadable) mEmittingTo = (ITileEntityUnloadable)tTileEntity;} return mEmittingTo == null ? this : (TileEntity) mEmittingTo;}
	public byte getEmittingSide() {return mFacing;}

	@Override public byte getDefaultSide() {return SIDE_FRONT;}
	@Override public boolean[] getValidSides() {return SIDES_VALID;}
	
	@Override public boolean isEnergyType                   (TagData aEnergyType, byte aSide, boolean aEmitting) {return aEmitting && mEnergyTypeEmitted.equals(aEnergyType);}
	@Override public boolean isEnergyAcceptingFrom          (TagData aEnergyType, byte aSide, boolean aTheoretical) {return F;}

	@Override public boolean isEnergyEmittingTo(TagData aEnergyType, byte aSide, boolean aTheoretical) {return isEnergyType(aEnergyType, aSide, T);}

	@Override public boolean canDrop(int aInventorySlot) {return T;}
	@Override
	public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
		if (kortex != null) kortex.addOverclockingToolTip(aList);
		aList.add((LH.Chat.RED + LH.get("gt.lang.energy.output") + ": " + LH.Chat.WHITE + this.mRate + " " + LH.Chat.WHITE +(mRateMax > mRate ?"(up to "+mRateMax+" )":"") + mEnergyTypeEmitted.getLocalisedChatNameShort()+ LH.Chat.WHITE+"/A * "+ LH.Chat.CYAN + mAmpere +"A/t"));
		aList.add(LH.Chat.GRAY+ LH.get(LH.TOOL_TO_TOGGLE_SCREWDRIVER));
		super.addToolTips(aList, aStack, aF3_H);
	}

	@Override
	public long onToolClick2(String aTool, long aRemainingDurability, long aQuality, Entity aPlayer, List<String> aChatReturn, IInventory aPlayerInventory, boolean aSneaking, ItemStack aStack, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && MachineControl.of(this).handleMeterTool(aTool, aChatReturn)) return 1;
		if (aTool.equals(TOOL_plunger)) {
			if (mTanksOutput[0].has()) return GarbageGT.trash(mTanksOutput[0]);
			if (mTanksOutput[1].has()) return GarbageGT.trash(mTanksOutput[1]);
			if (mTanksOutput[2].has()) return GarbageGT.trash(mTanksOutput[2]);
			return GarbageGT.trash(mInputTank);
		}
		return super.onToolClick2(aTool, aRemainingDurability, aQuality, aPlayer, aChatReturn, aPlayerInventory, aSneaking, aStack, aSide, aHitX, aHitY, aHitZ);
	}

	@Override public Object getGUIClient2(int aGUIID, EntityPlayer aPlayer) {
		return new ContainerClientDefault(aPlayer.inventory, this, aGUIID);
	}
	@Override public Object getGUIServer2(int aGUIID, EntityPlayer aPlayer) {
		return new ContainerCommonDefault(aPlayer.inventory, this, aGUIID);
	}

	@Override public long getEnergySizeOutputRecommended(TagData aEnergyType, byte aSide) {return mRate;}
	@Override public long getEnergySizeOutputMin(TagData aEnergyType, byte aSide) {return mRate;}
	@Override public long getEnergySizeOutputMax(TagData aEnergyType, byte aSide) {return mRateMax;}
	@Override public Collection<TagData> getEnergyTypes(byte aSide) {return mEnergyTypeEmitted.AS_LIST;}

	@Override
	public boolean setStateOnOff(boolean b) {
		this.mForcedStopped=!b;
		if(mActive)setActive(!mForcedStopped);
		return b;
	}

	@Override
	public boolean getStateOnOff() {return !mForcedStopped;}

	public void setActive(boolean active) {
		boolean isStateChanged = mActive != active;
		this.mActive = active;
		if(isStateChanged) updateClientData();
	}

	@Override protected IFluidTank getFluidTankFillable2(byte aSide, FluidStack aFluidToFill) {return !mForcedStopped && kortex.recipeMap.containsInput(aFluidToFill, this, NI) ? kortex.fluidInputs[0] : null;}
	@Override protected IFluidTank[] getFluidTanks2(byte aSide) {return mTanks;}

	@Override
	protected IFluidTank getFluidTankDrainable2(byte aSide, FluidStack aFluidToDrain) {
		if (aFluidToDrain == null) {
			for (int i=0,j; i < mTanksOutput.length; i++) if (mTanksOutput[j = ((int)(SERVER_TIME/20)+i) % mTanksOutput.length].has()) return mTanksOutput[j];
		} else {
			for (int i = 0; i < mTanksOutput.length; i++) if (mTanksOutput[i].contains(aFluidToDrain)) return mTanksOutput[i];
		}
		return null;
	}
	@Override
	public String getTileEntityName() {
		return "ktfru.multitileentity.multiblock.motor.expanded";
	}

	public IPacket getClientDataPacket(boolean aSendAll) {
		return aSendAll ? this.getClientDataPacketByteArray(aSendAll, (byte) UT.Code.getR(this.mRGBa), (byte) UT.Code.getG(this.mRGBa), (byte) UT.Code.getB(this.mRGBa), this.getVisualData(), this.getDirectionData(), (byte)(mActive?1:0)) : this.getClientDataPacketByte(aSendAll, this.getVisualData());
	}
	public boolean receiveDataByteArray(byte[] aData, INetworkHandler aNetworkHandler){
		super.receiveDataByteArray(aData,aNetworkHandler);
		mActive=aData[5]==1;
		return true;
	}

    @Override public void onMagnifyingGlass(List<String> aChatReturn) {
        super.onMagnifyingGlass(aChatReturn);
        MachineControl.of(this).getStatusReport().renderLines(aChatReturn);
    }


    @Override public KortexWorker[] getKortexWorkers() {return kortex == null ? NO_WORKERS : new KortexWorker[]{kortex};}


    @Override public long getProgressValue(byte side) {return kortex == null ? 0 : kortex.mProgress;}
    @Override public long getProgressMax(byte side) {return Math.max(1, kortex == null ? 0 : kortex.mMaxProgress);}


    @Override public boolean isEnergyCapacitorType(TagData type, byte side) {return type == mEnergyTypeEmitted;}
    @Override public Collection<TagData> getEnergyCapacitorTypes(byte side) {return mEnergyTypeEmitted.AS_LIST;}
    @Override public long getEnergyStored(TagData type, byte side) {return isEnergyCapacitorType(type, side) ? mEnergyStored : 0;}
    @Override public long getEnergyCapacity(TagData type, byte side) {return isEnergyCapacitorType(type, side) ? mRate * mAmpere : 0;}


    @Override public List<IWailaInfoProvider> getWailaInfos(List<IWailaInfoProvider> current) {
        current.add(new InfoTank("", "", kortex.fluidInputs[0]));
        return current;
    }


    protected final MachineMeterComponent meter = new MachineMeterComponent(this);
    @Override public IMeterDetectable.MeterData[] getMeterReceived() {return meter.getMeterReceived();}
    @Override public IMeterDetectable.MeterData[] getMeterEmitted() {return meter.getMeterEmitted();}


    @Override public boolean isRunningPossible() {return mEnergyStored > 0 || IMachineStatus.super.isRunningPossible();}
    @Override public boolean isRunning() {return getStateOnOff() && mActive;}
    @Override public boolean isProcessing() {return isRunning() && meter.getMeterEmitted().length > 0;}
    @Override public boolean isPowerSaving() {return isRunning() && !isProcessing();}

}
