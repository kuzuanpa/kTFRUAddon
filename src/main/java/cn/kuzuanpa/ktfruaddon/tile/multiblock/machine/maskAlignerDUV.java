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

package cn.kuzuanpa.ktfruaddon.tile.multiblock.machine;

import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.AirPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.ControllerPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import gregapi.data.FL;
import gregapi.data.LH;
import gregapi.recipes.Recipe;
import gregapi.tileentity.delegate.DelegatorTileEntity;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidHandler;
import net.minecraftforge.fluids.IFluidTank;

import static gregapi.data.CS.*;
import static gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart.*;

public class maskAlignerDUV extends MaskAlignerScannerBase {
    @CheckStringLayout
    static final IStringBaseStructure STRUCTURE = new LayerStructure(StructureContext.Axis.Y)
            .layerRule("ABCD")
            .fixedLayer('A',
                    "IWW",
                    "MPM",
                    "CWE",
                    "MPM",
                    "OWW"
            )
            .fixedLayer('B',
                    "WWW",
                    "W_W",
                    "W_W",
                    "W_W",
                    "WFW"
            )
            .fixedLayer('C',
                    "WWW",
                    "WAW",
                    "WWW",
                    "WHW",
                    "WWW"
            )
            .fixedLayer('D',
                    "   ",
                    "   ",
                    "WWW",
                    "WRL",
                    "WWL"
            )
            .where('C', new ControllerPredicate())
            .where('W', part(31055))
            .where('M', part(31005))
            .where('P', part(31006))
            .where('A', part(31211))
            .where('R', part(31210))
            .where('E', power(31502))
            .where('L', part(31012, ONLY_ENERGY_IN))
            .where('I', part(31022, ONLY_ITEM_IN))
            .where('O', part(31022, ONLY_ITEM_OUT))
            .where('H', part(31212))
            .where('_', new AirPredicate())
            .where('F', new PartPredicate(hidden(31055, NOTHING), hidden(31217, ONLY_FLUID_IN)) {
                @Override public boolean project(StructureContext ctx, int x, int y, int z) {
                    return part(31055).project(ctx, x, y, z);
                }
            })
            .setOffset(-2, 0, 0);

    @Override protected IStringBaseStructure layout() {return STRUCTURE;}
    @Override protected MultiTileEntityMultiBlockPart inputPort() {return port(-2, 0, 0);}
    @Override protected String tipKey() {return "2";}
    @Override public String getTileEntityName() {return "ktfru.multitileentity.multiblock.maskaligner.2";}

    @Override protected boolean hasHead() {
        MultiTileEntityMultiBlockPart head = port(2, 1, 1);
        return head != null && head.getMultiTileEntityID() == 31217 && head.mMode == ONLY_FLUID_IN;
    }

    @Override protected boolean needsHead(Recipe recipe) {return recipe.mEUt > mInput;}

    @Override protected MachineStatus checkSupply(boolean wet) {
        if (!wet) return null;
        if (!hasHead()) return MachineStatus.MACHINE_LIMITED;
        if (supplyTicks > 0 || (FL.DistW.is(mTanksInput[0]) && mTanksInput[0].has())) return null;
        return MachineStatus.FLUID_SHORTAGE;
    }

    @Override protected void useSupply(boolean wet) {
        if (!wet) return;
        if (supplyTicks == 0) {
            mTanksInput[0].remove(1);
            supplyTicks = 120;
            updateInventory();
        }
        supplyTicks--;
    }

    @Override public IFluidTank getFluidTankFillable2(byte side, FluidStack fluid) {
        return FL.DistW.is(fluid) && hasHead() ? mTanksInput[0] : null;
    }
    @Override public DelegatorTileEntity<IFluidHandler> getFluidInputTarget(byte side) {
        MultiTileEntityMultiBlockPart head = port(2, 1, 1);
        return head != null && head.mMode == ONLY_FLUID_IN ? head.getAdjacentTank(FACING_TO_SIDE[mFacing][SIDE_RIGHT]) : null;
    }
    @Override protected void refill() {
        if (!immersionJob || mDisabledFluidInput) return;
        byte side = FACING_TO_SIDE[mFacing][SIDE_RIGHT];
        FL.move(getFluidInputTarget(side), delegator(side), FL.DistW.make(1000));
    }

    @Override public String getStatusDetail() {
        MachineStatus status = supplyStatus();
        if (status == MachineStatus.MACHINE_LIMITED) return LH.get(TIP + "2.dry");
        if (status == MachineStatus.FLUID_SHORTAGE) return LH.get(TIP + "2.water");
        return null;
    }
}
