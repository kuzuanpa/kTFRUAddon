package cn.kuzuanpa.ktfruaddon.api.tile;

import cn.kuzuanpa.ktfruaddon.api.code.ItemType;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import java.util.function.Predicate;

import static gregapi.data.CS.*;

public interface IResearchDatabase {
    boolean isItemUnlocked(ItemType stack);

    /** Returns whether the database contains completed research for the exact print ID. */
    boolean isResearchUnlocked(int id);

    static boolean isResearchUnlockedAdjacent(TileEntity machine, int id) {
        return hasAdjacentDatabase(machine, database -> database.isResearchUnlocked(id));
    }

    static boolean hasAdjacentDatabase(TileEntity machine, Predicate<IResearchDatabase> matches) {
        World world = machine.getWorldObj();
        if (world == null) return false;
        for (byte side : ALL_SIDES_VALID) {
            int x = machine.xCoord + OFFX[side], y = machine.yCoord + OFFY[side], z = machine.zCoord + OFFZ[side];
            if (!world.blockExists(x, y, z)) continue;
            TileEntity tile = world.getTileEntity(x, y, z);
            if (tile instanceof IResearchDatabase && !tile.isInvalid() && matches.test((IResearchDatabase) tile)) return true;
        }
        return false;
    }
}
