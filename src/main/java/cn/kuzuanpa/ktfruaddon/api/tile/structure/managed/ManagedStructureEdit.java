package cn.kuzuanpa.ktfruaddon.api.tile.structure.managed;

import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureLayout.Cell;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureLayout.PartEntry;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import cpw.mods.fml.common.FMLLog;
import gregapi.block.IBlockPlacable;
import gregapi.block.multitileentity.MultiTileEntityRegistry;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.world.BlockEvent;
import org.apache.logging.log4j.Level;
import net.minecraft.world.ChunkPosition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureManager.*;

/** Preflight, reversible world writes, and inventory settlement for one batch. */
final class ManagedStructureEdit {
    private final ManagedStructureManager manager;
    private final EntityPlayer player;
    private final IManagedStructureController controller;
    private final ManagedStructureLayout layout;
    private final World world;
    private final IInventory materials;
    private final UUID id;
    private final List<Change> changes = new ArrayList<>();
    private final ItemStack[] originalInventory, nextInventory;
    final Map<ChunkPosition, PartEntry> manifest;
    int returned;

    ManagedStructureEdit(ManagedStructureManager manager, EntityPlayer player, IManagedStructureController controller,
                         ManagedStructureLayout layout, UUID id, Map<ChunkPosition, PartEntry> previous, IInventory materials) {
        this.manager = manager;
        this.player = player;
        this.controller = controller;
        this.layout = layout;
        this.world = manager.getWorld();
        this.id = id;
        this.materials = materials;
        int slots = materials instanceof InventoryPlayer ? ((InventoryPlayer) materials).mainInventory.length : materials.getSizeInventory();
        originalInventory = new ItemStack[slots];
        for (int i = 0; i < slots; i++) {
            ItemStack stack = materials.getStackInSlot(i);
            originalInventory[i] = stack == null ? null : stack.copy();
        }
        nextInventory = copyInventory(originalInventory);
        manifest = layout == null ? Collections.emptyMap() : layout.manifest();
        LinkedHashSet<ChunkPosition> positions = new LinkedHashSet<>(previous.keySet());
        if (layout != null) positions.addAll(layout.cells.keySet());
        for (ChunkPosition key : positions) {
            Cell cell = layout == null ? null : layout.cells.get(key);
            PartEntry installed = previous.get(key);
            ChunkCoordinates pos = coordinates(key);
            if (installed != null && installed.samePlacement(cell)) continue;
            if (!isLoaded(world, pos)) throw new EditFailure(Status.NOT_LOADED, pos);
            prepare(pos, cell == null ? null : cell.chosen);
        }
        prepareMaterials();
    }

    private void prepare(ChunkCoordinates pos, TileDesc expected) {
        int x = pos.posX, y = pos.posY, z = pos.posZ;
        ManagedStructurePart old = manager.ownedPart(pos, id);
        if (old == null && expected == null) return; // Missing or foreign blocks in the old manifest are left alone.
        boolean reuse = old != null && old.isInstalled() && expected != null && old.matches(expected);
        if (reuse && old.assignedTo(controller, expected)) return;
        if (!reuse && old != null && !old.canRemoveFromManagedStructure()) throw new EditFailure(Status.PART_IN_USE, pos);
        if (old == null && (world.getBlock(x, y, z) != Blocks.air || world.getTileEntity(x, y, z) != null)) {
            throw new EditFailure(Status.OCCUPIED, pos);
        }
        ItemStack material = expected == null ? null : expected.aRegistry.getItem(expected.aRegistryMeta);
        if (!canEdit(world, player, pos, material == null ? player.getHeldItem() : material)) {
            throw new EditFailure(Status.DENIED, pos);
        }
        if (old == null && !world.checkNoEntityCollision(AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + 1, z + 1))) {
            throw new EditFailure(Status.OCCUPIED, pos);
        }
        changes.add(new Change(pos, old, expected, material, reuse));
    }

    static boolean canEdit(World world, EntityPlayer player, ChunkCoordinates pos, ItemStack item) {
        return world.canMineBlock(player, pos.posX, pos.posY, pos.posZ)
                && player.canPlayerEdit(pos.posX, pos.posY, pos.posZ, 1, item);
    }

    private void prepareMaterials() {
        List<ItemStack> refunds = new ArrayList<>();
        for (Change change : changes) {
            if (change.reuse || change.old == null || !change.old.wasPaid()) continue;
            MultiTileEntityRegistry registry = change.oldRegistry;
            if (registry == null) throw new EditFailure(Status.WRITE_FAILED, change.pos);
            refunds.add(registry.getItem(change.old.getMultiTileEntityID(), change.old.writeItemNBT(new NBTTagCompound())));
        }
        for (Change change : changes) {
            if (change.reuse || change.material == null) continue;
            change.input = takeOne(nextInventory, change.material);
            if (change.input != null) continue;
            // A moving end cap can reuse a paid part removed elsewhere by the same edit.
            change.input = takeRefund(refunds, change.material);
            if (change.input == null) throw new EditFailure(Status.MISSING_MATERIAL, change.pos, change.material);
        }
        returned = refunds.size();
        for (ItemStack refund : refunds) {
            if (!storeOne(nextInventory, refund, materials.getInventoryStackLimit())) {
                throw new EditFailure(Status.INVENTORY_FULL, null);
            }
        }
    }

    void apply() {
        List<Change> started = new ArrayList<>();
        List<BlockSnapshot> placements = new ArrayList<>();
        try {
            for (Change change : changes) {
                if (change.reuse || change.old == null) continue;
                ChunkCoordinates pos = change.pos;
                if (MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(pos.posX, pos.posY, pos.posZ, world,
                        change.snapshot.getReplacedBlock(), change.oldMeta, player))) throw new EditFailure(Status.DENIED, pos);
            }
            for (Change change : changes) {
                if (!change.stillOriginal() || !change.samePartState()) throw new EditFailure(Status.WRITE_FAILED, change.pos);
                started.add(change);
                change.write();
                if (!change.reuse && change.expected != null) placements.add(change.snapshot);
            }
            if (!placements.isEmpty()) {
                BlockEvent.PlaceEvent event = placements.size() == 1
                        ? ForgeEventFactory.onPlayerBlockPlace(player, placements.get(0), ForgeDirection.UNKNOWN)
                        : ForgeEventFactory.onPlayerMultiBlockPlace(player, placements, ForgeDirection.UNKNOWN);
                if (event.isCanceled()) {
                    BlockSnapshot denied = placements.get(0);
                    throw new EditFailure(Status.DENIED, new ChunkCoordinates(denied.x, denied.y, denied.z));
                }
            }
            validateWritten();
            if (!manager.canContinue(player)) throw new EditFailure(Status.DENIED, manager.getCoords());
            if (!inventoryUnchanged()) {
                throw new EditFailure(Status.INVENTORY_CHANGED, null);
            }
        } catch (RuntimeException failure) {
            ChunkCoordinates failed = rollback(started);
            if (failed != null) {
                FMLLog.log(Level.ERROR, failure, "Managed structure rollback failed at %s", failed);
                throw new EditFailure(Status.ROLLBACK_FAILED, failed);
            }
            throw failure;
        }
        for (int i = 0; i < nextInventory.length; i++) {
            if (!ItemStack.areItemStacksEqual(originalInventory[i], nextInventory[i])) {
                materials.setInventorySlotContents(i, nextInventory[i]);
            }
        }
        materials.markDirty();
        for (Change change : changes) if (!change.reuse && change.placed != null) change.placed.finishInstallation(true);
    }

    private void validateWritten() {
        for (Change change : changes) if (!change.written()) throw new EditFailure(Status.WRITE_FAILED, change.pos);
        if (layout == null) return;
        ChunkCoordinates main = controller.getCoords();
        if (!isLoaded(world, main) || world.getTileEntity(main.posX, main.posY, main.posZ) != controller
                || controller.getFacing() != layout.context.facing || !manager.getCoords().equals(controller.managedManagerPosition())) {
            throw new EditFailure(Status.NO_CONTROLLER, main);
        }
        for (Map.Entry<ChunkPosition, Cell> entry : layout.cells.entrySet()) {
            Cell cell = entry.getValue();
            if (cell.chosen != null) continue;
            ChunkCoordinates pos = coordinates(entry.getKey());
            if (!isLoaded(world, pos)) throw new EditFailure(Status.NOT_LOADED, pos);
            if (!cell.predicate.check(layout.context, pos.posX, pos.posY, pos.posZ)) throw new EditFailure(Status.CONDITION, pos);
        }
    }

    private ChunkCoordinates rollback(List<Change> started) {
        ChunkCoordinates failed = null;
        boolean restoring = world.restoringBlockSnapshots;
        world.restoringBlockSnapshots = true;
        try {
            for (int i = started.size() - 1; i >= 0; i--) {
                Change change = started.get(i);
                try {
                    if (!change.restore()) failed = change.pos;
                } catch (RuntimeException error) {
                    failed = change.pos;
                    FMLLog.log(Level.ERROR, error, "Could not restore managed part at %s", change.pos);
                }
            }
        } finally {
            world.restoringBlockSnapshots = restoring;
        }
        return failed;
    }

    void notifyNeighbors() {
        for (Change change : changes) {
            ChunkCoordinates pos = change.pos;
            try {
                ManagedStructurePart part = change.reuse ? change.old : change.placed;
                if (part != null) world.getChunkFromBlockCoords(pos.posX, pos.posZ).setChunkModified();
                world.markAndNotifyBlock(pos.posX, pos.posY, pos.posZ, null,
                        change.snapshot.getReplacedBlock(), world.getBlock(pos.posX, pos.posY, pos.posZ), 3);
            } catch (RuntimeException error) {
                FMLLog.log(Level.ERROR, error, "Managed structure neighbor update failed at %s", pos);
            }
        }
    }

    private static ItemStack[] copyInventory(ItemStack[] inventory) {
        ItemStack[] result = new ItemStack[inventory.length];
        for (int i = 0; i < inventory.length; i++) if (inventory[i] != null) result[i] = inventory[i].copy();
        return result;
    }

    private boolean inventoryUnchanged() {
        for (int i = 0; i < originalInventory.length; i++) {
            if (!ItemStack.areItemStacksEqual(originalInventory[i], materials.getStackInSlot(i))) return false;
        }
        return true;
    }

    private static boolean samePartItem(ItemStack stack, ItemStack material) {
        return stack != null && stack.stackSize > 0 && stack.isItemEqual(material);
    }

    private static ItemStack takeOne(ItemStack[] inventory, ItemStack material) {
        for (int i = inventory.length - 1; i >= 0; i--) {
            if (!samePartItem(inventory[i], material)) continue;
            ItemStack input = inventory[i].splitStack(1);
            if (inventory[i].stackSize == 0) inventory[i] = null;
            return input;
        }
        return null;
    }

    private static ItemStack takeRefund(List<ItemStack> refunds, ItemStack material) {
        for (int i = 0; i < refunds.size(); i++) {
            if (samePartItem(refunds.get(i), material)) return refunds.remove(i);
        }
        return null;
    }

    private static boolean storeOne(ItemStack[] inventory, ItemStack material, int stackLimit) {
        for (ItemStack stack : inventory) {
            if (!samePartItem(stack, material) || !ItemStack.areItemStackTagsEqual(stack, material) || stack.stackSize >= Math.min(stackLimit, stack.getMaxStackSize())) continue;
            stack.stackSize++;
            return true;
        }
        for (int i = 0; i < inventory.length; i++) {
            if (inventory[i] != null) continue;
            inventory[i] = material;
            return true;
        }
        return false;
    }

    private final class Change {
        final ChunkCoordinates pos;
        final int x, y, z, oldMeta;
        final ManagedStructurePart old;
        final MultiTileEntityRegistry oldRegistry;
        final TileDesc expected;
        final ItemStack material;
        final boolean reuse;
        final BlockSnapshot snapshot;
        final NBTTagCompound oldNBT;
        ManagedStructurePart placed;
        ItemStack input;

        Change(ChunkCoordinates pos, ManagedStructurePart old, TileDesc expected, ItemStack material, boolean reuse) {
            this.pos = pos;
            x = pos.posX;
            y = pos.posY;
            z = pos.posZ;
            this.old = old;
            this.expected = expected;
            this.material = material;
            this.reuse = reuse;
            oldRegistry = old == null ? null : MultiTileEntityRegistry.getRegistry(old.getMultiTileEntityRegistryID());
            oldNBT = old == null ? null : new NBTTagCompound();
            if (old != null) old.writeToNBT(oldNBT);
            oldMeta = world.getBlockMetadata(x, y, z);
            snapshot = new BlockSnapshot(world, x, y, z, world.getBlock(x, y, z), oldMeta, oldNBT);
        }

        boolean stillOriginal() {
            return isLoaded(world, pos) && world.getTileEntity(x, y, z) == old
                    && world.getBlock(x, y, z) == snapshot.getReplacedBlock() && world.getBlockMetadata(x, y, z) == oldMeta;
        }

        boolean samePartState() {
            if (old == null) return true;
            NBTTagCompound current = new NBTTagCompound();
            old.writeToNBT(current);
            return oldNBT.equals(current);
        }

        void write() {
            if (reuse) {
                old.bind(manager, id, controller, expected);
                return;
            }
            if (old != null && !world.setBlock(x, y, z, Blocks.air, 0, 2)) throw new EditFailure(Status.WRITE_FAILED, pos);
            if (expected == null) return;
            NBTTagCompound tags = input.hasTagCompound() ? (NBTTagCompound) input.getTagCompound().copy() : null;
            if (tags != null) tags.removeTag(ManagedStructurePart.NBT_MANAGED);
            if (!place(expected.aRegistry, expected.aRegistryMeta, tags)) throw new EditFailure(Status.WRITE_FAILED, pos);
            TileEntity tile = world.getTileEntity(x, y, z);
            if (!(tile instanceof ManagedStructurePart)) throw new EditFailure(Status.WRITE_FAILED, pos);
            placed = (ManagedStructurePart) tile;
            if (!placed.matches(expected)) throw new EditFailure(Status.WRITE_FAILED, pos);
            placed.beginInstallation();
            placed.bind(manager, id, controller, expected);
        }

        boolean written() {
            if (!isLoaded(world, pos)) return false;
            if (expected == null) return world.getBlock(x, y, z) == Blocks.air && world.getTileEntity(x, y, z) == null;
            ManagedStructurePart part = reuse ? old : placed;
            return part != null && world.getTileEntity(x, y, z) == part && part.matches(expected) && part.assignedTo(controller, expected);
        }

        boolean restore() {
            if (!isLoaded(world, pos)) return false;
            TileEntity current = world.getTileEntity(x, y, z);
            if (reuse && current == old) {
                old.readFromNBT((NBTTagCompound) oldNBT.copy());
                old.markDirty();
                return true;
            }
            if (current == old && old != null && stillOriginal()) return true;
            if (current != placed && (current != null || world.getBlock(x, y, z) != Blocks.air)) return false;
            if (current != null && !world.setBlock(x, y, z, Blocks.air, 0, 2)) return false;
            if (old == null) return world.getBlock(x, y, z) == Blocks.air;
            return oldRegistry != null && place(oldRegistry, old.getMultiTileEntityID(), oldNBT)
                    && world.getBlock(x, y, z) == snapshot.getReplacedBlock() && world.getBlockMetadata(x, y, z) == oldMeta
                    && manager.ownedPart(pos, id) != null;
        }

        private boolean place(MultiTileEntityRegistry registry, short tileId, NBTTagCompound data) {
            return ((IBlockPlacable) registry.mBlock).placeBlock(world, x, y, z, (byte) 6, tileId,
                    data == null ? null : (NBTTagCompound) data.copy(), false, false);
        }
    }
}
