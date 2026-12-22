/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.tile.multiblock.machine;

import cn.kuzuanpa.ktfruaddon.api.recipe.ExtractionMode;
import cn.kuzuanpa.ktfruaddon.api.recipe.FieldProcess;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputePower;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.tileentity.energy.ITileEntityEnergy;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static cn.kuzuanpa.ktfruaddon.api.recipe.ExtractionMode.WARMUP;
import static gregapi.data.CS.*;

/** One paid stabilization period per sample. A delivered packet, not elapsed time, advances GT progress. */
public class ZeroPointExtractor extends FieldMachine {
    private ExtractionMode mode;
    private int stableTicks;
    private TileEntity outlet;

    @Override
    protected Map<ComputePower, Long> requirements(long qu) {
        return qu == FieldProcess.HIGH_DRIVE ? FieldProcess.HIGH_CONTROL : process().compute;
    }

    @Override public void loseField() {stableTicks = 0;}

    @Override public void onProcessStarted() {loseField();}

    @Override public String getStatusDetail() {
        if (getStatusOverride() == MachineStatus.OUTPUT_BLOCKED_ENERGY) return LH.get("ktfru.field.waiting_load");
        return super.getStatusDetail();
    }

    @Override
    protected boolean hasLoad(long qu) {
        if (mMaxProgress <= 0) mode = ExtractionMode.forPacket(mLastRecipe.mSpecialValue);
        if (mode == null || mode.drive != qu) {
            pause(MachineStatus.MACHINE_LIMITED);
            return false;
        }
        TagData type = mode.energy();
        outlet = getTileEntity(xCoord, yCoord + 1, zCoord);
        TileEntity load = getTileEntity(xCoord + OFFX[mFacing], yCoord + 1, zCoord + OFFZ[mFacing]);
        byte side = OPOS[mFacing];
        if (!(outlet instanceof MultiTileEntityMultiBlockPart)
                || ((MultiTileEntityMultiBlockPart) outlet).getMultiTileEntityID() != 31128
                || ((MultiTileEntityMultiBlockPart) outlet).getTarget(false) != this
                || !(load instanceof ITileEntityEnergy)
                || !((ITileEntityEnergy) load).isEnergyAcceptingFrom(type, side, false)
                || ((ITileEntityEnergy) load).getEnergySizeInputMax(type, side) < mode.packet
                || ((ITileEntityEnergy) load).getEnergySizeInputMin(type, side) > mode.packet) {
            pause(MachineStatus.OUTPUT_BLOCKED_ENERGY);
            return false;
        }
        // A full station is still a valid connection. Do not lock a fresh sample or burn
        // maintenance power while it waits for the next research project.
        if (((ITileEntityEnergy) load).doEnergyInjection(type, side, mode.packet, 1, false) != 1) {
            releaseCompute();
            waiting = MachineStatus.OUTPUT_BLOCKED_ENERGY;
            return false;
        }
        return true;
    }

    @Override
    protected boolean advanceField() {
        if (stableTicks < WARMUP) {
            mEnergy -= mMinEnergy;
            waiting = MachineStatus.READY;
            detail = String.format(LH.get("ktfru.field.warmup"), ++stableTicks, WARMUP);
            return false;
        }
        if (ITileEntityEnergy.Util.emitEnergyToSide(mode.energy(), mFacing, mode.packet, 1, outlet) != 1) {
            releaseCompute();
            waiting = MachineStatus.OUTPUT_BLOCKED_ENERGY;
            return false;
        }
        mEnergyTypeEmitted = mode.energy();
        return true;
    }

    @Override public void onTick2(long timer, boolean server) {
        super.onTick2(timer, server);
        // GT clears the meter after doWork; a paid active tick delivered exactly one packet.
        if (server && mRunning && mode != null) mOutputEnergyLast = mode.packet;
    }

    @Override
    public boolean isEnergyType(MultiTileEntityMultiBlockPart part, TagData type, byte side, boolean emitting) {
        if (!emitting) return super.isEnergyType(part, type, side, false);
        return part.mMode == MultiTileEntityMultiBlockPart.ONLY_ENERGY_OUT && part.getMultiTileEntityID() == 31128 && (type == TD.Energy.QU || type == TD.Energy.TU);
    }

    @Override
    public boolean isEnergyEmittingTo(MultiTileEntityMultiBlockPart part, TagData type, byte side, boolean theoretical) {
        return side == mFacing && isEnergyType(part, type, side, true)
                && (theoretical || !mStopped && mStructureOkay && mMaxProgress > 0 && mode != null && type == mode.energy());
    }

    @Override
    public Collection<TagData> getEnergyTypes(MultiTileEntityMultiBlockPart part, byte side) {
        return part.getMultiTileEntityID() == 31128 ? Arrays.asList(TD.Energy.QU, TD.Energy.TU) : super.getEnergyTypes(part, side);
    }

    @Override public long getEnergySizeOutputMax(TagData type, byte side) {return type == TD.Energy.TU ? ExtractionMode.STRONG_MATTER.packet : ExtractionMode.ETCHED_GOLD.packet;}
    @Override public long getEnergySizeOutputRecommended(TagData type, byte side) {
        return mMaxProgress > 0 && mode != null && type == mode.energy() ? mode.packet : getEnergySizeOutputMax(type, side) / 4;
    }

    @Override public void readFromNBT2(NBTTagCompound nbt) {
        super.readFromNBT2(nbt);
        mode = ExtractionMode.forPacket(nbt.getInteger("field.output"));
        stableTicks = Math.max(0, Math.min(WARMUP, nbt.getInteger("field.stable")));
    }

    @Override public void writeToNBT2(NBTTagCompound nbt) {
        super.writeToNBT2(nbt);
        if (mode != null) nbt.setInteger("field.output", mode.packet);
        nbt.setInteger("field.stable", stableTicks);
    }

    @Override public void addToolTips(List<String> tips, ItemStack stack, boolean detailed) {
        super.addToolTips(tips, stack, detailed);
        tips.add(LH.get("ktfru.field.high"));
        tips.addAll(ComputePower.getDesc(FieldProcess.HIGH_CONTROL));
    }

    @Override public String getTileEntityName() {return "ktfru.multitileentity.zero_point_extractor";}
}
