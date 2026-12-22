/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.tile.machine;

import cn.kuzuanpa.ktfruaddon.api.tile.IMeterDetectable;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.IMachineMeter;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControlComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineMeterComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.old.Textures;
import gregapi.render.BlockTextureDefault;
import gregapi.render.BlockTextureMulti;
import gregapi.render.IIconContainer;
import gregapi.render.ITexture;
import gregapi.tileentity.base.TileEntityBase09FacingSingle;
import gregapi.tileentity.energy.ITileEntityEnergy;
import gregapi.tileentity.energy.ITileEntityEnergyDataCapacitor;
import gregapi.tileentity.machines.ITileEntitySwitchableMode;
import gregapi.tileentity.machines.ITileEntitySwitchableOnOff;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import static gregapi.data.CS.*;

/** Accumulates small optical or electrical inputs and emits one whole, selected QU pulse at the front. */
public final class TunableQuantumEnergizer extends TileEntityBase09FacingSingle implements ITileEntityEnergy,
        ITileEntityEnergyDataCapacitor, ITileEntitySwitchableOnOff, ITileEntitySwitchableMode, IMachineMeter, IMachineStatus, IWailaTile {
    private static final List<TagData> ENERGY_TYPES = Collections.unmodifiableList(Arrays.asList(TD.Energy.LU, TD.Energy.EU, TD.Energy.QU));
    private static final int MAX_MODE = 10;
    private static final long CAPACITY = (4096L << MAX_MODE) * 4 * 2;
    private final MachineControlComponent control = new MachineControlComponent(this, this::updateClientData);
    private final MachineMeterComponent meter = new MachineMeterComponent(this);
    // In quarter-QU so that mixing arbitrary input packet sizes never creates or loses a fraction.
    private long charge, lastEmission = -1;

    @Override public String getTileEntityName() {return "ktfru.multitileentity.tunable_quantum_energizer";}
    @Override public boolean canDrop(int slot) {return false;}
    @Override public byte getDefaultSide() {return SIDE_FRONT;}
    @Override public boolean getStateOnOff() {return control.getStateOnOff();}
    @Override public boolean setStateOnOff(boolean on) {control.setStateOnOff(on); markDirty(); return getStateOnOff();}
    @Override public byte getStateMode() {return control.getStateMode();}
    @Override public byte setStateMode(byte mode) {control.setStateMode((byte) Math.max(0, Math.min(mode, MAX_MODE))); markDirty(); return getStateMode();}
    @Override public byte getVisualData() {return (byte) (getStateMode() | (getStateOnOff() ? 16 : 0));}
    @Override public void setVisualData(byte data) {
        control.applySyncedState((data & 16) != 0);
        control.setStateMode((byte) Math.min(data & 15, MAX_MODE));
    }
    private long packet() {return 4096L << getStateMode();}

    @Override
    public void readFromNBT2(NBTTagCompound tag) {
        super.readFromNBT2(tag);
        control.readFromNBT(tag);
        if (getStateMode() < 0 || getStateMode() > MAX_MODE) control.setStateMode((byte) 0);
        charge = Math.max(0L, Math.min(CAPACITY, tag.getLong(NBT_ENERGY)));
    }

    @Override
    public void writeToNBT2(NBTTagCompound tag) {
        super.writeToNBT2(tag);
        control.writeToNBT(tag);
        tag.setLong(NBT_ENERGY, charge);
    }

    // Share the output budget between active emission and external extraction.
    @Override
    public void onTick2(long timer, boolean server) {
        super.onTick2(timer, server);
        if (!server || !isEnergyEmittingTo(TD.Energy.QU, mFacing, false)) return;
        long pulse = packet();
        if (meter.emitEnergyToSide(TD.Energy.QU, mFacing, pulse, 1, this) > 0) spendPulse(pulse);
    }

    private void spendPulse(long pulse) {
        charge -= pulse * 4;
        lastEmission = worldObj.getTotalWorldTime();
        markDirty();
    }

    @Override public Collection<TagData> getEnergyTypes(byte side) {return ENERGY_TYPES;}
    @Override public boolean isEnergyType(TagData type, byte side, boolean emitting) {
        return emitting ? type == TD.Energy.QU && (side == SIDE_ANY || side == mFacing)
                : (type == TD.Energy.LU || type == TD.Energy.EU) && side != mFacing;
    }
    @Override public boolean isEnergyAcceptingFrom(TagData type, byte side, boolean theoretical) {
        return isEnergyType(type, side, false) && (theoretical || getStateOnOff() && charge < CAPACITY);
    }
    @Override public boolean isEnergyEmittingTo(TagData type, byte side, boolean theoretical) {
        return isEnergyType(type, side, true) && (theoretical || getStateOnOff() && isRunningPossible()
                && worldObj != null && worldObj.getTotalWorldTime() != lastEmission);
    }
    @Override public long getEnergySizeInputMin(TagData type, byte side) {return 1;}
    @Override public long getEnergySizeInputRecommended(TagData type, byte side) {return type == TD.Energy.LU ? 256 : 131072;}
    @Override public long getEnergySizeInputMax(TagData type, byte side) {return type == TD.Energy.LU ? CAPACITY / 4 : CAPACITY / 2;}
    @Override public long getEnergySizeOutputMin(TagData type, byte side) {return packet();}
    @Override public long getEnergySizeOutputRecommended(TagData type, byte side) {return packet();}
    @Override public long getEnergySizeOutputMax(TagData type, byte side) {return packet();}
    @Override public long getEnergyStored(TagData type, byte side) {return type == TD.Energy.QU ? charge / 4 : 0;}
    @Override public long getEnergyCapacity(TagData type, byte side) {return type == TD.Energy.QU ? CAPACITY / 4 : 0;}
    @Override public boolean isEnergyCapacitorType(TagData type, byte side) {return type == TD.Energy.QU;}
    @Override public Collection<TagData> getEnergyCapacitorTypes(byte side) {return TD.Energy.QU.AS_LIST;}

    @Override public long getEnergyDemanded(TagData type, byte side, long size) {return doInject(type, side, size, Long.MAX_VALUE, false);}
    @Override public long getEnergyOffered(TagData type, byte side, long size) {return doExtract(type, side, size, 1, false);}

    @Override
    public long doInject(TagData type, byte side, long size, long amount, boolean commit) {
        if (!isEnergyAcceptingFrom(type, side, false) || size <= 0 || size > getEnergySizeInputMax(type, side) || amount <= 0) return 0;
        long converted = size * (type == TD.Energy.LU ? 2 : 1);
        long accepted = Math.min(amount, (CAPACITY - charge) / converted);
        if (commit && accepted > 0) {
            charge += accepted * converted;
            meter.received(type, size, accepted);
            markDirty();
        }
        return accepted;
    }

    @Override
    public long doExtract(TagData type, byte side, long size, long amount, boolean commit) {
        if (!isEnergyEmittingTo(type, side, false) || size != packet() || amount <= 0) return 0;
        if (commit) {
            spendPulse(size);
            meter.emitted(type, size, 1);
        }
        return 1;
    }

    // Control and diagnostics
    @Override public boolean isRunningPossible() {return charge >= packet() * 4;}
    @Override public boolean isRunning() {return getStateOnOff() && worldObj != null && lastEmission >= 0 && worldObj.getTotalWorldTime() == lastEmission;}
    @Override public boolean isSuccess() {return isRunning();}
    @Override public IMeterDetectable.MeterData[] getMeterReceived() {return meter.getMeterReceived();}
    @Override public IMeterDetectable.MeterData[] getMeterEmitted() {return meter.getMeterEmitted();}
    @Override public MachineStatus getStatusOverride() {
        if (!getStateOnOff() || isRunning()) return null;
        return isRunningPossible() ? MachineStatus.OUTPUT_BLOCKED_ENERGY : MachineStatus.ENERGY_SHORTAGE;
    }
    @Override public String getStatusDetail() {return String.format(LH.get("ktfru.energizer.output"), packet());}
    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float x, float y, float z) {
        return isServerSide() && MachineControl.onFishRightClick(this, player);
    }

    @Override
    public long onToolClick2(String tool, long durability, long quality, Entity player, List<String> lines,
                             IInventory inventory, boolean sneaking, ItemStack stack, byte side, float x, float y, float z) {
        if (!isServerSide()) return 0;
        if (TOOL_screwdriver.equals(tool)) {
            setStateMode((byte) ((getStateMode() + (sneaking ? MAX_MODE : 1)) % (MAX_MODE + 1)));
            if (lines != null) lines.add(getStatusDetail());
            return 1000;
        }
        if (lines != null && MachineControl.of(this).handleMeterTool(tool, lines)) return 1;
        if (lines != null && TOOL_magnifyingglass.equals(tool)) {
            MachineControl.of(this).getStatusReport().renderLines(lines);
            return 1;
        }
        return super.onToolClick2(tool, durability, quality, player, lines, inventory, sneaking, stack, side, x, y, z);
    }

    @Override public void addToolTips(List<String> tips, ItemStack stack, boolean advanced) {
        super.addToolTips(tips, stack, advanced);
        tips.add(LH.get("ktfru.energizer.input"));
        tips.add(LH.get("ktfru.energizer.mode"));
    }

    private static final IIconContainer BASE = new Textures.BlockIcons.CustomIcon("machines/dyson/base");
    private static final IIconContainer PORT = new Textures.BlockIcons.CustomIcon("machines/dyson/port");
    @Override public ITexture getTexture2(Block block, int pass, byte side, boolean[] visible) {
        if (!visible[side]) return null;
        ITexture base = BlockTextureDefault.get(BASE, mRGBa);
        return side == mFacing ? BlockTextureMulti.get(base, BlockTextureDefault.get(PORT, 0xC983FF)) : base;
    }
}
