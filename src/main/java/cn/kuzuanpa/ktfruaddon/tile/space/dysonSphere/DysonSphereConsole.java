package cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere;

import cn.kuzuanpa.ktfruaddon.api.tile.IResearchDatabase;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
import cn.kuzuanpa.ktfruaddon.client.gui.ContainerClientDysonSphereConsole;
import cn.kuzuanpa.ktfruaddon.client.gui.ContainerCommonDysonSphereConsole;
import net.minecraft.entity.player.EntityPlayer;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonResearch;
import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.old.Textures;
import gregapi.render.IIconContainer;
import gregapi.tileentity.data.ITileEntityProgress;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.util.UUID;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.readUuid;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.writeUuid;

import java.util.List;

import static gregapi.data.CS.SIDE_ANY;

public final class DysonSphereConsole extends DysonNodeStation implements ITileEntityProgress {
    private static final IIconContainer FRONT = new Textures.BlockIcons.CustomIcon("machines/dyson/console");
    private int progress = -1, chargedBatch, progressTotal = DysonProjects.assemblyTotal();
    private UUID chargedBuild;
    private boolean pendingSave;
    private boolean success;
    private DysonProjects.AssemblyState state;

    @Override public boolean isAssembly() {return true;}
    @Override protected IIconContainer frontTexture() {return FRONT;}
    @Override public String getTileEntityName() {return "ktfru.multitileentity.space.dyson.console";}
    @Override protected long capacity() {return 16384;}

    @Override public Object getGUIServer2(int id, EntityPlayer player) {
        return new ContainerCommonDysonSphereConsole(player.inventory, this, id);
    }

    @Override public Object getGUIClient2(int id, EntityPlayer player) {
        return new ContainerClientDysonSphereConsole(player.inventory, this, id);
    }

    public void writeAssemblyStatus(DysonProjects projects, int target, NBTTagCompound status) {
        boolean local = target == localStar();
        boolean bound = local && station != null && target == star;
        projects.writeAssemblyStatus(target, bound ? station : null, status);
        status.setBoolean("local", local);
        status.setBoolean("bound", bound);
        status.setBoolean("operations", local && IResearchDatabase.isResearchUnlockedAdjacent(this, DysonResearch.OPERATIONS));
        if (local) status.setLong("energy", energy);
        if (bound && state != null) status.setString("state", state.name().toLowerCase(java.util.Locale.ROOT));
    }

    @Override public void onTick2(long timer, boolean server) {
        super.onTick2(timer, server);
        if (!server) return;
        DysonProjects projects = projects();
        ready = running = success = false;
        if (projects == null || station == null || !getStateOnOff() || !projects.isReady() || localStar() != star) {
            progress = -1;
            state = null;
            return;
        }
        if (timer % projects.assemblyInterval(star) != 0) {
            ready = progress >= 0;
            running = state == DysonProjects.AssemblyState.WORKING;
            return;
        }
        if (!projects.canPlan(star, operator) || !IResearchDatabase.isResearchUnlockedAdjacent(this, projects.assemblyRequirement(star))) {
            progress = -1;
            state = DysonProjects.AssemblyState.UNAUTHORIZED;
            return;
        }
        state = projects.work(star, station, rotation(), this::pay);
        progress = projects.assemblyProgress(star, station);
        progressTotal = projects.assemblyTotal(star, station);
        running = state == DysonProjects.AssemblyState.WORKING || state == DysonProjects.AssemblyState.COMPLETE;
        success = state == DysonProjects.AssemblyState.COMPLETE;
        ready = progress >= 0 || success;
    }

    private DysonProjects.AssemblyState pay(UUID build, int batch) {
        if (!build.equals(chargedBuild) || chargedBatch < batch) {
            if (energy < DysonProjects.assemblyBatchEnergy()) return DysonProjects.AssemblyState.NO_ENERGY;
            energy -= DysonProjects.assemblyBatchEnergy();
            chargedBuild = build;
            chargedBatch = batch;
            pendingSave = true;
            markDirty();
        }
        if (pendingSave) {
            pendingSave = !DysonChunkSave.verify(this, tag -> station.equals(readUuid(tag, "dysonStation"))
                    && build.equals(readUuid(tag, "dysonChargedBuild")) && tag.getInteger("dysonChargedBatch") >= batch);
        }
        return pendingSave ? DysonProjects.AssemblyState.SAVE_PENDING : DysonProjects.AssemblyState.WORKING;
    }

    @Override public void readFromNBT2(NBTTagCompound tag) {
        super.readFromNBT2(tag);
        chargedBuild = readUuid(tag, "dysonChargedBuild");
        chargedBatch = tag.getInteger("dysonChargedBatch");
    }

    @Override public void writeToNBT2(NBTTagCompound tag) {
        super.writeToNBT2(tag);
        if (chargedBuild != null) writeUuid(tag, "dysonChargedBuild", chargedBuild);
        tag.setInteger("dysonChargedBatch", chargedBatch);
    }

    @Override public long getProgressValue(byte side) {return Math.max(0, progress);}
    @Override public long getProgressMax(byte side) {return progressTotal;}
    @Override public boolean isProcessing() {return running;}
    @Override public boolean isSuccess() {return success;}

    @Override public MachineStatus getStatusOverride() {
        if (!getStateOnOff() || state == null) return null;
        switch (state) {
            case NO_CARGO: return MachineStatus.ITEM_SHORTAGE;
            case NO_ENERGY: return MachineStatus.ENERGY_SHORTAGE;
            case BLOCKED:
            case NO_WORLD:
            case SAVE_PENDING:
            case UNAUTHORIZED: return MachineStatus.CUSTOM;
            default: return null;
        }
    }

    @Override public String getStatusDetail() {
        return state == null || getStatusOverride() != MachineStatus.CUSTOM ? null
                : LH.get("ktfru.dyson.assembly." + state.name().toLowerCase(java.util.Locale.ROOT));
    }

    @Override public boolean isEnergyType(TagData type, byte side, boolean emitting) {return !emitting && type == TD.Energy.EU;}
    @Override public boolean isEnergyAcceptingFrom(TagData type, byte side, boolean theoretical) {
        return isEnergyType(type, side, false) && (side != mFacing || side == SIDE_ANY) && (theoretical || energy < capacity());
    }
    @Override public long getEnergySizeInputMin(TagData type, byte side) {return 1;}
    @Override public long getEnergySizeInputRecommended(TagData type, byte side) {return 512;}
    @Override public long getEnergySizeInputMax(TagData type, byte side) {return 2048;}

    @Override public long doInject(TagData type, byte side, long size, long amount, boolean inject) {
        if (!isEnergyAcceptingFrom(type, side, false) || size == Long.MIN_VALUE || amount <= 0) return 0;
        long voltage = Math.abs(size);
        if (voltage < 1 || voltage > getEnergySizeInputMax(type, side)) return 0;
        long accepted = Math.min(amount, (capacity() - energy) / voltage);
        if (inject && accepted > 0) {
            energy += accepted * voltage;
            meter.received(type, size, accepted);
            markDirty();
        }
        return accepted;
    }

    @Override public void addToolTips(List<String> lines, ItemStack stack, boolean debug) {
        super.addToolTips(lines, stack, debug);
        lines.add(String.format(LH.get("ktfru.dyson.assembly.tooltip"), DysonProjects.assemblyBatchEnergy()));
    }
}
