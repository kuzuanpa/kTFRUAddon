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

import cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.ControllerPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.tileentity.delegate.DelegatorTileEntity;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import gregapi.tileentity.multiblocks.TileEntityBase10MultiBlockMachine;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.IFluidHandler;
import zmaster587.libVulpes.items.ItemProjector;

import java.util.List;

import static gregapi.data.CS.*;
import static gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart.*;

public class LargeCircuitAssembler extends TileEntityBase10MultiBlockMachine implements IMachineStatus {
    @CheckStringLayout
    private static final IStringBaseStructure structure = new LayerStructure(StructureContext.Axis.Y).layerRule("ABC")
            .fixedLayer('A',
                    "IWWW",
                    "CWWW",
                    "OWWW"
            ).fixedLayer('B',
                    "WGGW",
                    "GPPG",
                    "WGGW"
            ).fixedLayer('C',
                    "LWWL",
                    "WWWW",
                    "LWWL"
            )
            .where('C', new ControllerPredicate())
            .where('W', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18003)))
            .where('G', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31056)))
            .where('P', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31006)))
            .where('I', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31021, ONLY_ITEM_FLUID_IN, 1)))
            .where('O', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31021, ONLY_ITEM_OUT, 1)))
            .where('L', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31011, ONLY_ENERGY_IN, 1)))
            .setOffset(-1, 0, 0);

    private ChunkCoordinates check(StructureContext.StringBaseMode mode, byte facing, Entity player, IInventory inventory) {
        return structure.checkStructure(new StructureContext(this, mode, worldObj, xCoord, yCoord, zCoord, facing, player, inventory));
    }

    @Override
    public boolean checkStructure2(ChunkCoordinates clicked, Entity player, IInventory inventory) {
        if (isClientSide() || !worldObj.blockExists(xCoord, yCoord, zCoord)) return mStructureOkay;
        if (player != null || inventory != null) check(StructureContext.StringBaseMode.SET, mFacing, player, inventory);
        if (check(StructureContext.StringBaseMode.CHECK, mFacing, null, null) == null) return true;
        check(StructureContext.StringBaseMode.RESET, mFacing, null, null);
        return false;
    }

    @Override public boolean isInsideStructure(int x, int y, int z) {return structure.isInsideStructure(this, mFacing, x, y, z);}

    @Override
    public void onFacingChange(byte previous) {
        if (worldObj != null && isServerSide() && mStructureOkay && previous != mFacing && SIDES_HORIZONTAL[previous])
            check(StructureContext.StringBaseMode.RESET, previous, null, null);
        super.onFacingChange(previous);
    }

    @Override
    public boolean breakBlock() {
        if (isServerSide()) check(StructureContext.StringBaseMode.RESET, mFacing, null, null);
        return super.breakBlock();
    }

    @Override
    public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, player)) return true;
        ItemStack held = player.getCurrentEquippedItem();
        if (held != null && held.getItem() instanceof ItemProjector) {
            if (isServerSide()) check(StructureContext.StringBaseMode.PROJECT, mFacing, player, null);
            return true;
        }
        return super.onBlockActivated3(player, side, hitX, hitY, hitZ);
    }

    @Override public boolean isEnergyAcceptingFrom(TagData type, byte side, boolean theoretical) {return false;}
    @Override public boolean isEnergyAcceptingFrom(MultiTileEntityMultiBlockPart part, TagData type, byte side, boolean theoretical) {
        return part.mMode == ONLY_ENERGY_IN && side == SIDE_TOP && type == TD.Energy.LU && (theoretical || !mStopped);
    }

    @Override
    public synchronized long getEnergyDemanded(MultiTileEntityMultiBlockPart part, TagData type, byte side, long size) {
        return isEnergyAcceptingFrom(part, type, side, false) ? getEnergyDemanded(type, side, size) : 0;
    }

    @Override
    public synchronized long doEnergyInjection(MultiTileEntityMultiBlockPart part, TagData type, byte side, long size, long amount, boolean inject) {
        if (!isEnergyAcceptingFrom(part, type, side, false) || amount <= 0) return 0;
        return doInject(type, side, size, amount, inject);
    }

    @Override public DelegatorTileEntity<IInventory> getItemInputTarget(byte side) {return null;}
    @Override public DelegatorTileEntity<TileEntity> getItemOutputTarget(byte side) {return getAdjacentTileEntity(SIDE_BOTTOM);}
    @Override public DelegatorTileEntity<IFluidHandler> getFluidInputTarget(byte side) {return null;}
    @Override public DelegatorTileEntity<IFluidHandler> getFluidOutputTarget(byte side, Fluid output) {return null;}

    @Override
    public void addToolTips(List<String> list, ItemStack stack, boolean f3) {
        list.add(LH.Chat.CYAN + LH.get(I18nHandler.HAS_PROJECTOR_STRUCTURE));
        for (int i = 1; i <= 3; i++) list.add(LH.Chat.WHITE + LH.get("ktfru.tooltip.multiblock.largecircuitassembler." + i));
        super.addToolTips(list, stack, f3);
    }

    @Override public void addToolTipsSided(List<String> list, ItemStack stack, boolean f3) {
        addLaserInputInfo(list);
    }

    @Override
    public List<String> getWailaBody(List<String> tips, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        super.getWailaBody(tips, accessor, config);
        addLaserInputInfo(tips);
        return tips;
    }

    private void addLaserInputInfo(List<String> tips) {
        long max = getEnergySizeInputMax(TD.Energy.LU, SIDE_TOP);
        long amps = mInputMax / max;
        IWailaTile.addEnergyLimit(tips, false, TD.Energy.LU, mInputMin, max, amps);
        IWailaTile.addEnergyAmountDesc(tips, LH.Chat.GREEN + LH.get("ktfru.tooltip.multiblock.largecircuitassembler.total") + " ",
                TD.Energy.LU, mInputMax, "/t (" + amps + " × " + max + " LU, " + mInputMax / 8192 + " × 8192 LU)");
    }

    @Override public void onMagnifyingGlass(List<String> lines) {
        super.onMagnifyingGlass(lines);
        MachineControl.of(this).getStatusReport().renderLines(lines);
    }

    @Override public String getTileEntityName() {return "ktfru.multitileentity.multiblock.largecircuitassembler";}
}
