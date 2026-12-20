package cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere;

import cn.kuzuanpa.ktfruaddon.api.tile.*;
import cn.kuzuanpa.ktfruaddon.api.tile.control.*;
import cn.kuzuanpa.ktfruaddon.api.tile.status.*;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.*;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import cn.kuzuanpa.ktfruaddon.space.dyson.*;
import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.old.Textures;
import gregapi.render.*;
import gregapi.tileentity.energy.ITileEntityEnergy;
import gregapi.tileentity.energy.ITileEntityEnergyDataCapacitor;
import gregapi.tileentity.machines.ITileEntitySwitchableOnOff;
import gregapi.tileentity.multiblocks.*;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ChunkCoordinates;
import zmaster587.libVulpes.items.ItemProjector;
import java.util.*;

/** 3x3x3 optical converter; every input and output port uses the controller's EU buffer and thermal zone. */
public final class DysonLightConverter extends TileEntityBase10MultiBlockBase implements ITileEntityEnergy,
        ITileEntityEnergyDataCapacitor, IMultiBlockEnergy, IMultiBlockEnergyDataCapacitor, ITileEntitySwitchableOnOff,
        IMachineStatus, IMachineMeter, IWailaTile {
    public static final long INPUT_LIMIT = 131072, PACKET = 8192, BUFFER = 1048576;
    private final MachineControlComponent control = new MachineControlComponent(this, this::updateClientData);
    private final MachineMeterComponent meter = new MachineMeterComponent(this);
    private final DysonConversion conversion = new DysonConversion();
    private UUID operator;
    private long energy, inputTick = -1, used, activityTick = -1, emittedTick = -1, outputTick = -1, outputUsed;
    private long outputRoom(DysonProjects projects) {return projects == null ? 0 : 16 * PACKET - (outputTick == projects.clock() ? outputUsed : 0);}
    private void recordOutput(DysonProjects projects, long amount) {if (outputTick != projects.clock()) {outputTick = projects.clock(); outputUsed = 0;} outputUsed += amount;}
    private double light, waste;
    private boolean emergency;
    private MachineStatus status;
    private static final IIconContainer FRONT = new Textures.BlockIcons.CustomIcon("machines/dyson/converter");

    // Bottom, middle (controller at front centre), top. The centre is the optical core, rear middle the EU port.
    @CheckStringLayout
    private static final IStringBaseStructure STRUCTURE = new LayerStructure(StructureContext.Axis.Y)
            .layerRule("ABC")
            .fixedLayer('A',
                    "CCC",
                    "CCC",
                    "CCC"
            )
            .fixedLayer('B',
                    "CIC",
                    " CO",
                    "CCC"
            )
            .fixedLayer('C',
                    "CCC",
                    "CCC",
                    "CCC"
            )
            .where('C', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18006)))
            .where('I', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18006, MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN)))
            .where('O', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18006, MultiTileEntityMultiBlockPart.ONLY_ENERGY_OUT)))
            .setOffset(-1, -1, 0);

    @Override public String getTileEntityName() {return "ktfru.multitileentity.space.dyson.converter";}
    @Override public boolean checkStructure2(ChunkCoordinates at, Entity player, IInventory inventory) {
        if (isClientSide() || !worldObj.blockExists(xCoord, yCoord, zCoord)) return mStructureOkay;
        return STRUCTURE.checkStructure(new StructureContext(this, player != null || inventory != null
                ? StructureContext.StringBaseMode.SET : StructureContext.StringBaseMode.CHECK,
                worldObj, xCoord, yCoord, zCoord, mFacing, player, inventory)) == null;
    }
    @Override public boolean isInsideStructure(int x, int y, int z) {return STRUCTURE.isInsideStructure(this, mFacing, x, y, z);}
    private DysonProjects projects() {return DysonMonitorNetwork.isAvailable() && worldObj != null && !worldObj.isRemote ? DysonProjects.get() : null;}
    private boolean authorized(DysonProjects projects) {
        return projects != null && projects.isReady() && operator != null
                && (DysonProjects.stellarStar(worldObj) < 0 || projects.canLaunch(DysonProjects.stellarStar(worldObj), operator))
                && IResearchDatabase.isResearchUnlockedAdjacent(this, DysonResearch.OPERATIONS);
    }

    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float x, float y, float z) {
        if (!isServerSide() || MachineControl.onFishRightClick(this, player)) return true;
        ItemStack held = player.getCurrentEquippedItem();
        if (held != null && held.getItem() instanceof ItemProjector) {
            STRUCTURE.checkStructure(new StructureContext(this, StructureContext.StringBaseMode.PROJECT, worldObj,
                    xCoord, yCoord, zCoord, mFacing, player, null));
            return true;
        }
        if (IResearchDatabase.isResearchUnlockedAdjacent(this, DysonResearch.OPERATIONS)) {
            DysonProjects projects = projects();
            int star = DysonProjects.stellarStar(worldObj);
            if (projects != null && (star < 0 || projects.canLaunch(star, player.getUniqueID()))) {
                operator = player.getUniqueID();
                if (player.isSneaking() && held == null) {
                    emergency = !emergency;
                    player.addChatMessage(new ChatComponentTranslation("ktfru.dyson.converter.emergency", emergency));
                }
                markDirty();
            }
        }
        player.addChatMessage(new ChatComponentTranslation("ktfru.dyson.converter.info", light, energy, waste));
        return true;
    }

    @Override public void onTick2(long timer, boolean server) {
        super.onTick2(timer, server);
        if (!server) return;
        DysonProjects projects = projects();
        status = null;
        if (!mStructureOkay || !getStateOnOff()) return;
        if (!authorized(projects)) {status = MachineStatus.CUSTOM; return;}
        if (energy >= PACKET && outputRoom(projects) >= PACKET) {
            long accepted = meter.emitEnergyToSide(TD.Energy.EU, mFacing, PACKET, Math.min(outputRoom(projects), energy) / PACKET, this);
            energy -= accepted * PACKET; recordOutput(projects, accepted * PACKET);
            // The rear output part also pushes to its adjacent GT cables.
            int[] port = StructureContext.convertCoord(mFacing, xCoord, yCoord, zCoord, 0, 0, 2);
            TileEntity tile = worldObj.getTileEntity(port[0], port[1], port[2]);
            if (tile instanceof MultiTileEntityMultiBlockPart && energy >= PACKET && outputRoom(projects) >= PACKET) {
                long extra = meter.emitEnergyToNetwork(TD.Energy.EU, PACKET, Math.min(outputRoom(projects), energy) / PACKET, (ITileEntityEnergy) tile);
                energy -= extra * PACKET; recordOutput(projects, extra * PACKET); accepted += extra;
            }
            if (accepted > 0) {emittedTick = projects.clock(); markDirty();}
        }
        if (energy >= BUFFER) status = MachineStatus.OUTPUT_BLOCKED_ENERGY;
        else if (projects.conversionLimit(worldObj, xCoord, yCoord, zCoord, 1, emergency) <= 0) status = MachineStatus.CUSTOM;
        else if (!isRunning()) status = MachineStatus.NO_RECIPE;
    }

    @Override public long doInject(TagData type, byte side, long size, long amount, boolean commit) {
        DysonProjects projects = projects();
        if (type != TD.Energy.LU || size <= 0 || size > INPUT_LIMIT || amount <= 0 || !mStructureOkay
                || !getStateOnOff() || !authorized(projects)) return 0;
        long usedNow = inputTick == projects.clock() ? used : 0;
        double room = Math.max(0, BUFFER - energy - conversion.remainder()) / DysonProjects.conversionEfficiency();
        double capacity = Math.min(room, (emergency ? 8192 : INPUT_LIMIT) - usedNow);
        capacity = projects.conversionLimit(worldObj, xCoord, yCoord, zCoord, capacity, emergency);
        long accepted = Math.min(amount, (long) capacity / size);
        if (commit && accepted > 0) {
            if (inputTick != projects.clock()) {inputTick = projects.clock(); used = 0; light = waste = 0;}
            long consumed = accepted * size;
            long generated = conversion.convert(consumed);
            energy += generated;
            projects.recordConversion(DysonProjects.stellarStar(worldObj), worldObj, xCoord, yCoord, zCoord, consumed, generated);
            used += consumed; light += consumed; waste += consumed * (1 - DysonProjects.conversionEfficiency());
            activityTick = projects.clock(); meter.received(type, size, accepted); markDirty();
        }
        return accepted;
    }

    @Override public long doExtract(TagData type, byte side, long size, long amount, boolean commit) {
        if (!isEnergyEmittingTo(type, side, false) || size <= 0 || size > PACKET || amount <= 0) return 0;
        DysonProjects projects = projects();
        long taken = Math.min(amount, Math.min(energy, outputRoom(projects)) / size);
        if (commit && taken > 0) {energy -= taken * size; recordOutput(projects, taken * size); emittedTick = projects.clock(); meter.emitted(type, size, taken); markDirty();}
        return taken;
    }
    @Override public boolean isEnergyType(TagData type, byte side, boolean emitting) {return emitting ? type == TD.Energy.EU : type == TD.Energy.LU;}
    @Override public Collection<TagData> getEnergyTypes(byte side) {return Arrays.asList(TD.Energy.LU, TD.Energy.EU);}
    @Override public boolean isEnergyAcceptingFrom(TagData type, byte side, boolean theoretical) {return type == TD.Energy.LU && (theoretical || mStructureOkay && getStateOnOff() && energy < BUFFER);}
    @Override public boolean isEnergyEmittingTo(TagData type, byte side, boolean theoretical) {return type == TD.Energy.EU && (theoretical || mStructureOkay && getStateOnOff() && energy > 0 && authorized(projects()));}
    @Override public long getEnergyOffered(TagData type, byte side, long size) {return isEnergyEmittingTo(type, side, false) ? Math.min(energy, outputRoom(projects())) : 0;}
    @Override public long getEnergySizeInputMin(TagData type, byte side) {return 1;}
    @Override public long getEnergySizeInputRecommended(TagData type, byte side) {return 8192;}
    @Override public long getEnergySizeInputMax(TagData type, byte side) {return INPUT_LIMIT;}
    @Override public long getEnergySizeOutputMin(TagData type, byte side) {return 1;}
    @Override public long getEnergySizeOutputRecommended(TagData type, byte side) {return PACKET;}
    @Override public long getEnergySizeOutputMax(TagData type, byte side) {return PACKET;}
    @Override public long getEnergyStored(TagData type, byte side) {return type == TD.Energy.EU ? energy : 0;}
    @Override public long getEnergyCapacity(TagData type, byte side) {return type == TD.Energy.EU ? BUFFER : 0;}
    @Override public boolean isEnergyCapacitorType(TagData type, byte side) {return type == TD.Energy.EU;}
    @Override public Collection<TagData> getEnergyCapacitorTypes(byte side) {return TD.Energy.EU.AS_LIST;}
    @Override public boolean getStateOnOff() {return control.getStateOnOff();}
    @Override public boolean setStateOnOff(boolean on) {control.setStateOnOff(on); markDirty(); return getStateOnOff();}
    @Override public boolean isRunningPossible() {return mStructureOkay && getStateOnOff() && authorized(projects()) && (energy > 0 || isRunning());}
    @Override public boolean isRunning() {DysonProjects p = projects(); return p != null && getStateOnOff() && mStructureOkay && (activityTick >= 0 && activityTick >= p.clock() - 1 || emittedTick >= 0 && emittedTick >= p.clock() - 1);}
    @Override public boolean isProcessing() {return isRunning();}
    @Override public MachineStatus getStatusOverride() {return !mStructureOkay || !getStateOnOff() ? null : status;}
    @Override public String getStatusDetail() {return status == MachineStatus.CUSTOM ? LH.get("ktfru.dyson.converter.blocked") : null;}
    @Override public IMeterDetectable.MeterData[] getMeterReceived() {return meter.getMeterReceived();}
    @Override public IMeterDetectable.MeterData[] getMeterEmitted() {return meter.getMeterEmitted();}
    @Override public long onToolClick2(String tool, long durability, long quality, Entity player, List<String> lines, IInventory inventory, boolean sneaking, ItemStack stack, byte side, float x, float y, float z) {
        if (isServerSide() && lines != null && MachineControl.of(this).handleMeterTool(tool, lines)) return 1;
        return super.onToolClick2(tool, durability, quality, player, lines, inventory, sneaking, stack, side, x, y, z);
    }
    @Override public void onMagnifyingGlass(List<String> lines) {MachineControl.of(this).getStatusReport().renderLines(lines);}
    @Override public void markDirty() {
        super.markDirty();
        if (worldObj != null && !worldObj.isRemote && worldObj.blockExists(xCoord, yCoord, zCoord)) {
            worldObj.getChunkFromBlockCoords(xCoord, zCoord).setChunkModified();
        }
    }
    @Override public void readFromNBT2(NBTTagCompound tag) {super.readFromNBT2(tag); control.readFromNBT(tag); conversion.load(tag); emergency = tag.getBoolean("dysonEmergency"); energy = Math.max(0, Math.min(BUFFER, tag.getLong("dysonEnergy"))); operator = DysonProjects.readUuid(tag, "dysonOperator");}
    @Override public void writeToNBT2(NBTTagCompound tag) {super.writeToNBT2(tag); control.writeToNBT(tag); conversion.save(tag); tag.setBoolean("dysonEmergency", emergency); tag.setLong("dysonEnergy", energy); if (operator != null) DysonProjects.writeUuid(tag, "dysonOperator", operator);}
    @Override public NBTTagCompound getWailaNBT(TileEntity tile, NBTTagCompound tag) {
        IWailaTile.super.getWailaNBT(tile, tag);
        DysonProjects projects = projects();
        if (projects != null) tag.setTag("dysonThermal", projects.thermalView(worldObj, xCoord, yCoord, zCoord));
        tag.setLong("dysonEnergy", energy);
        tag.setBoolean("dysonEmergency", emergency);
        tag.setDouble("dysonLight", inputTick >= 0 && projects != null && inputTick >= projects.clock() - 1 ? light : 0);
        tag.setDouble("dysonWaste", inputTick >= 0 && projects != null && inputTick >= projects.clock() - 1 ? waste : 0);
        return tag;
    }
    @Override public List<String> getWailaBody(List<String> tips, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        IWailaTile.super.getWailaBody(tips, accessor, config);
        NBTTagCompound tag = accessor.getNBTData();
        tips.add(String.format(LH.get("ktfru.dyson.converter.emergency"), tag.getBoolean("dysonEmergency")));
        tips.add(String.format(LH.get("ktfru.dyson.converter.info"), tag.getDouble("dysonLight"), tag.getLong("dysonEnergy"), tag.getDouble("dysonWaste")));
        if (tag.getCompoundTag("dysonThermal").hasKey("temperature")) tips.add(String.format(LH.get("ktfru.dyson.thermal.temperature"), tag.getCompoundTag("dysonThermal").getDouble("temperature")));
        return tips;
    }
    @Override public ITexture getTexture2(Block block, int pass, byte side, boolean[] render) {
        return render[side] ? DysonMachine.machineTexture(mRGBa, side == mFacing ? FRONT : null) : null;
    }
    @Override public void addToolTips(List<String> lines, ItemStack stack, boolean debug) {super.addToolTips(lines, stack, debug); lines.add(LH.get("ktfru.dyson.converter.tooltip")); lines.add(LH.get("ktfru.dyson.converter.structure"));}
}
