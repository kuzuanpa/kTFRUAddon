package cn.kuzuanpa.ktfruaddon.tile.multiblock.research;

import cn.kuzuanpa.ktfruaddon.api.code.ItemType;
import cn.kuzuanpa.ktfruaddon.api.tile.IResearchDatabase;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonResearch;
import gregapi.tileentity.multiblocks.TileEntityBase10MultiBlockMachine;
import net.minecraft.entity.player.EntityPlayer;

import java.util.List;
import java.util.Objects;

/**Lock some item craft recipe behind research. note that only the first item will be locked, others will be considered as byproducts**/
public abstract class MultiResearchRequiredBasicMachine extends TileEntityBase10MultiBlockMachine implements IMachineStatus, IWailaTile {
    public ItemType lastItemStack=null;
    @Override
    public int checkRecipe(boolean aApplyRecipe, boolean aUseAutoIO) {
        int result =super.checkRecipe(false, aUseAutoIO);
        if(result == 0 ||mLastRecipe == null)return 0;
        if (!aApplyRecipe)return result;

        ItemType singleTargetItem = new ItemType(mLastRecipe.getOutput(0));
        if (DysonResearch.requirement(singleTargetItem) == 0 && Objects.equals(lastItemStack, singleTargetItem))return super.checkRecipe(true, aUseAutoIO);

        if (getDatabases().stream().anyMatch(database -> database.isItemUnlocked(singleTargetItem))){
            lastItemStack = singleTargetItem;
            return super.checkRecipe(true, aUseAutoIO);
        }
        lastItemStack = null;
        return 0;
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
