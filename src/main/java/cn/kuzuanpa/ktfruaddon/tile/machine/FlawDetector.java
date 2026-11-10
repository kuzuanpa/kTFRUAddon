/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.

 * kTFRUAddon is Open Source and distributed under the
 * AGPLv3 License: https://www.gnu.org/licenses/agpl-3.0.txt
 *
 */


package cn.kuzuanpa.ktfruaddon.tile.machine;

import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import gregapi.recipes.Recipe;
import gregapi.tileentity.machines.MultiTileEntityBasicMachine;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

import java.util.List;

import static gregapi.data.CS.*;
import static gregapi.data.CS.T;

public class FlawDetector extends MultiTileEntityBasicMachine implements IMachineStatus {
    @Override
    public int checkRecipe(boolean applyRecipe, boolean useAutoIO) {
        int result = super.checkRecipe(applyRecipe, useAutoIO);
        if (result == FOUND_AND_SUCCESSFULLY_USED_RECIPE && mCurrentRecipe != null) {
            Recipe recipe = mCurrentRecipe;
            mOutputItems = new ItemStack[]{RNGSUS.nextInt(recipe.getMaxChance(0)) < recipe.getOutputChance(0)
                    ? recipe.getOutput(0) : recipe.getOutput(1)};
        }
        return result;
    }

    @Override
    public String getTileEntityName() {
        return "ktfru.multitileentity.machine.flawdetector";
    }

    @Override public void onMagnifyingGlass(List<String> aChatReturn) {
        super.onMagnifyingGlass(aChatReturn);
        MachineControl.of(this).getStatusReport().renderLines(aChatReturn);
    }


    @Override public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, player)) return true;
        return super.onBlockActivated3(player, side, hitX, hitY, hitZ);
    }

}
