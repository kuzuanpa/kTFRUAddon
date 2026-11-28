package cn.kuzuanpa.ktfruaddon.api.tile.structure.managed;

import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import gregapi.block.multitileentity.IMultiTileEntity;
import gregapi.tileentity.multiblocks.ITileEntityMultiBlockController;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;

import java.util.Map;

import static gregapi.data.CS.*;

/**
 * Implements the machine side of a managed structure on an existing GT6 controller.
 * The layout is anchored at this machine with its current facing. An adjacent
 * {@link ManagedStructureManager} owns construction and protection. Parts forward I/O
 * to the machine through the usual GT6 interfaces it exposes.
 */
public interface IManagedStructureController extends ITileEntityMultiBlockController, IMultiTileEntity {
    /** Reuse a string layout that exposes concrete cells through openLayout. */
    IStringBaseStructure managedLayout();
    short getFacing();
    boolean allowInteraction(Entity player);

    /** One adjacent block. Machines can designate a different side from their front. */
    default ChunkCoordinates managedManagerPosition() {
        short side = getFacing();
        return side >= 0 && side < 6
                ? new ChunkCoordinates(getX() + OFFX[side], getY() + OFFY[side], getZ() + OFFZ[side]) : null;
    }

    /** Optional single layer controlled by the manager's screwdriver shortcut. */
    default Character managedInteractionLayer() {return null;}

    /** Checks a player's request to edit the structure. */
    default boolean canEditManagedStructure(EntityPlayer player) {return allowInteraction(player);}

    /** Checked on each work tick. Override to pause construction while the machine is busy. */
    default boolean canContinueManagedStructure() {return true;}

    /**
     * Checks machine-specific conditions after construction writes and before formation is committed.
     * The manager retries a failed check. Do not mutate the layout or load chunks in this callback.
     */
    default boolean afterManagedStructureCheck(Map<Character, Integer> repeats) {return true;}

    default ManagedStructureManager managedManager() {
        World world = getWorld();
        ChunkCoordinates pos = managedManagerPosition();
        if (!ManagedStructureManager.isLoaded(world, pos)) return null;
        TileEntity tile = world.getTileEntity(pos.posX, pos.posY, pos.posZ);
        return tile instanceof ManagedStructureManager ? (ManagedStructureManager) tile : null;
    }

    /** Machine-side facing tools can use this to lock the facing while the manager owns a structure. */
    default boolean hasManagedStructure() {
        ManagedStructureManager manager = managedManager();
        return manager != null && manager.holds(this);
    }

    /** Reads committed formation without scanning the structure, including when force is true. */
    default boolean checkManagedStructure(boolean force) {
        ManagedStructureManager manager = managedManager();
        return manager != null && manager.isFormed(this);
    }

    /** Delegate GT's isInsideStructure to this method for exact port routing. */
    default boolean isInsideManagedStructure(int x, int y, int z) {
        ManagedStructureManager manager = managedManager();
        return manager != null && manager.contains(this, x, y, z);
    }
}
