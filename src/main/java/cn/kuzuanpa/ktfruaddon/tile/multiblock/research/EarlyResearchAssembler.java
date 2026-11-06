package cn.kuzuanpa.ktfruaddon.tile.multiblock.research;

import cn.kuzuanpa.ktfruaddon.api.code.ItemType;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatusReport;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.BlockPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import gregapi.data.LH;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import java.util.List;

/**Low-voltage research assembly using a bronze workbench structure.*/
public class EarlyResearchAssembler extends ResearchAssembler implements IMachineStatus {
    private static final IStringBaseStructure EARLY_STRUCTURE = new LayerStructure(StructureContext.Axis.Y)
            .layerRule("AB")
            .fixedLayer('A', " W", "TW", "WW")
            .fixedLayer('B', " W", " W", " W")
            .where('T', new BlockPredicate(Blocks.crafting_table))
            .where('W', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18010, MultiTileEntityMultiBlockPart.EVERYTHING)))
            .setOffset(0, 0, 0);

    private boolean researchBlocked;

    @Override protected IStringBaseStructure getStructure() {return EARLY_STRUCTURE;}
    @Override public String getTileEntityName() {return "ktfru.multitileentity.multiblock.research.assembler.early";}

    @Override
    public int checkRecipe(boolean aApplyRecipe, boolean aUseAutoIO) {
        // Recheck the database for every batch, including when previewing a recipe.
        lastItemStack = null;
        researchBlocked = false;
        int tResult = super.checkRecipe(false, aUseAutoIO);
        if (tResult != FOUND_AND_COULD_HAVE_USED_RECIPE || mLastRecipe == null) return tResult;

        ItemType tOutput = new ItemType(mLastRecipe.getOutput(0));
        if (getDatabases().stream().noneMatch(database -> database.isItemUnlocked(tOutput))) {
            researchBlocked = true;
            mCouldUseRecipe = false;
            return DID_NOT_FIND_RECIPE;
        }
        lastItemStack = tOutput;
        return aApplyRecipe ? super.checkRecipe(true, false) : tResult;
    }

    @Override
    public MachineStatus getStatusOverride() {
        if (mStopped || !mStructureOkay || mActive || mMaxProgress > 0) return null;
        if (getDatabases().isEmpty() || researchBlocked) return MachineStatus.CUSTOM;
        return null;
    }

    @Override
    public String getStatusDetail() {
        if (getStatusOverride() == null) return null;
        return LH.get(getDatabases().isEmpty() ? "ktfru.early_research_assembler.no_database" : "ktfru.early_research_assembler.research_locked");
    }

    @Override
    public boolean onBlockActivated3(EntityPlayer aPlayer, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, aPlayer)) return true;
        return super.onBlockActivated3(aPlayer, aSide, aHitX, aHitY, aHitZ);
    }

    @Override
    public void onMagnifyingGlass(List<String> aChatReturn) {
        super.onMagnifyingGlass(aChatReturn);
        MachineControl.of(this).getStatusReport().renderLines(aChatReturn);
    }

    @Override
    public IWailaInfoProvider[] getWailaInfos() {
        return new IWailaInfoProvider[]{IWailaTile.instanceInfoState, MachineStatusReport.WAILA_PROVIDER, IWailaTile.instanceInfoEnergyIORange};
    }

    @Override
    public NBTTagCompound getWailaNBT(TileEntity aTile, NBTTagCompound aNBT) {
        super.getWailaNBT(aTile, aNBT);
        MachineStatusReport.writeWaila(this, aNBT);
        return aNBT;
    }

    @Override
    public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
        aList.add(LH.Chat.WHITE + LH.get("ktfru.early_research_assembler.structure"));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.early_research_assembler.database"));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.early_research_assembler.io"));
        super.addToolTips(aList, aStack, aF3_H);
    }
}
