package cn.kuzuanpa.ktfruaddon.tile.research;

import cn.kuzuanpa.ktfruaddon.api.code.ItemType;
import cn.kuzuanpa.ktfruaddon.api.research.ResearchProject;
import cn.kuzuanpa.ktfruaddon.api.tile.IResearchDatabase;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonResearch;
import gregapi.old.Textures;
import gregapi.render.BlockTextureDefault;
import gregapi.render.BlockTextureMulti;
import gregapi.render.IIconContainer;
import gregapi.render.ITexture;
import net.minecraft.block.Block;

import java.util.UUID;

public class ResearchDatabaseOnline extends ResearchTableBase implements IResearchDatabase {

    public boolean isItemUnlocked(ItemType singleItem) {
        if (getMonitor() == null || getMonitor().theTree == null) return false;
        int requirement = DysonResearch.requirement(singleItem);
        if (requirement != 0) return getDysonResearch(requirement) != null;
        for (ResearchProject project : getMonitor().theTree.allResearch.values()){
            if (!project.isUnlocked || !project.unlockItems.contains(singleItem))continue;
            return true;
        }
        return false;
    }

    @Override public UUID getDysonResearch(int printId) {
        if (worldObj == null || !worldObj.blockExists(xCoord, yCoord, zCoord) || worldObj.getTileEntity(xCoord, yCoord, zCoord) != this) return null;
        return getMonitor() == null ? null : DysonResearch.certify(getMonitor().theTree, printId);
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
