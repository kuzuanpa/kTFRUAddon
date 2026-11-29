package cn.kuzuanpa.ktfruaddon.space.dyson;

import cn.kuzuanpa.ktfruaddon.api.item.ItemList;
import cn.kuzuanpa.ktfruaddon.api.research.ResearchProject;
import cn.kuzuanpa.ktfruaddon.api.research.ResearchTree;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.util.UUID;

public final class DysonResearch {
    private DysonResearch() {}

    public static boolean canPlan(EntityPlayerMP player) {
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack == null || !ItemList.ResearchViewer.equal(stack, false, true)) continue;
            NBTTagCompound tag = stack.getTagCompound();
            if (tag == null || !tag.hasKey("UUIDup", 4) || !tag.hasKey("UUIDdown", 4)) continue;
            ResearchTree tree = ResearchTree.allTreeUUIDsServer.get(new UUID(tag.getLong("UUIDup"), tag.getLong("UUIDdown")));
            if (tree != null && completed(tree, 22) && completed(tree, 39)) return true;
        }
        return false;
    }

    private static boolean completed(ResearchTree tree, int printId) {
        for (ResearchProject project : tree.allResearch.values()) {
            if (project.printItemMeta == printId && project.isCompleted) return true;
        }
        return false;
    }
}
