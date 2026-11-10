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
import cn.kuzuanpa.ktfruaddon.api.material.prefix.prefixList;
import cn.kuzuanpa.ktfruaddon.api.recipe.IKortexHandler;
import cn.kuzuanpa.ktfruaddon.api.recipe.KortexWorker;
import cn.kuzuanpa.ktfruaddon.api.recipe.recipeMaps;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.item.items.itemTurbine;
import gregapi.block.multitileentity.MultiTileEntityRegistry;
import gregapi.data.FL;
import gregapi.data.LH;
import gregapi.data.LH.Chat;
import gregapi.fluid.FluidTankGT;
import gregapi.oredict.OreDictMaterial;
import gregapi.tileentity.data.ITileEntityProgress;
import gregapi.util.ST;
import gregapi.util.UT;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidTank;

import java.util.List;

import static gregapi.data.CS.*;

public class MultiTileEntityLargeTurbineSteam extends MultiTileEntityLargeTurbine implements IKortexHandler, IMachineStatus, ITileEntityProgress {
	public static final int STEAM_PER_WATER = 170;
	public FluidTankGT[] mTanks = new FluidTankGT[] {new FluidTankGT(), new FluidTankGT()};
	/** Recipe core; one run turns 170 mB steam into 1 mB distilled water and 85 RU. */
	public KortexWorker kortex;
	public IWailaInfoProvider tankInfoInput = new InfoTank(LH.get(I18nHandler.INPUT), "", ZL_FT);
	public IWailaInfoProvider tankInfoOutput = new InfoTank(LH.get(I18nHandler.OUTPUT), "", mTanks[1]);
	
	@Override
	public void readFromNBT2(NBTTagCompound aNBT) {
		super.readFromNBT2(aNBT);
		for (int i = 0; i < mTanks.length; i++) mTanks[i].readFromNBT(aNBT, NBT_TANK+"."+i);
		mTanks[0].setCapacity(mRateMax*200);
		mTanks[1].setCapacity(mRateMax*4);
		kortex = new KortexWorker(this, 0, recipeMaps.SteamTurbine, true);
		kortex.fluidInputs[0].setCapacity(mRateMax*200);
		tankInfoInput = new InfoTank(LH.get(I18nHandler.INPUT), "", kortex.fluidInputs);
		kortex.readFromNBT(aNBT);
	}
	
	@Override
	public void writeToNBT2(NBTTagCompound aNBT) {
		super.writeToNBT2(aNBT);
		for (int i = 0; i < mTanks.length; i++) mTanks[i].writeToNBT(aNBT, NBT_TANK+"."+i);
		kortex.writeToNBT(aNBT);
	}
	
	static {
		LH.add("gt.tooltip.multiblock.steamturbine.1", "3x3x4 of 35 ");
		LH.add("gt.tooltip.multiblock.steamturbine.2", "Main centered on the 3x3 facing outwards");
		LH.add("gt.tooltip.multiblock.steamturbine.3", "Input only possible at frontal 3x3");
		LH.add("gt.tooltip.multiblock.steamturbine.4", "Distilled Water can be pumped out at Bottom Layer");
	}

	@Override
	public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
		if (kortex != null) kortex.addOverclockingToolTip(aList);
		aList.add(Chat.CYAN     + LH.get(LH.STRUCTURE) + ":");

		aList.add(Chat.WHITE    + LH.get("gt.tooltip.multiblock.steamturbine.1") + MultiTileEntityRegistry.getRegistry(getMultiTileEntityRegistryID()).getLocal(mTurbineWalls));
		aList.add(Chat.WHITE    + LH.get("gt.tooltip.multiblock.steamturbine.2"));
		aList.add(Chat.WHITE    + LH.get("gt.tooltip.multiblock.steamturbine.3"));
		aList.add(Chat.WHITE    + LH.get("gt.tooltip.multiblock.steamturbine.4"));
		super.addToolTips(aList, aStack, aF3_H);
	}

	@Override
	public long onToolClick2(String aTool, long aRemainingDurability, long aQuality, Entity aPlayer, List<String> aChatReturn, IInventory aPlayerInventory, boolean aSneaking, ItemStack aStack, byte aSide, float aHitX, float aHitY, float aHitZ) {
		long rReturn = super.onToolClick2(aTool, aRemainingDurability, aQuality, aPlayer, aChatReturn, aPlayerInventory, aSneaking, aStack, aSide, aHitX, aHitY, aHitZ);
		if (rReturn > 0) return rReturn;
		
		if (isClientSide()) return 0;
		
		if (aTool.equals(TOOL_plunger)) {
			if (mTanks[0].has()) return GarbageGT.trash(mTanks[0]);
			return GarbageGT.trash(mTanks[1]);
		}
		
		return 0;
	}
	
	@Override
	public void doConversion(long aTimer) {
		if (!mForcedStopped) {
			// The turbine only pays for as much steam as its rate can turn into energy this tick.
			kortex.mEnergyCapacity = (long) (mOverclock? mRate*mTurbineEfficiency : mRate*Math.min(mTurbineEfficiency,2));
			kortex.run();
		}
	}

	// Recipe bridge
	@Override
	public void onRecipeFinish(int aKortexID, long aEUT, long aDuration, long aParallel) {
		long tSteam = aParallel * STEAM_PER_WATER;
		damageTurbine((long) -(tSteam / (mOverclock?0.25F:2)), TURBINE_STEAM);
		if (isTurbineAboutToBreak && getRandomNumber(20) == 1) UT.Sounds.send(worldObj, SFX.IC_MACHINE_INTERRUPT, 1, 1, getCoords());
	}

	@Override
	public void receiveOutputs(FluidTankGT[] fluidTanks, ItemStack[] items) {
		for (FluidTankGT tank : fluidTanks) if (tank.has()) {
			if (mTanks[1].fillAll(tank.get())) tank.setEmpty();
		}
		mEnergyStored += kortex.mEnergyStored;
		kortex.mEnergyStored = 0;
	}
	@Override
	public void transformTurbineItem() {
		int meta = slot(0).getItemDamage();
		mTurbineDurability = itemTurbine.getTurbineDurability(OreDictMaterial.get(meta));
		mTurbineEfficiency = itemTurbine.getTurbineEfficiency(OreDictMaterial.get(meta));
		usingCheckedTurbine=prefixList.turbineLargeSteamChecked.contains(slot(0));
		ST.set(slot(0), prefixList.turbineLargeSteamDamaged.mat(OreDictMaterial.get(meta),1));
	}
	@Override protected IFluidTank getFluidTankFillable2(byte aSide, FluidStack aFluidToFill) {return !mForcedStopped && FL.steam(aFluidToFill) ? kortex.fluidInputs[0] : null;}
	@Override protected IFluidTank getFluidTankDrainable2(byte aSide, FluidStack aFluidToDrain) {return mTanks[1];}
	@Override protected IFluidTank[] getFluidTanks2(byte aSide) {return mTanks;}


	@Override public boolean getStateRunningPossible() {return super.getStateRunningPossible() && !kortex.fluidInputs[0].isEmpty();}

	@Override
	public boolean isItemValidForSlot(int aSlot, ItemStack aStack) {
		return super.isItemValidForSlot(aSlot, aStack) && (prefixList.turbineLargeSteam.contains(aStack) || prefixList.turbineLargeSteamChecked.contains(aStack));
	}

	@Override
	public List<IWailaInfoProvider> getWailaInfos(List<IWailaInfoProvider> current) {
		super.getWailaInfos(current);
		current.add(tankInfoInput);
		current.add(tankInfoOutput);
		return current;
	}
	@Override public String getTileEntityName() {return "ktfru.multitileentity.multiblock.turbine.steam";}

    @Override public KortexWorker[] getKortexWorkers() {return kortex == null ? NO_WORKERS : new KortexWorker[]{kortex};}


    @Override public long getProgressValue(byte side) {return kortex == null ? 0 : kortex.mProgress;}
    @Override public long getProgressMax(byte side) {return Math.max(1, kortex == null ? 0 : kortex.mMaxProgress);}

}
