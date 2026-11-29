package cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere;

import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
import cn.kuzuanpa.ktfruaddon.client.gui.ContainerClientDysonLaunch;
import cn.kuzuanpa.ktfruaddon.client.gui.ContainerCommonDysonLaunch;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonFlights;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonMonitorNetwork;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonResearch;
import cpw.mods.fml.common.FMLLog;
import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.old.Textures;
import gregapi.render.IIconContainer;
import gregapi.tileentity.data.ITileEntityProgress;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.chunk.storage.IChunkLoader;
import net.minecraft.world.chunk.storage.RegionFileCache;
import net.minecraft.world.storage.ThreadedFileIOBase;
import net.minecraftforge.common.util.Constants.NBT;

import java.io.DataInputStream;
import java.util.List;
import java.util.UUID;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonFlights.*;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.Result.*;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.readUuid;
import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.writeUuid;
import static gregapi.data.CS.SIDE_ANY;

public final class DysonLaunchStation extends DysonMachine implements ITileEntityProgress {
    public static final int PAYLOAD = 0, PROPELLANT = 1, OUTPUT = 2;
    private static final int[] SLOTS = {PAYLOAD, PROPELLANT, OUTPUT}, NO_SLOTS = {};
    private UUID station, lastBatch;
    private long chargeFlight, retryAt;
    private int progress, column, row = DysonProjects.defaultOrbitRow();
    private boolean automatic, locked, success;
    private MachineStatus status;
    private DysonProjects.Result automaticResult;

    private static final IIconContainer FRONT = new Textures.BlockIcons.CustomIcon("machines/dyson/launch");
    @Override protected IIconContainer frontTexture() {return FRONT;}
    @Override public String getTileEntityName() {return "ktfru.multitileentity.space.dyson.launch";}
    @Override public ItemStack[] getDefaultInventory(NBTTagCompound tag) {return new ItemStack[3];}
    @Override public boolean canDrop(int slot) {return !locked;}
    @Override public int[] getAccessibleSlotsFromSide2(byte side) {return locked() || operator == null ? NO_SLOTS : SLOTS;}
    @Override public boolean canInsertItem2(int slot, ItemStack stack, byte side) {return isItemValidForSlot(slot, stack);}
    @Override public boolean canExtractItem2(int slot, ItemStack stack, byte side) {return !locked() && slot == OUTPUT;}

    @Override public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return !locked() && (slot == PAYLOAD ? type(stack, PROBE) || type(stack, SAIL) : slot == PROPELLANT && type(stack, FUEL));
    }

    private static boolean type(ItemStack stack, int kind) {return stack != null && stack.isItemEqual(DysonResearch.cargo(kind, 1));}
    public boolean matchesStation(UUID id) {return id.equals(station);}
    public boolean locked() {
        if (locked) return true;
        DysonProjects projects = worldObj != null && isServerSide() && station != null ? projects() : null;
        return projects != null && projects.handoff(star, station) != null;
    }

    @Override public boolean allowInteraction(Entity entity) {
        if (!(entity instanceof EntityPlayer) || isClientSide() || operator == null) return true;
        DysonProjects projects = projects();
        return projects != null && projects.canLaunch(star, entity.getUniqueID());
    }

    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float x, float y, float z) {
        if (!isServerSide() || MachineControl.onFishRightClick(this, player)) return true;
        if (!DysonMonitorNetwork.isAvailable()) player.addChatMessage(new ChatComponentTranslation("ktfru.dyson.missing_ar"));
        else if (allowInteraction(player)) openGUI(player, side);
        return true;
    }

    @Override public Object getGUIServer2(int guiId, EntityPlayer player) {
        return new ContainerCommonDysonLaunch(player.inventory, this, guiId);
    }

    @Override public Object getGUIClient2(int guiId, EntityPlayer player) {
        return new ContainerClientDysonLaunch(player.inventory, this, guiId);
    }

    @Override public void readFromNBT2(NBTTagCompound tag) {
        super.readFromNBT2(tag);
        station = readUuid(tag, "dysonStation");
        lastBatch = readUuid(tag, "dysonBatch");
        chargeFlight = tag.getLong("dysonCharging");
        progress = tag.getInteger("dysonProgress");
        if (tag.hasKey("dysonRow") && DysonProjects.validSector(tag.getInteger("dysonColumn"), tag.getInteger("dysonRow"))) {
            column = tag.getInteger("dysonColumn");
            row = tag.getInteger("dysonRow");
        }
        automatic = tag.getBoolean("dysonAutomatic");
    }

    @Override public void writeToNBT2(NBTTagCompound tag) {
        super.writeToNBT2(tag);
        if (station != null) writeUuid(tag, "dysonStation", station);
        if (lastBatch != null) writeUuid(tag, "dysonBatch", lastBatch);
        tag.setLong("dysonCharging", chargeFlight);
        tag.setInteger("dysonProgress", progress);
        tag.setInteger("dysonColumn", column);
        tag.setInteger("dysonRow", row);
        tag.setBoolean("dysonAutomatic", automatic);
    }

    @Override public boolean breakBlock() {
        if (isServerSide() && station != null) {
            DysonProjects projects = projects();
            if (projects != null) {
                locked |= projects.handoff(star, station) != null;
                projects.removeStation(star, station);
            }
        }
        return super.breakBlock();
    }

    @Override public void onTick2(long timer, boolean server) {
        super.onTick2(timer, server);
        if (!server) return;
        running = ready = success = false;
        status = null;
        DysonProjects projects = projects();
        if (projects == null || !projects.isReady()) return;
        if (station != null && (locked || projects.handoff(star, station) != null)) {
            locked = true;
            if (timer >= retryAt) {
                retryAt = timer + 20;
                reconcile(projects);
            }
            if (locked) {
                status = MachineStatus.CUSTOM;
                return;
            }
        }
        if (!getStateOnOff() || station == null) return;
        DysonFlights flights = projects.flights(star);
        if (flights == null) return;
        Flight flight = flights.preparing(station);
        if (flight == null && automatic && timer % 5 == 0) {
            automaticResult = queue(projects);
            flight = flights.preparing(station);
        }
        if (flight == null) {
            if (automatic && automaticResult == NO_CARGO) status = MachineStatus.ITEM_SHORTAGE;
            else if (automatic && automaticResult == NO_FUEL) status = MachineStatus.CUSTOM;
            else if (automatic && automaticResult != null && automaticResult != OK) status = MachineStatus.CUSTOM;
            else if (flights.hasTransit(station)) status = MachineStatus.STANDBY;
            return;
        }
        if (!authorized(projects, requirement(flight.cargo)) || !projects.canLaunch(star, flight.operator)
                || !DysonResearch.authorized(flight.research, requirement(flight.cargo))) {
            status = MachineStatus.CUSTOM;
            return;
        }
        ready = true;
        if (chargeFlight != flight.id) {
            chargeFlight = flight.id;
            progress = 0;
        }
        if (progress < PREPARATION) {
            if (!consumePreparationEnergy()) {
                status = MachineStatus.ENERGY_SHORTAGE;
                return;
            }
            ++progress;
            running = true;
            markDirty();
        }
        if (progress >= PREPARATION && projects.launch(star, station, flight.id)) success = true;
    }

    private synchronized boolean consumePreparationEnergy() {
        if (energy < EU_PER_TICK) return false;
        energy -= EU_PER_TICK;
        return true;
    }

    private static int requirement(int cargo) {return cargo == PROBE ? DysonResearch.PROBE : DysonResearch.CLOUD;}

    private DysonProjects.Result queue(DysonProjects projects) {
        if (locked()) return HANDOFF;
        ItemStack payload = slot(PAYLOAD), fuel = slot(PROPELLANT);
        if (payload == null || payload.stackSize < 1) return NO_CARGO;
        int kind = type(payload, PROBE) ? PROBE : SAIL;
        if (!type(payload, kind)) return NO_CARGO;
        if (!authorized(projects, requirement(kind))) return NO_RESEARCH;
        if (!type(fuel, FUEL) || fuel.stackSize < 1) return NO_FUEL;
        DysonFlights flights = projects.flights(star);
        if (flights == null || flights.preparing(station) != null) return BUSY;
        int count = Math.min(Math.min(kind == PROBE ? 1 : CRATES, payload.stackSize), fuel.stackSize);
        DysonProjects.Result result = projects.reserve(star, station, operator, research, kind, count, count, column, row,
                worldObj.provider.dimensionId, xCoord, yCoord, zCoord, travelTicks());
        return finishTransfer(projects, result);
    }

    private int travelTicks() {
        return 200 + Math.min(1000, Math.max(20, orbitalDistance() * 2));
    }

    private DysonProjects.Result finishTransfer(DysonProjects projects, DysonProjects.Result result) {
        if (result != OK) return result;
        locked = true;
        reconcile(projects);
        return locked ? HANDOFF : OK;
    }

    private void reconcile(DysonProjects projects) {
        Handoff batch = projects.handoff(star, station);
        if (batch == null) {
            locked = !projects.confirmHandoffSave();
            return;
        }
        if (batch.dimension != worldObj.provider.dimensionId || batch.x != xCoord || batch.y != yCoord || batch.z != zCoord) return;
        if (!batch.id.equals(lastBatch)) {
            if (batch.output()) {
                if (slotHas(OUTPUT)) return;
                setInventorySlotContents(OUTPUT, DysonResearch.output(projects, star, batch));
            } else {
                ItemStack payload = slot(PAYLOAD), fuel = slot(PROPELLANT);
                if (!type(payload, batch.cargo) || payload.stackSize < batch.count || !type(fuel, FUEL) || fuel.stackSize < batch.fuel) return;
                super.decrStackSize(PAYLOAD, batch.count);
                super.decrStackSize(PROPELLANT, batch.fuel);
            }
            lastBatch = batch.id;
            markDirty();
        }
        if (!persistBatch(batch.id)) return;
        locked = !projects.finishHandoff(star, batch);
    }

    private boolean persistBatch(UUID id) {
        if (!(worldObj instanceof WorldServer)) return false;
        IChunkLoader loader = ((WorldServer) worldObj).theChunkProviderServer.currentChunkLoader;
        if (!(loader instanceof AnvilChunkLoader)) return false;
        int cx = xCoord >> 4, cz = zCoord >> 4;
        try {
            loader.saveChunk(worldObj, worldObj.getChunkFromChunkCoords(cx, cz));
            ThreadedFileIOBase.threadedIOInstance.waitForFinish();
            // Anvil can log an I/O error without propagating it. Verify the saved marker before handing over custody.
            try (DataInputStream in = RegionFileCache.getChunkInputStream(((AnvilChunkLoader) loader).chunkSaveLocation, cx, cz)) {
                if (in == null) return false;
                NBTTagList tiles = CompressedStreamTools.read(in).getCompoundTag("Level").getTagList("TileEntities", NBT.TAG_COMPOUND);
                for (int i = 0; i < tiles.tagCount(); i++) {
                    NBTTagCompound tile = tiles.getCompoundTagAt(i);
                    if (tile.getInteger("x") == xCoord && tile.getInteger("y") == yCoord && tile.getInteger("z") == zCoord) {
                        return station.equals(readUuid(tile, "dysonStation")) && id.equals(readUuid(tile, "dysonBatch"));
                    }
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            FMLLog.warning("Cannot save Dyson station batch %s: %s", id, e.toString());
        }
        return false;
    }

    public DysonProjects.Result handle(EntityPlayer player, DysonProjects projects, DysonMonitorNetwork.Request request) {
        int local = localStar();
        if (local < 0 || request.starId != local) return NO_STAR;
        if (request.revision != projects.revision(local)) return STALE;
        if (!projects.canLaunch(local, player.getUniqueID())) return NO_PERMISSION;
        if (locked()) return HANDOFF;
        if (request.operation == DysonProjects.Operation.BIND) {
            if (station != null && star != local) return INVALID;
            DysonProjects.Result result = bind(player, projects, local, request.revision, DysonResearch.PROBE);
            if (result == OK && station == null) {
                station = UUID.randomUUID();
                markDirty();
            }
            return result;
        }
        if (station == null || star != local) return NO_RESEARCH;

        switch (request.operation) {
            case CONFIGURE:
                if (!DysonProjects.validSector(request.x, request.y)) return INVALID;
                column = request.x;
                row = request.y;
                automatic = request.level == 1;
                projects.updateStationSettings(star);
                markDirty();
                return OK;
            case QUEUE:
                return queue(projects);
            case CANCEL:
                DysonProjects.Result cancelled = projects.cancel(star, player.getUniqueID(), station, request.revision, request.confirmation);
                if (cancelled == OK) {
                    automatic = false;
                    markDirty();
                }
                return cancelled;
            case COLLECT:
                if (slotHas(OUTPUT)) return BUSY;
                if (!authorized(projects, DysonResearch.PROBE)) return NO_RESEARCH;
                return finishTransfer(projects, projects.collect(star, station, player.getUniqueID(), research,
                        worldObj.provider.dimensionId, xCoord, yCoord, zCoord));
            default:
                return INVALID;
        }
    }

    public NBTTagCompound view(DysonProjects projects) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setBoolean("bound", station != null);
        tag.setBoolean("locked", locked());
        tag.setBoolean("auto", automatic);
        tag.setInteger("column", column);
        tag.setInteger("row", row);
        tag.setInteger("progress", progress);
        tag.setLong("energy", energy);
        tag.setLong("clock", projects.clock());
        DysonFlights flights = projects.flights(star);
        if (flights != null && station != null) {
            Flight flight = flights.preparing(station);
            if (flight == null) flight = flights.latest(station);
            if (flight != null) tag.setTag("flight", flight.summary());
            tag.setTag("activeFlights", flights.activeForStation(station));
            tag.setInteger("pending", flights.pending());
            tag.setInteger("transit", flights.inTransit());
        }
        return tag;
    }

    @Override public String getStatusDetail() {
        if (status == MachineStatus.CUSTOM) {
            if (locked()) return LH.get("ktfru.dyson.result.handoff");
            if (automatic && !ready && automaticResult != null && automaticResult != OK) {
                return LH.get("ktfru.dyson.result." + automaticResult.name().toLowerCase(java.util.Locale.ROOT));
            }
            return LH.get("ktfru.dyson.launch.blocked");
        }
        if (status == MachineStatus.STANDBY) return LH.get("ktfru.dyson.launch.in_transit");
        return null;
    }

    @Override public boolean isSuccess() {return success;}
    @Override public long getProgressValue(byte side) {return ready ? progress : 0;}
    @Override public long getProgressMax(byte side) {return PREPARATION;}
    @Override public MachineStatus getStatusOverride() {return getStateOnOff() ? status : null;}
    @Override protected long capacity() {return 16384;}
    @Override public boolean isEnergyType(TagData type, byte side, boolean emitting) {return !emitting && type == TD.Energy.EU;}
    @Override public boolean isEnergyAcceptingFrom(TagData type, byte side, boolean theoretical) {
        return isEnergyType(type, side, false) && (side != mFacing || side == SIDE_ANY) && (theoretical || energy < capacity());
    }
    @Override public long getEnergySizeInputMin(TagData type, byte side) {return 1;}
    @Override public long getEnergySizeInputRecommended(TagData type, byte side) {return EU_PER_TICK;}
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
        lines.add(String.format(LH.get("ktfru.dyson.launch.tooltip"), EU_PER_TICK, PREPARATION / 20, CRATES));
    }
}
