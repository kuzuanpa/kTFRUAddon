package cn.kuzuanpa.ktfruaddon.api.research;

import cn.kuzuanpa.ktfruaddon.api.code.ItemType;
import cn.kuzuanpa.ktfruaddon.api.tile.part.IMultiBlockPart;
import gregapi.block.multitileentity.MultiTileEntityRegistry;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.tileentity.TileEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ResearchItemManager {
    public static Map<Byte,Map<Short, List<ItemType>>> data = new HashMap<>();

    // Each registry/meta has its own canonical tile, even when several tiers share a class.
    private static final Set<TileEntity> partUpgrades = Collections.newSetFromMap(new IdentityHashMap<>());

    @Nullable
    private static TileEntity getPart(ItemType stack) {
        if (!(stack.item instanceof ItemBlock)) return null;
        TileEntity tile = MultiTileEntityRegistry.getCanonicalTileEntity(Item.getIdFromItem(stack.item), stack.meta);
        return tile instanceof MultiTileEntityMultiBlockPart || tile instanceof IMultiBlockPart ? tile : null;
    }

    static void registerPartUpgrade(ItemType stack) {
        TileEntity part = getPart(stack);
        if (part == null) throw new IllegalArgumentException("Expected a multiblock part: " + stack.meta);
        partUpgrades.add(part);
    }

    /** Only ordinary multiblock parts bypass the database, not arbitrary unlisted outputs. */
    public static boolean requiresResearch(ItemType output) {
        TileEntity part = getPart(output);
        return part == null || partUpgrades.contains(part);
    }

    @Nullable
    public static List<ItemType> getItems(byte treeID, short researchItemID){
        if (data.get(treeID) == null)return null;
        return data.get(treeID).get(researchItemID);
    }

    public static void addItemData(byte treeID, short researchItemID, ItemType stack){
        data.putIfAbsent(treeID, new HashMap<>());
        Map<Short, List<ItemType>> tree = data.get(treeID);
        tree.putIfAbsent(researchItemID,new ArrayList<>());
        if(!tree.get(researchItemID).contains(stack)) tree.get(researchItemID).add(stack);
    }
}
