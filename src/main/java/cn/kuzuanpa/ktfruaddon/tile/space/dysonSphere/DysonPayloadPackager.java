package cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere;

import cn.kuzuanpa.ktfruaddon.api.code.ItemType;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonResearch;
import gregapi.data.LH;
import gregapi.tileentity.machines.MultiTileEntityBasicMachine;
import net.minecraft.entity.player.EntityPlayer;

import java.util.List;

public final class DysonPayloadPackager extends MultiTileEntityBasicMachine implements IMachineStatus, IWailaTile {
    private boolean researchBlocked;

    @Override public String getTileEntityName() {return "ktfru.multitileentity.space.dyson.packager";}

    @Override public int checkRecipe(boolean apply, boolean autoIO) {
        researchBlocked = false;
        int result = super.checkRecipe(false, autoIO);
        if (result != FOUND_AND_COULD_HAVE_USED_RECIPE || mLastRecipe == null) return result;
        int requirement = DysonResearch.requirement(new ItemType(mLastRecipe.getOutput(0)));
        if (requirement == 0 || DysonResearch.nearbyAccess(this, requirement) == null) {
            researchBlocked = true;
            mCouldUseRecipe = false;
            return DID_NOT_FIND_RECIPE;
        }
        return apply ? super.checkRecipe(true, false) : result;
    }

    @Override public MachineStatus getStatusOverride() {
        return !mStopped && researchBlocked && mMaxProgress <= 0 ? MachineStatus.CUSTOM : null;
    }
    @Override public String getStatusDetail() {return researchBlocked ? LH.get("ktfru.dyson.packager.research") : null;}
    @Override public void onMagnifyingGlass(List<String> lines) {
        super.onMagnifyingGlass(lines);
        MachineControl.of(this).getStatusReport().renderLines(lines);
    }
    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float x, float y, float z) {
        return isServerSide() && MachineControl.onFishRightClick(this, player) || super.onBlockActivated3(player, side, x, y, z);
    }
}
