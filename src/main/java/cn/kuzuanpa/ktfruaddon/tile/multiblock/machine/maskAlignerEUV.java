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
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.ControllerPredicate;
import gregapi.data.LH;
import gregapi.data.MT;
import gregapi.data.OP;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import gregapi.util.ST;
import net.minecraft.item.ItemStack;

import static gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart.*;

public class maskAlignerEUV extends MaskAlignerScannerBase {
    @CheckStringLayout
    static final IStringBaseStructure STRUCTURE = new LayerStructure(StructureContext.Axis.Y)
            .layerRule("ABCDE")
            .fixedLayer('A',
                    "WW  ",
                    "WW  ",
                    "    ",
                    "VMMV",
                    "CPPE",
                    "VMMV",
                    "OVV "
            )
            .fixedLayer('B',
                    "SW  ",
                    "VW  ",
                    "V   ",
                    "VVVV",
                    "VVVQ",
                    "VVVV",
                    "IVV "
            )
            .fixedLayer('C',
                    "WL  ",
                    "WL  ",
                    "    ",
                    "VVAV",
                    "VKKV",
                    "VVVV",
                    "    "
            )
            .fixedLayer('D',
                    "    ",
                    "    ",
                    "    ",
                    "VKVV",
                    "VVKV",
                    "VKVV",
                    "    "
            )
            .fixedLayer('E',
                    "    ",
                    "    ",
                    "    ",
                    "VVVV",
                    "VRVV",
                    "VVVV",
                    "    "
            )
            .where('C', new ControllerPredicate())
            .where('W', part(31055))
            .where('M', part(31005))
            .where('P', part(31006))
            .where('A', part(31211))
            .where('R', part(31210))
            .where('E', power(31503))
            .where('L', part(31013, ONLY_ENERGY_IN))
            .where('I', part(31023, ONLY_ITEM_IN))
            .where('O', part(31023, ONLY_ITEM_OUT))
            .where('V', part(31213))
            .where('K', part(31215))
            .where('S', part(31214, ONLY_ITEM_IN))
            .where('Q', part(31216))
            .setOffset(-4, 0, 0);

    @Override protected IStringBaseStructure layout() {return STRUCTURE;}
    @Override protected MultiTileEntityMultiBlockPart inputPort() {return port(2, 1, 0);}
    @Override protected String tipKey() {return "3";}
    @Override public String getTileEntityName() {return "ktfru.multitileentity.multiblock.maskaligner.3";}

    private static boolean isTin(ItemStack stack) {
        return stack != null && stack.stackSize > 0 && ST.equal(stack, OP.foil.mat(MT.Sn, 1));
    }

    private int tinSlot() {
        for (int i = 0; i < getInputItemsCount(); i++) if (isTin(slot(i))) return i;
        return -1;
    }

    @Override protected MachineStatus checkSupply(boolean wet) {
        return supplyTicks > 0 || tinSlot() >= 0 ? null : MachineStatus.ITEM_SHORTAGE;
    }

    @Override protected void useSupply(boolean wet) {
        if (supplyTicks == 0) {
            decrStackSize(tinSlot(), 1);
            supplyTicks = 12000;
        }
        supplyTicks--;
    }

    @Override public boolean canInsertItem(MultiTileEntityMultiBlockPart part, int slot, ItemStack stack, byte side) {
        if (part.getMultiTileEntityID() == 31214) {
            int existing = tinSlot();
            return part.mMode == ONLY_ITEM_IN && isTin(stack) && slot >= 0 && slot < getInputItemsCount() && (existing < 0 ? !slotHas(slot) : existing == slot && (mMode & 2) == 0);
        }
        return !isTin(stack) && super.canInsertItem(part, slot, stack, side);
    }

    @Override protected void refill() {if (!mDisabledItemInput) pull(port(-4, 1, 0));}
    @Override public void doInputItems() {
        super.doInputItems();
        refill();
    }

    @Override public String getStatusDetail() {return supplyStatus() == null ? null : LH.get(TIP + "3.tin");}
}
