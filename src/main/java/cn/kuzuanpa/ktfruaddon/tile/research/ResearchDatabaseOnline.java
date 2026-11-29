package cn.kuzuanpa.ktfruaddon.tile.research;

import cn.kuzuanpa.ktfruaddon.api.code.ItemType;
import cn.kuzuanpa.ktfruaddon.api.research.ResearchProject;
import cn.kuzuanpa.ktfruaddon.api.tile.IResearchDatabase;
import gregapi.old.Textures;
import gregapi.render.BlockTextureDefault;
import gregapi.render.BlockTextureMulti;
import gregapi.render.IIconContainer;
import gregapi.render.ITexture;
import net.minecraft.block.Block;

public class ResearchDatabaseOnline extends ResearchTableBase implements IResearchDatabase {

    @Override
    public boolean isItemUnlocked(ItemType singleItem) {
        ResearchTreeMonitor monitor = getMonitor();
        if (monitor == null || monitor.theTree == null) return false;
        for (ResearchProject project : monitor.theTree.allResearch.values()){
            if (!project.isCompleted || !project.unlockItems.contains(singleItem))continue;
            return true;
        }
        return false;
    }

    @Override public boolean isResearchUnlocked(int id) {
        ResearchTreeMonitor monitor = getMonitor();
        if (id < 0 || monitor == null || monitor.isInvalid() || monitor.theTree == null) return false;
        for (ResearchProject project : monitor.theTree.allResearch.values()) {
            if (project.printItemMeta == id && project.isCompleted) return true;
        }
        return false;
    }

    // Icons
    public final static IIconContainer
            sTextureSides     = new Textures.BlockIcons.CustomIcon("machines/research/table/item/base"),
            sOverlayStop      = new Textures.BlockIcons.CustomIcon("machines/research/table/item/front");


    @Override
    public ITexture getTexture2(Block aBlock, int aRenderPass, byte aSide, boolean[] aShouldSideBeRendered) {
        if (!aShouldSideBeRendered[aSide]) return null;
        if(aSide==mFacing) return BlockTextureMulti.get(BlockTextureDefault.get(sTextureSides, mRGBa),BlockTextureDefault.get(sOverlayStop ));
        return BlockTextureDefault.get(sTextureSides, mRGBa);
    }

    @Override public String getTileEntityName() {return "ktfru.multitileentity.research.database.online";}

}
