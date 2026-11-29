package cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere;

import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.IMachineMeter;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControlComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineMeterComponent;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonMonitorNetwork;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonResearch;
import gregapi.code.TagData;
import gregapi.data.TD;
import gregapi.old.Textures;
import gregapi.render.BlockTextureDefault;
import gregapi.render.BlockTextureMulti;
import gregapi.render.IIconContainer;
import gregapi.render.ITexture;
import gregapi.tileentity.base.TileEntityBase09FacingSingle;
import cn.kuzuanpa.ktfruaddon.api.tile.IMeterDetectable;
import gregapi.tileentity.energy.ITileEntityEnergy;
import gregapi.tileentity.energy.ITileEntityEnergyDataCapacitor;
import gregapi.tileentity.machines.ITileEntitySwitchableOnOff;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import zmaster587.advancedRocketry.api.dimension.solar.StellarBody;
import zmaster587.advancedRocketry.dimension.DimensionProperties;
import zmaster587.advancedRocketry.dimension.DimensionManager;
import zmaster587.advancedRocketry.world.provider.WorldProviderSun;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.readUuid;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.writeUuid;

abstract class DysonMachine extends TileEntityBase09FacingSingle implements IMachineStatus, IWailaTile, IMachineMeter,
        ITileEntitySwitchableOnOff, ITileEntityEnergy, ITileEntityEnergyDataCapacitor {
    private static final IIconContainer BASE = new Textures.BlockIcons.CustomIcon("machines/research/table/item/base");
    protected abstract IIconContainer frontTexture();

    private final MachineControlComponent control = new MachineControlComponent(this, this::updateClientData);
    protected final MachineMeterComponent meter = new MachineMeterComponent(this);
    protected volatile long energy;
    protected int star = -1;
    protected UUID operator, research;
    protected boolean running, ready;

    protected DysonProjects projects() {return DysonMonitorNetwork.isAvailable() ? DysonProjects.get() : null;}

    public int localStar() {
        if (!DysonMonitorNetwork.isAvailable() || worldObj == null || worldObj.provider instanceof WorldProviderSun) return -1;
        int dim = worldObj.provider.dimensionId;
        if (dim != 0 && !DimensionManager.getInstance().isDimensionCreated(dim)
                && dim != zmaster587.advancedRocketry.api.Configuration.stationDimId) return -1;
        DimensionProperties properties = DimensionManager.getEffectiveDimId(worldObj, xCoord, zCoord);
        // AR can reuse star ID 0 as an overworld properties key. The actual provider identifies a stellar world.
        StellarBody body = properties == null || (dim != 0 && properties.isSun()) ? null : properties.getStar();
        return body == null ? -1 : body.getId();
    }

    protected int orbitalDistance() {
        return DimensionManager.getEffectiveDimId(worldObj, xCoord, zCoord).getSolarOrbitalDistance();
    }

    public int star() {return star;}

    protected UUID access(EntityPlayer player, int requirement) {
        UUID tree = DysonResearch.playerAccess(player, requirement);
        return tree != null ? tree : DysonResearch.nearbyAccess(this, requirement);
    }

    protected boolean authorized(DysonProjects projects, int requirement) {
        return projects != null && star >= 0 && star == localStar() && projects.canLaunch(star, operator)
                && DysonResearch.authorized(research, requirement);
    }

    protected DysonProjects.Result bind(EntityPlayer player, DysonProjects projects, int target, long revision, int requirement) {
        if (target < 0 || target != localStar()) return DysonProjects.Result.NO_STAR;
        if (operator != null && !projects.canLaunch(star, player.getUniqueID())) return DysonProjects.Result.NO_PERMISSION;
        UUID tree = access(player, requirement);
        if (tree == null) return DysonProjects.Result.NO_RESEARCH;
        DysonProjects.Result result = projects.bind(target, player.getUniqueID(), revision);
        if (result == DysonProjects.Result.OK) {
            star = target;
            operator = player.getUniqueID();
            research = tree;
            markDirty();
        }
        return result;
    }

    @Override public void readFromNBT2(NBTTagCompound tag) {
        super.readFromNBT2(tag);
        control.readFromNBT(tag);
        star = tag.hasKey("dysonStar") ? tag.getInteger("dysonStar") : -1;
        operator = readUuid(tag, "dysonOperator");
        research = readUuid(tag, "dysonResearch");
        energy = Math.max(0, Math.min(capacity(), tag.getLong("dysonEnergy")));
    }

    @Override public void writeToNBT2(NBTTagCompound tag) {
        super.writeToNBT2(tag);
        control.writeToNBT(tag);
        tag.setLong("dysonEnergy", energy);
        if (star >= 0) tag.setInteger("dysonStar", star);
        if (operator != null) writeUuid(tag, "dysonOperator", operator);
        if (research != null) writeUuid(tag, "dysonResearch", research);
    }

    @Override public void markDirty() {
        super.markDirty();
        if (worldObj != null && !worldObj.isRemote && worldObj.blockExists(xCoord, yCoord, zCoord)) {
            worldObj.getChunkFromBlockCoords(xCoord, zCoord).setChunkModified();
        }
    }

    @Override public ITexture getTexture2(Block block, int pass, byte side, boolean[] render) {
        if (!render[side]) return null;
        ITexture base = BlockTextureDefault.get(BASE, mRGBa);
        return side == mFacing ? BlockTextureMulti.get(base, BlockTextureDefault.get(frontTexture())) : base;
    }

    @Override public boolean getStateOnOff() {return control.getStateOnOff();}
    @Override public boolean setStateOnOff(boolean on) {control.setStateOnOff(on); markDirty(); return getStateOnOff();}
    @Override public boolean isRunningPossible() {return ready;}
    @Override public boolean isRunning() {return running;}
    @Override public IMeterDetectable.MeterData[] getMeterReceived() {return meter.getMeterReceived();}
    @Override public IMeterDetectable.MeterData[] getMeterEmitted() {return meter.getMeterEmitted();}

    protected abstract long capacity();

    @Override public Collection<TagData> getEnergyTypes(byte side) {return TD.Energy.EU.AS_LIST;}
    @Override public long getEnergyStored(TagData type, byte side) {return type == TD.Energy.EU ? energy : 0;}
    @Override public long getEnergyCapacity(TagData type, byte side) {return type == TD.Energy.EU ? capacity() : 0;}
    @Override public boolean isEnergyCapacitorType(TagData type, byte side) {return type == TD.Energy.EU;}
    @Override public Collection<TagData> getEnergyCapacitorTypes(byte side) {return TD.Energy.EU.AS_LIST;}

    @Override public long onToolClick2(String tool, long durability, long quality, Entity player, List<String> lines,
                                      IInventory inventory, boolean sneaking, ItemStack stack, byte side, float x, float y, float z) {
        if (isServerSide() && lines != null) {
            if (MachineControl.of(this).handleMeterTool(tool, lines)) return 1;
            if (gregapi.data.CS.TOOL_magnifyingglass.equals(tool)) {
                MachineControl.of(this).getStatusReport().renderLines(lines);
                return 1;
            }
        }
        return super.onToolClick2(tool, durability, quality, player, lines, inventory, sneaking, stack, side, x, y, z);
    }

    @Override public NBTTagCompound getWailaNBT(net.minecraft.tileentity.TileEntity te, NBTTagCompound tag) {
        IWailaTile.super.getWailaNBT(te, tag);
        tag.setInteger("dysonStar", star);
        return tag;
    }
}
