package cn.kuzuanpa.ktfruaddon.api.tile.structure.managed;

import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureLayout.Cell;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureLayout.PartEntry;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import cn.kuzuanpa.ktfruaddon.client.gui.GuiManagedStructure;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import cpw.mods.fml.common.FMLLog;
import gregapi.block.multitileentity.IMultiTileEntity.IMTE_AddToolTips;
import gregapi.block.multitileentity.IMultiTileEntity.IMTE_BreakBlock;
import gregapi.block.multitileentity.IMultiTileEntity.IMTE_CanEntityDestroy;
import gregapi.block.multitileentity.IMultiTileEntity.IMTE_OnBlockExploded;
import gregapi.block.multitileentity.MultiTileEntityRegistry;
import gregapi.code.ArrayListNoNulls;
import gregapi.old.Textures;
import gregapi.render.BlockTextureDefault;
import gregapi.render.ITexture;
import gregapi.tileentity.notick.TileEntityBase05Paintable;
import gregapi.util.ST;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.StatCollector;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import org.apache.logging.log4j.Level;
import net.minecraft.world.ChunkPosition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;

import static gregapi.data.CS.*;

/**
 * Adjacent to the machine main block. Invoke edits on the logical server thread.
 * The manager records concrete positions and part variants so teardown can proceed
 * when the machine is missing or its definition has changed.
 */
public class ManagedStructureManager extends TileEntityBase05Paintable implements IMTE_AddToolTips, IMTE_BreakBlock, IMTE_CanEntityDestroy, IMTE_OnBlockExploded {
    public static final int ID = 30117;
    private static final int STOCK_SLOTS = 27;
    private static final String NBT_STOCK = "ktfru.managedStock";
    private static final String NBT_STATE = "ktfru.managedStructure";
    private static final int LEGACY_PARTS_LIMIT = 1024;
    private static final int PART_WORDS = 7;
    private final InventoryBasic stock = new InventoryBasic("ktfru.managed.gui.materials", false, STOCK_SLOTS) {
        @Override public boolean isItemValidForSlot(int slot, ItemStack stack) {return isManagedPartItem(stack);}
        @Override public void markDirty() {
            super.markDirty();
            if (worldObj != null && !worldObj.isRemote && isLoaded(worldObj, getCoords())) {
                worldObj.getChunkFromBlockCoords(xCoord, zCoord).setChunkModified();
            }
        }
    };
    private int layoutRevision;
    private UUID structureId;
    private ChunkCoordinates controllerPos;
    private String controllerType;
    private byte controllerFacing;
    private Map<Character, Integer> repeats = Collections.emptyMap();
    private Map<ChunkPosition, PartEntry> parts = Collections.emptyMap();
    private final Map<EntityPlayer, ChunkCoordinates> selectedPorts = new WeakHashMap<>();
    private boolean editing, clientBuilt;
    private ManagedStructureJob job;
    private Result jobResult;
    private long retryAt;

    final boolean hasJob() {return job != null;}
    final Result jobResult() {return jobResult;}
    public final boolean hasStructure() {return structureId != null || clientBuilt;}
    public final int repeats(char layer) {return repeats.getOrDefault(layer, 1);}
    public final Map<Character, Integer> getRepeats() {return Collections.unmodifiableMap(repeats);}

    /** Builds the layout with one repeat per expandable layer by default. */
    public final Result buildOrRepair(EntityPlayer player) {return edit(player, repeats, null, null, false, false);}
    /** Applies a complete map of repeat counts by layer symbol, with omitted layers using their default. */
    public final Result resize(EntityPlayer player, Map<Character, Integer> newRepeats) {
        return edit(player, newRepeats, null, null, false, false);
    }
    /** Selects an allowed registry item at one world position and settles materials from the player's inventory. */
    public final Result replacePort(EntityPlayer player, ChunkCoordinates pos, ItemStack replacement) {
        if (pos == null || replacement == null) return new Result(Status.INVALID_PORT, pos);
        return edit(player, repeats, new ChunkCoordinates(pos), replacement.copy(), false, false);
    }
    public final Result dismantle(EntityPlayer player) {return edit(player, repeats, null, null, true, false);}

    final Result editFromStock(EntityPlayer player, Map<Character, Integer> settings, ChunkCoordinates port, ItemStack item, boolean dismantle) {
        return edit(player, settings, port, item, dismantle, true);
    }

    final IInventory stock() {return stock;}
    final int layoutRevision() {return layoutRevision;}

    private Result edit(EntityPlayer player, Map<Character, Integer> settings, ChunkCoordinates port, ItemStack item,
                        boolean dismantle, boolean useStock) {
        if (editing || job != null && (!dismantle || job.dismantle && job.stopped == null)) {
            return new Result(Status.BUSY, null);
        }
        if (!canUse(player)) return new Result(Status.DENIED, getCoords());
        if (dismantle && structureId == null) return new Result(Status.NOT_BUILT, null);
        if (settings == null) return new Result(Status.INVALID_LAYOUT, null);
        editing = true;
        boolean capture = worldObj.captureBlockSnapshots;
        worldObj.captureBlockSnapshots = false;
        try {
            IManagedStructureController controller = editController(player, dismantle);
            Map<Character, Integer> nextRepeats = new HashMap<>(settings);
            if (!dismantle && port == null && structureId != null && repeats.equals(nextRepeats)) {
                return new Result(Status.OK, null);
            }
            UUID id = structureId == null ? UUID.randomUUID() : structureId;
            ManagedStructureLayout layout = null;
            Map<ChunkPosition, PartEntry> editedParts = parts;
            if (port != null) {
                ChunkPosition key = positionKey(port);
                PartEntry installed = parts.get(key);
                layout = ManagedStructureLayout.replacement(this, controller, port, installed, item);
                editedParts = Collections.singletonMap(key, installed);
            } else {
                boolean ready = true;
                if (!dismantle) {
                    layout = ManagedStructureLayout.open(this, controller, nextRepeats, parts);
                    ready = layout.advance(ManagedStructureJob.CELLS_PER_TICK * 4);
                }
                int cells = parts.size() + (layout == null ? 0 : layout.cells.size());
                if (!ready || cells > ManagedStructureJob.CELLS_PER_TICK) {
                    bind(id, controller);
                    job = new ManagedStructureJob(player.getUniqueID(), useStock, dismantle, nextRepeats, layout);
                    jobResult = new Result(Status.QUEUED, null);
                    retryAt = 0;
                    structureChanged(controller);
                    return jobResult;
                }
            }
            ManagedStructureEdit operation = applyBatch(player, controller, layout, id, editedParts, useStock);
            bind(id, controller);
            if (port == null) parts = operation.manifest;
            else parts.putAll(operation.manifest);
            boolean replacedJob = job != null;
            finish(dismantle, nextRepeats, controller);
            operation.notifyNeighbors();
            Result result = new Result(dismantle ? Status.DISMANTLED : Status.OK, null, null, operation.returned);
            if (replacedJob) jobResult = result;
            return result;
        } catch (RuntimeException failure) {
            return editFailure(failure);
        } finally {
            worldObj.captureBlockSnapshots = capture;
            editing = false;
        }
    }

    @Override public boolean canUpdate() {return true;}

    @Override public void updateEntity() {
        super.updateEntity();
        if (worldObj.isRemote || isInvalid() || job == null || editing || job.stopped != null
                || worldObj.getTotalWorldTime() < retryAt) return;
        EntityPlayer player = worldObj.func_152378_a(job.playerId);
        editing = true;
        try {
            tickJob(player);
        } catch (RuntimeException failure) {
            Result error = editFailure(failure);
            switch (error.status) {
                case INVALID_LAYOUT:
                case NOT_MANAGED_PART:
                case UNSUPPORTED_PREDICATE:
                case ROLLBACK_FAILED:
                    job.stopped = error.status;
                    saveProgress();
                    break;
                default:
                    retryAt = worldObj.getTotalWorldTime() + 20;
            }
            reportJob(player, error);
        } finally {
            editing = false;
        }
    }

    private void tickJob(EntityPlayer player) {
        if (player == null || player.isDead) {
            reportJob(null, new Result(Status.WAITING_FOR_PLAYER, null));
            retryAt = worldObj.getTotalWorldTime() + 20;
            return;
        }
        if (!canContinue(player)) throw new EditFailure(Status.DENIED, getCoords());
        IManagedStructureController controller = editController(player, job.dismantle);
        if (!job.prepare(this, controller, parts)) return;
        ManagedStructureJob.Batch batch = job.nextBatch(this, controller, parts);
        if (batch != null) {
            ManagedStructureEdit operation = applyBatch(player, controller, batch.layout, structureId, batch.previous, job.useStock);
            batch.previous.keySet().forEach(parts::remove);
            parts.putAll(operation.manifest);
            job.committed(operation.returned);
            saveProgress();
            operation.notifyNeighbors();
        }
        if (job.finished()) {
            Result result = new Result(job.dismantle ? Status.DISMANTLED : Status.OK, null, null, job.returned);
            finish(job.dismantle, job.settings, controller);
            reportJob(player, result);
        } else if (jobResult.status != Status.QUEUED) {
            reportJob(null, new Result(Status.QUEUED, null));
        }
    }

    private void reportJob(EntityPlayer player, Result result) {
        if (jobResult != null && jobResult.status == result.status && Objects.equals(jobResult.position, result.position)
                && ItemStack.areItemStacksEqual(jobResult.material, result.material) && jobResult.returned == result.returned) return;
        jobResult = result;
        if (player != null) player.addChatMessage(result.message());
    }

    private IManagedStructureController editController(EntityPlayer player, boolean dismantle) {
        if (structureId != null && !isLoaded(worldObj, controllerPos)) throw new EditFailure(Status.NOT_LOADED, controllerPos);
        IManagedStructureController controller = findController();
        if (controller == null && !dismantle) throw new EditFailure(Status.NO_CONTROLLER, controllerPos);
        IManagedStructureController access = controller == null ? controllerAt(controllerPos) : controller;
        if (access != null && !access.canEditManagedStructure(player)) throw new EditFailure(Status.DENIED, access.getCoords());
        return controller;
    }

    private ManagedStructureEdit applyBatch(EntityPlayer player, IManagedStructureController controller,
                                            ManagedStructureLayout layout, UUID id, Map<ChunkPosition, PartEntry> previous,
                                            boolean useStock) {
        World world = worldObj;
        boolean capture = world.captureBlockSnapshots;
        world.captureBlockSnapshots = false; // Forge item-use snapshots must not undo an independently committed batch.
        try {
            ManagedStructureEdit operation = new ManagedStructureEdit(this, player, controller, layout, id, previous,
                    useStock ? stock : player.inventory);
            operation.apply();
            return operation;
        } finally {
            world.captureBlockSnapshots = capture;
        }
    }

    private void bind(UUID id, IManagedStructureController controller) {
        if (structureId != null) return;
        structureId = id;
        controllerPos = controller.getCoords();
        controllerType = typeOf(controller);
        controllerFacing = (byte) controller.getFacing();
        parts = new LinkedHashMap<>();
    }

    private void finish(boolean dismantle, Map<Character, Integer> nextRepeats, IManagedStructureController controller) {
        if (dismantle) {
            if (controller == null) controller = controllerAt(controllerPos);
            structureId = null;
            controllerPos = null;
            controllerType = null;
            controllerFacing = 0;
            parts = Collections.emptyMap();
        }
        if (dismantle || !repeats.equals(nextRepeats)) selectedPorts.clear();
        repeats = dismantle ? Collections.emptyMap() : nextRepeats;
        job = null;
        structureChanged(controller);
    }

    private void saveProgress() {
        worldObj.getChunkFromBlockCoords(xCoord, zCoord).setChunkModified();
    }

    private void structureChanged(IManagedStructureController controller) {
        layoutRevision++;
        saveProgress();
        try {
            updateClientData();
            if (controller != null) controller.onStructureChange();
        } catch (RuntimeException failure) {
            FMLLog.log(Level.ERROR, failure, "Managed structure state update failed at %s", getCoords());
        }
    }

    private Result editFailure(RuntimeException failure) {
        if (failure instanceof EditFailure) {
            EditFailure edit = (EditFailure) failure;
            return new Result(edit.status, edit.pos, edit.material, 0);
        }
        if (failure instanceof IllegalArgumentException || failure instanceof UnsupportedOperationException) {
            FMLLog.warning("Managed structure at %s: %s", getCoords(), failure.getMessage());
            return new Result(Status.INVALID_LAYOUT, null);
        }
        FMLLog.log(Level.ERROR, failure, "Managed structure edit failed at %s", getCoords());
        return new Result(Status.WRITE_FAILED, null);
    }

    final boolean holds(IManagedStructureController controller) {
        return worldObj.isRemote ? clientBuilt : structureId != null && controller.getCoords().equals(controllerPos)
                && controllerType.equals(typeOf(controller));
    }

    final boolean isFormed(IManagedStructureController controller) {
        return !editing && job == null && holds(controller) && controller.getFacing() == controllerFacing;
    }

    final boolean contains(IManagedStructureController controller, int x, int y, int z) {
        return isFormed(controller) && parts.containsKey(new ChunkPosition(x, y, z));
    }

    final IManagedStructureController targetFor(ManagedStructurePart part) {
        if (editing || job != null || part.isInvalid() || !part.isInstalled() || !part.belongsTo(this, structureId)) return null;
        PartEntry entry = parts.get(new ChunkPosition(part.xCoord, part.yCoord, part.zCoord));
        if (entry == null || part.getMultiTileEntityID() != entry.id) return null;
        MultiTileEntityRegistry registry = MultiTileEntityRegistry.getRegistry(entry.registry);
        if (registry == null || part.getMultiTileEntityRegistryID() != registry.currentID()) return null;
        return findController();
    }

    final ManagedStructurePart ownedPart(ChunkCoordinates pos, UUID id) {
        if (!isLoaded(worldObj, pos)) return null;
        TileEntity tile = worldObj.getTileEntity(pos.posX, pos.posY, pos.posZ);
        if (!(tile instanceof ManagedStructurePart)) return null;
        ManagedStructurePart part = (ManagedStructurePart) tile;
        return !part.isInvalid() && part.belongsTo(this, id) ? part : null;
    }

    final IManagedStructureController findController() {
        if (worldObj == null || worldObj.isRemote) return null;
        if (structureId != null) {
            IManagedStructureController controller = controllerAt(controllerPos);
            return controller != null && controller.getFacing() == controllerFacing && controllerType.equals(typeOf(controller))
                    && getCoords().equals(controller.managedManagerPosition()) ? controller : null;
        }
        IManagedStructureController result = null;
        for (byte side : ALL_SIDES_VALID) {
            IManagedStructureController candidate = controllerAt(new ChunkCoordinates(xCoord + OFFX[side], yCoord + OFFY[side], zCoord + OFFZ[side]));
            if (candidate == null || !getCoords().equals(candidate.managedManagerPosition())) continue;
            if (result != null) return null;
            result = candidate;
        }
        return result;
    }

    private IManagedStructureController controllerAt(ChunkCoordinates pos) {
        if (!isLoaded(worldObj, pos)) return null;
        TileEntity tile = worldObj.getTileEntity(pos.posX, pos.posY, pos.posZ);
        return tile instanceof IManagedStructureController && !tile.isInvalid() ? (IManagedStructureController) tile : null;
    }

    private static String typeOf(IManagedStructureController controller) {
        MultiTileEntityRegistry registry = MultiTileEntityRegistry.getRegistry(controller.getMultiTileEntityRegistryID());
        return (registry == null ? controller.getClass().getName() : registry.mNameInternal) + "/" + controller.getMultiTileEntityID();
    }

    static boolean isWorldPosition(World world, int x, int y, int z) {
        return world != null && y >= 0 && y < world.getHeight()
                && x >= -30000000 && x < 30000000 && z >= -30000000 && z < 30000000;
    }

    static boolean isLoaded(World world, ChunkCoordinates pos) {
        return pos != null && isWorldPosition(world, pos.posX, pos.posY, pos.posZ)
                && world.blockExists(pos.posX, pos.posY, pos.posZ);
    }

    // ChunkCoordinates.hashCode collapses many positions on the same floor into the same bucket.
    static ChunkPosition positionKey(ChunkCoordinates pos) {return new ChunkPosition(pos.posX, pos.posY, pos.posZ);}
    static ChunkCoordinates coordinates(ChunkPosition key) {return new ChunkCoordinates(key.chunkPosX, key.chunkPosY, key.chunkPosZ);}

    final boolean canUse(EntityPlayer player) {
        return player != null && player.getDistanceSq(xCoord + 0.5, yCoord + 0.5, zCoord + 0.5) <= 64
                && canContinue(player);
    }

    final boolean canContinue(EntityPlayer player) {
        return worldObj != null && !worldObj.isRemote && player != null && player.worldObj == worldObj && !player.isDead
                && !isInvalid() && isLoaded(worldObj, getCoords())
                && worldObj.getTileEntity(xCoord, yCoord, zCoord) == this && allowInteraction(player)
                && ManagedStructureEdit.canEdit(worldObj, player, getCoords(), player.getHeldItem());
    }

    @Override public void addToolTips(List<String> tips, ItemStack stack, boolean detailed) {
        tips.add(StatCollector.translateToLocal("ktfru.managed.tip.build"));
        tips.add(StatCollector.translateToLocal("ktfru.managed.tip.resize"));
        tips.add(StatCollector.translateToLocal("ktfru.managed.tip.port"));
    }

    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        if (player == null) return false;
        if (worldObj.isRemote) return player.getHeldItem() == null || isManagedPartItem(player.getHeldItem());
        if (!canUse(player)) return false;
        ItemStack held = player.getHeldItem();
        ChunkCoordinates selected = selectedPorts.get(player);
        if (held != null) {
            if (!isManagedPartItem(held)) return false;
            if (selected == null || !parts.containsKey(positionKey(selected))) return openGUI(player);
            player.addChatMessage(replacePort(player, selected, held).message());
            return true;
        }
        if (player.isSneaking()) {
            player.addChatMessage(selectNextPort(player, selected).message());
        } else {
            return openGUI(player);
        }
        return true;
    }

    private static boolean isManagedPartItem(ItemStack held) {
        if (held == null) return false;
        MultiTileEntityRegistry registry = MultiTileEntityRegistry.getRegistry(Item.getIdFromItem(held.getItem()));
        if (registry == null || registry.getClassContainer(held.getItemDamage()) == null) return false;
        return registry.getClassContainer(held.getItemDamage()).mCanonicalTileEntity instanceof ManagedStructurePart;
    }

    final ChunkCoordinates selectedPort(EntityPlayer player) {return selectedPorts.get(player);}

    final void selectPort(EntityPlayer player, ChunkCoordinates pos) {selectedPorts.put(player, pos);}

    final boolean selectPortFromWorld(EntityPlayer player, ManagedStructurePart part) {
        if (editing || job != null || !part.belongsTo(this, structureId) || !allowInteraction(player)) return false;
        ChunkCoordinates pos = part.getCoords();
        ChunkPosition key = positionKey(pos);
        try {
            if (ManagedStructureLayout.port(findController(), key, parts.get(key)) == null) return false;
        } catch (EditFailure | IllegalArgumentException | UnsupportedOperationException failure) {
            return false;
        }
        selectPort(player, pos);
        if (canUse(player)) return openGUI(player);
        player.addChatMessage(new ChatComponentTranslation("ktfru.managed.port_selected_world", pos.posX, pos.posY, pos.posZ));
        return true;
    }

    final Map<ChunkPosition, Cell> replaceablePorts(IManagedStructureController controller) {
        if (structureId == null || job != null || controller == null) return Collections.emptyMap();
        IStringBaseStructure blueprint = controller.managedLayout();
        if (blueprint == null) return Collections.emptyMap();
        Map<Character, TileDesc[]> fixedOptions = new HashMap<>();
        Map<ChunkPosition, Cell> ports = new LinkedHashMap<>();
        parts.forEach((pos, installed) -> {
            Cell port = ManagedStructureLayout.port(controller, blueprint, pos, installed, fixedOptions);
            if (port != null) ports.put(pos, port);
        });
        return ports;
    }

    private Result selectNextPort(EntityPlayer player, ChunkCoordinates selected) {
        if (!hasStructure()) return new Result(Status.NOT_BUILT, null);
        List<ChunkPosition> ports;
        try {
            ports = new ArrayList<>(replaceablePorts(findController()).keySet());
        } catch (EditFailure | IllegalArgumentException | UnsupportedOperationException failure) {
            return new Result(Status.INVALID_LAYOUT, null);
        }
        if (ports.isEmpty()) return new Result(Status.INVALID_PORT, null);
        int previous = selected == null ? -1 : ports.indexOf(positionKey(selected));
        ChunkCoordinates next = coordinates(ports.get((previous + 1) % ports.size()));
        selectedPorts.put(player, next);
        return new Result(Status.PORT_SELECTED, next);
    }

    @Override public Object getGUIServer2(int id, EntityPlayer player) {
        return id == 0 && canUse(player) ? new ContainerManagedStructure(this, player) : null;
    }

    @SideOnly(Side.CLIENT)
    @Override public Object getGUIClient2(int id, EntityPlayer player) {
        return id == 0 ? new GuiManagedStructure(new ContainerManagedStructure(this, player)) : null;
    }

    @Override public long onToolClick2(String tool, long durability, long quality, Entity actor, List<String> chat,
                                      IInventory inventory, boolean sneaking, ItemStack stack, byte side, float x, float y, float z) {
        if (worldObj.isRemote || !(actor instanceof EntityPlayer)) return 0;
        EntityPlayer player = (EntityPlayer) actor;
        Result result;
        if (TOOL_builderwand.equals(tool)) result = sneaking ? dismantle(player) : buildOrRepair(player);
        else if (TOOL_screwdriver.equals(tool)) {
            IManagedStructureController controller = findController();
            Character layer = controller == null ? null : controller.managedInteractionLayer();
            if (layer == null || structureId == null) return 0;
            Map<Character, Integer> next = new HashMap<>(repeats);
            next.put(layer, repeats(layer) + (sneaking ? -1 : 1));
            result = resize(player, next);
        } else return super.onToolClick2(tool, durability, quality, actor, chat, inventory, sneaking, stack, side, x, y, z);
        player.addChatMessage(result.message());
        return result.succeeded() || result.status == Status.QUEUED ? 10 : 0;
    }

    @Override public boolean removedByPlayer(World world, EntityPlayer player, boolean harvest) {
        return !hasStructure() && !editing && super.removedByPlayer(world, player, harvest);
    }
    @Override public boolean prepareToMove() {return !hasStructure() && !editing && super.prepareToMove();}
    @Override public boolean setToAir() {return !hasStructure() && !editing && super.setToAir();}
    @Override public boolean canEntityDestroy(Entity entity) {return !hasStructure() && !editing;}
    @Override public float getBlockHardness() {return hasStructure() ? -1 : super.getBlockHardness();}
    @Override public float getPlayerRelativeBlockHardness(EntityPlayer player, float original) {
        return hasStructure() ? 0 : super.getPlayerRelativeBlockHardness(player, original);
    }
    @Override public void onExploded(Explosion explosion) {setToAir();}
    @Override public boolean breakBlock() {
        if (!worldObj.isRemote) {
            for (int slot = 0; slot < STOCK_SLOTS; slot++) {
                ItemStack stack = stock.getStackInSlotOnClosing(slot);
                if (stack != null) ST.drop(worldObj, getCoords(), stack);
            }
        }
        return false;
    }
    @Override public ArrayListNoNulls<ItemStack> getDrops(int fortune, boolean silkTouch) {
        return hasStructure() ? new ArrayListNoNulls<>() : super.getDrops(fortune, silkTouch);
    }
    @Override public boolean allowCovers(byte side) {return false;}
    @Override public byte getVisualData() {return (byte) (hasStructure() ? 1 : 0);}
    @Override public void setVisualData(byte data) {clientBuilt = data != 0;}
    @Override public ITexture getTexture2(Block block, int pass, byte side, boolean[] renderSide) {
        return renderSide[side] ? BlockTextureDefault.get(Textures.BlockIcons.HATCH, mRGBa) : null;
    }

    @Override public void writeToNBT2(NBTTagCompound tag) {
        super.writeToNBT2(tag);
        NBTTagList stockTags = new NBTTagList();
        for (int slot = 0; slot < STOCK_SLOTS; slot++) {
            ItemStack stack = stock.getStackInSlot(slot);
            if (stack == null) continue;
            NBTTagCompound entry = new NBTTagCompound();
            stack.writeToNBT(entry);
            entry.setByte("Slot", (byte) slot);
            stockTags.appendTag(entry);
        }
        if (stockTags.tagCount() > 0) tag.setTag(NBT_STOCK, stockTags);
        if (structureId == null) return;
        NBTTagCompound state = new NBTTagCompound();
        state.setLong("most", structureId.getMostSignificantBits());
        state.setLong("least", structureId.getLeastSignificantBits());
        writePos(state, controllerPos);
        state.setString("controller", controllerType);
        state.setByte("facing", controllerFacing);
        state.setTag("layers", writeRepeats(repeats));
        if (job != null) {
            NBTTagCompound pending = new NBTTagCompound();
            pending.setLong("playerMost", job.playerId.getMostSignificantBits());
            pending.setLong("playerLeast", job.playerId.getLeastSignificantBits());
            pending.setBoolean("stock", job.useStock);
            pending.setBoolean("dismantle", job.dismantle);
            pending.setTag("layers", writeRepeats(job.settings));
            pending.setInteger("returned", job.returned);
            if (job.stopped != null) pending.setString("stopped", job.stopped.name());
            state.setTag("job", pending);
        }
        if (parts.size() > LEGACY_PARTS_LIMIT) writePackedParts(state);
        else writeLegacyParts(state);
        tag.setTag(NBT_STATE, state);
    }

    private void writePackedParts(NBTTagCompound state) {
        Map<String, Integer> palette = new HashMap<>();
        NBTTagList registries = new NBTTagList();
        int[] packed = new int[parts.size() * PART_WORDS];
        int index = 0;
        for (Map.Entry<ChunkPosition, PartEntry> entry : parts.entrySet()) {
            ChunkPosition pos = entry.getKey();
            PartEntry part = entry.getValue();
            int registry = palette.computeIfAbsent(part.registry, name -> {
                int next = registries.tagCount();
                registries.appendTag(new NBTTagString(name));
                return next;
            });
            packed[index++] = pos.chunkPosX;
            packed[index++] = pos.chunkPosY;
            packed[index++] = pos.chunkPosZ;
            packed[index++] = (part.symbol << 16) | (part.id & 0xffff);
            // The high bit records the presence of usage for entries carried over from older saves.
            packed[index++] = part.usage == null ? registry : registry | Integer.MIN_VALUE;
            packed[index++] = part.usage == null ? 0 : part.usage;
            packed[index++] = part.design;
        }
        state.setTag("registries", registries);
        state.setIntArray("packedParts", packed);
    }

    private void writeLegacyParts(NBTTagCompound state) {
        NBTTagList list = new NBTTagList();
        parts.forEach((pos, part) -> {
            NBTTagCompound entry = new NBTTagCompound();
            writePos(entry, coordinates(pos));
            entry.setInteger("symbol", part.symbol);
            entry.setString("registry", part.registry);
            entry.setShort("id", part.id);
            if (part.usage != null) {
                entry.setInteger("usage", part.usage);
                entry.setInteger("design", part.design);
            }
            list.appendTag(entry);
        });
        state.setTag("parts", list);
    }

    @Override public void readFromNBT2(NBTTagCompound tag) {
        super.readFromNBT2(tag);
        for (int slot = 0; slot < STOCK_SLOTS; slot++) stock.getStackInSlotOnClosing(slot);
        NBTTagList stockTags = tag.getTagList(NBT_STOCK, 10);
        for (int i = 0; i < stockTags.tagCount(); i++) {
            NBTTagCompound entry = stockTags.getCompoundTagAt(i);
            int slot = entry.getByte("Slot");
            if (slot >= 0 && slot < STOCK_SLOTS) stock.setInventorySlotContents(slot, ItemStack.loadItemStackFromNBT(entry));
        }
        structureId = null;
        controllerPos = null;
        controllerType = null;
        repeats = Collections.emptyMap();
        parts = Collections.emptyMap();
        job = null;
        jobResult = null;
        retryAt = 0;
        if (!tag.hasKey(NBT_STATE, 10)) return;
        NBTTagCompound state = tag.getCompoundTag(NBT_STATE);
        structureId = new UUID(state.getLong("most"), state.getLong("least"));
        controllerPos = readPos(state);
        controllerType = state.getString("controller");
        controllerFacing = state.getByte("facing");
        repeats = readRepeats(state.getCompoundTag("layers"));
        parts = new LinkedHashMap<>();
        if (state.hasKey("packedParts", 11)) readPackedParts(state);
        else readLegacyParts(state);
        if (state.hasKey("job", 10)) {
            NBTTagCompound pending = state.getCompoundTag("job");
            UUID playerId = new UUID(pending.getLong("playerMost"), pending.getLong("playerLeast"));
            job = new ManagedStructureJob(playerId, pending.getBoolean("stock"), pending.getBoolean("dismantle"),
                    readRepeats(pending.getCompoundTag("layers")), null);
            job.returned = pending.getInteger("returned");
            if (pending.hasKey("stopped", 8)) {
                try {
                    job.stopped = Status.valueOf(pending.getString("stopped"));
                } catch (IllegalArgumentException ignored) {
                    job.stopped = Status.INVALID_LAYOUT;
                }
            }
            jobResult = new Result(job.stopped == null ? Status.QUEUED : job.stopped, null);
        }
    }

    private void readPackedParts(NBTTagCompound state) {
        NBTTagList registries = state.getTagList("registries", 8);
        String[] names = new String[registries.tagCount()];
        for (int i = 0; i < names.length; i++) names[i] = registries.getStringTagAt(i);
        int[] packed = state.getIntArray("packedParts");
        for (int offset = 0; offset + PART_WORDS <= packed.length; offset += PART_WORDS) {
            int flags = packed[offset + 4];
            int registry = flags & Integer.MAX_VALUE;
            if (registry >= names.length) continue;
            int descriptor = packed[offset + 3];
            ChunkPosition pos = new ChunkPosition(packed[offset], packed[offset + 1], packed[offset + 2]);
            parts.put(pos, new PartEntry((char) (descriptor >>> 16), names[registry], (short) descriptor,
                    flags < 0 ? packed[offset + 5] : null, packed[offset + 6]));
        }
    }

    private void readLegacyParts(NBTTagCompound state) {
        NBTTagList list = state.getTagList("parts", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            parts.put(positionKey(readPos(entry)), new PartEntry((char) entry.getInteger("symbol"), entry.getString("registry"), entry.getShort("id"),
                    entry.hasKey("usage", 3) ? entry.getInteger("usage") : null, entry.getInteger("design")));
        }
    }

    private static NBTTagCompound writeRepeats(Map<Character, Integer> repeats) {
        NBTTagCompound layers = new NBTTagCompound();
        repeats.forEach((key, count) -> layers.setInteger(key.toString(), count));
        return layers;
    }

    private static Map<Character, Integer> readRepeats(NBTTagCompound layers) {
        Map<Character, Integer> repeats = new HashMap<>();
        for (Object key : layers.func_150296_c()) {
            String name = (String) key;
            if (name.length() == 1) repeats.put(name.charAt(0), layers.getInteger(name));
        }
        return repeats;
    }

    private static void writePos(NBTTagCompound tag, ChunkCoordinates pos) {
        tag.setInteger("x", pos.posX);
        tag.setInteger("y", pos.posY);
        tag.setInteger("z", pos.posZ);
    }

    private static ChunkCoordinates readPos(NBTTagCompound tag) {
        return new ChunkCoordinates(tag.getInteger("x"), tag.getInteger("y"), tag.getInteger("z"));
    }

    @Override public String getTileEntityName() {return "ktfru.multitileentity.multiblock.managed.manager";}

    public enum Status {
        OK, DISMANTLED, NOT_BUILT, INCOMPLETE, PORT_SELECTED, INVALID_PORT, INVALID_LAYOUT, NOT_MANAGED_PART,
        UNSUPPORTED_PREDICATE, NOT_LOADED, OCCUPIED, CONDITION, PART_IN_USE, MISSING_MATERIAL, INVENTORY_FULL,
        INVENTORY_CHANGED, NO_CONTROLLER, DENIED, BUSY, WRITE_FAILED, ROLLBACK_FAILED, QUEUED, WAITING_FOR_PLAYER
    }

    public static final class Result {
        public final Status status;
        public final ChunkCoordinates position;
        public final ItemStack material;
        public final int returned;

        Result(Status status, ChunkCoordinates position) {this(status, position, null, 0);}

        Result(Status status, ChunkCoordinates position, ItemStack material, int returned) {
            this.status = status;
            this.position = position == null ? null : new ChunkCoordinates(position);
            this.material = material == null ? null : material.copy();
            this.returned = returned;
        }

        public boolean succeeded() {return status == Status.OK || status == Status.DISMANTLED;}
        public ChatComponentTranslation message() {
            String key = "ktfru.managed." + status.name().toLowerCase(Locale.ROOT);
            ChatComponentTranslation message;
            if (material != null) message = new ChatComponentTranslation("ktfru.managed.missing_named", material.getDisplayName());
            else if (status == Status.DISMANTLED) message = new ChatComponentTranslation("ktfru.managed.returned", returned);
            else message = new ChatComponentTranslation(key);
            return position == null ? message : new ChatComponentTranslation("ktfru.managed.at", message,
                    position.posX, position.posY, position.posZ);
        }
    }

    static final class EditFailure extends RuntimeException {
        final Status status;
        final ChunkCoordinates pos;
        final ItemStack material;

        EditFailure(Status status, ChunkCoordinates pos) {this(status, pos, null);}

        EditFailure(Status status, ChunkCoordinates pos, ItemStack material) {
            super(status.name());
            this.status = status;
            this.pos = pos;
            this.material = material;
        }
    }
}
