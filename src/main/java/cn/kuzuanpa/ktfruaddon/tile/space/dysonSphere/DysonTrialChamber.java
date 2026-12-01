package cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere;

import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import gregapi.data.LH;
import gregapi.fluid.FluidTankGT;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidTank;
import net.minecraftforge.fluids.IFluidHandler;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import java.util.List;

/** Uncrewed stored-gas validation rig, available before residence research. It does not provide a habitable room. */
public final class DysonTrialChamber extends DysonPoweredService implements IFluidHandler {
    private final FluidTankGT gas = new FluidTankGT(16000);
    @Override public String getTileEntityName() {return "ktfru.multitileentity.space.dyson.trialchamber";}
    @Override protected boolean service(DysonProjects projects) {
        if (gas.amount() < 100) return false;
        if (!projects.recordTrial(worldObj, xCoord, yCoord, zCoord, gas.amount())) return false;
        gas.remove(1); return true;
    }
    @Override protected IFluidTank getFluidTankFillable2(byte side, FluidStack fluid) {
        return fluid != null && ("oxygen".equals(fluid.getFluid().getName()) || "air".equals(fluid.getFluid().getName())) && gas.fill(fluid, false) > 0 ? gas : null;
    }
    @Override protected IFluidTank getFluidTankDrainable2(byte side, FluidStack fluid) {return gas;}
    @Override protected IFluidTank[] getFluidTanks2(byte side) {return new IFluidTank[]{gas};}
    @Override public void updateTanks() {super.updateTanks(); markDirty();}
    @Override public void readFromNBT2(NBTTagCompound tag) {super.readFromNBT2(tag); gas.readFromNBT(tag, "dysonGas");}
    @Override public void writeToNBT2(NBTTagCompound tag) {super.writeToNBT2(tag); gas.writeToNBT(tag, "dysonGas");}
    @Override public NBTTagCompound getWailaNBT(TileEntity tile, NBTTagCompound tag) {super.getWailaNBT(tile, tag); tag.setLong("dysonGas", gas.amount()); return tag;}
    @Override public List<String> getWailaBody(List<String> tips, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        super.getWailaBody(tips, accessor, config); tips.add(String.format(LH.get("ktfru.dyson.chamber.gas"), accessor.getNBTData().getLong("dysonGas"))); return tips;
    }
    @Override public void addToolTips(List<String> lines, ItemStack stack, boolean debug) {super.addToolTips(lines, stack, debug); lines.add(LH.get("ktfru.dyson.chamber.tooltip"));}
}
