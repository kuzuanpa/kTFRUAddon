package cn.kuzuanpa.ktfruaddon.tile.multiblock.research;

import cn.kuzuanpa.ktfruaddon.api.code.ItemType;
import cn.kuzuanpa.ktfruaddon.api.research.ResearchItemManager;
import cn.kuzuanpa.ktfruaddon.api.tile.IResearchDatabase;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import gregapi.tileentity.multiblocks.TileEntityBase10MultiBlockMachine;
import net.minecraft.entity.player.EntityPlayer;

import java.util.List;

/**Lock some item craft recipe behind research. note that only the first item will be locked, others will be considered as byproducts**/
public abstract class MultiResearchRequiredBasicMachine extends TileEntityBase10MultiBlockMachine implements IMachineStatus, IWailaTile {
    protected boolean researchBlocked;

    @Override
    public int checkRecipe(boolean aApplyRecipe, boolean aUseAutoIO) {
        researchBlocked = false;
        int result = super.checkRecipe(false, aUseAutoIO);
        if (result != FOUND_AND_COULD_HAVE_USED_RECIPE || mLastRecipe == null) return result;

        ItemType output = new ItemType(mLastRecipe.getOutput(0));
        if (ResearchItemManager.requiresResearch(output) && getDatabases().stream().noneMatch(database -> database.isItemUnlocked(output))) {
            researchBlocked = true;
            mCouldUseRecipe = false;
            return DID_NOT_FIND_RECIPE;
        }
        return aApplyRecipe ? super.checkRecipe(true, false) : result;
    }

    public abstract List<IResearchDatabase> getDatabases();

    @Override public void onMagnifyingGlass(List<String> aChatReturn) {
        super.onMagnifyingGlass(aChatReturn);
        MachineControl.of(this).getStatusReport().renderLines(aChatReturn);
    }


    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, player)) return true;
        return super.onBlockActivated3(player, side, hitX, hitY, hitZ);
    }

}
