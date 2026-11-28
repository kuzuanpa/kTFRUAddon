/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * kTFRUAddon is Open Source and distributed under the
 * AGPLv3 License: https://www.gnu.org/licenses/agpl-3.0.txt
 */

package cn.kuzuanpa.ktfruaddon.tile.multiblock.machine;

import cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.base.TileEntityBaseControlledMachine;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputePower;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ICircuitChangeableTileEntity;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.IComputePart;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.AirPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.ControllerPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.SpecialPartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.special.ComputePartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.tileentity.delegate.DelegatorTileEntity;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import gregapi.util.WD;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChunkCoordinates;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.IFluidHandler;
import zmaster587.libVulpes.items.ItemProjector;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static gregapi.data.CS.*;

/** Q4-01. Measures subquantum degrees of freedom and records interference samples. */
public class SubquantumInterferometer extends TileEntityBaseControlledMachine implements SpecialPartPredicate.IReceiveSpecialPart {
    private ChunkCoordinates lastFailedPos;
    private final List<ChunkCoordinates> computeNodesCoord = new ArrayList<>();
    private long computePowerNeeded = 524288L;
    private boolean computePowerEnough;

    static {
        LH.add("ktfru.tooltip.multiblock.subquantum_interferometer.1", "21×11×21 Subquantum Interferometer with four opposed readout arms and a central sample platform.");
        LH.add("ktfru.tooltip.multiblock.subquantum_interferometer.2", "Produces subquantum, quark and nuclear records, and runs the Etched Gold retention, rewriting and isolation tests. Submit property records at a research item table and the final specimen to an Electron Microscope.");
        LH.add("ktfru.tooltip.multiblock.subquantum_interferometer.3", "The energy port accepts QU only. Every recipe requires 524,288 Normal compute per tick.");
        LH.add("ktfru.subquantum.status.compute", "Normal compute per tick:");
        LH.add("ktfru.subquantum.status.ready", "Structure complete, compute available");
        LH.add("ktfru.subquantum.status.no_compute", "Insufficient Normal compute");
    }

    @CheckStringLayout
    private static final IStringBaseStructure STRUCTURE = new LayerStructure(StructureContext.Axis.Y).layerRule("ABCDEFGHIJK")
            // Four arm foundations and the central sample platform.
            .fixedLayer('A',
                    "        FFIFF        ",
                    "        FFFFF        ",
                    "        FFFFF        ",
                    "        FFFFF        ",
                    "        FFFFF        ",
                    "        FFFFF        ",
                    "        FFFFF        ",
                    "       FFFFFFF       ",
                    "EFFFFFFFFFFFFFFFFFFFF",
                    "FFFFFFFFFFFFFFFFFFFFF",
                    "KFFFFFFFFFFFFFFFFFFFF",
                    "CFFFFFFFFFFFFFFFFFFFF",
                    "IFFFFFFFFFFFFFFFFFFFF",
                    "       FFFFFFF       ",
                    "        FFFFF        ",
                    "        FFFFF        ",
                    "        FFFFF        ",
                    "        FFFFF        ",
                    "        FFFFF        ",
                    "        FFFFF        ",
                    "        FFIFF        "
            )
            .fixedLayer('B',
                    "        W   W        ",
                    "        W   W        ",
                    "        W   W        ",
                    "        W   W        ",
                    "        W   W        ",
                    "        W   W        ",
                    "        W   W        ",
                    "        WWWWW        ",
                    "WWWWWWWWW   WWWWWWWWW",
                    "       W     W       ",
                    "       W  S  W       ",
                    "       W     W       ",
                    "WWWWWWWWW   WWWWWWWWW",
                    "        WWWWW        ",
                    "        W   W        ",
                    "        W   W        ",
                    "        W   W        ",
                    "        W   W        ",
                    "        W   W        ",
                    "        W   W        ",
                    "        W   W        "
            )
            .fixedLayer('C',
                    "                     ",
                    "        F   F        ",
                    "         WSWS        ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "        F   F        ",
                    "            S        ",
                    " FS   FS  W   F    F ",
                    "  W       L       W  ",
                    "  S       L       S  ",
                    "  W       L       W  ",
                    " F    F   W  SF   SF ",
                    "        S            ",
                    "        F   F        ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "        SWSW         ",
                    "        F   F        ",
                    "                     "
            )
            .fixedLayer('D',
                    "                     ",
                    "        F   F        ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "        F   F        ",
                    "                     ",
                    " F    F       F    F ",
                    "                     ",
                    "          H          ",
                    "                     ",
                    " F    F       F    F ",
                    "                     ",
                    "        F   F        ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "        F   F        ",
                    "                     "
            )
            // Opposed readout coils and their clear observation axes.
            .fixedLayer('E',
                    "                     ",
                    "        F   F        ",
                    "        F   F        ",
                    "        F   F        ",
                    "        FFRFF        ",
                    "        F A F        ",
                    "        F A F        ",
                    "          A          ",
                    " FFFFFF   A   FFFFFF ",
                    "    F     A     F    ",
                    "    RAAAAAAAAAAAR    ",
                    "    F     A     F    ",
                    " FFFFFF   A   FFFFFF ",
                    "          A          ",
                    "        F A F        ",
                    "        F A F        ",
                    "        FFRFF        ",
                    "        F   F        ",
                    "        F   F        ",
                    "        F   F        ",
                    "                     "
            )
            .fixedLayer('F',
                    "                     ",
                    "        F   F        ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "        F   F        ",
                    "                     ",
                    " F    F       F    F ",
                    "                     ",
                    "                     ",
                    "                     ",
                    " F    F       F    F ",
                    "                     ",
                    "        F   F        ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "        F   F        ",
                    "                     "
            )
            .fixedLayer('G',
                    "                     ",
                    "        F   F        ",
                    "        FFRFF        ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    " FF               FF ",
                    "  F               F  ",
                    "  R               R  ",
                    "  F               F  ",
                    " FF               FF ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "        FFRFF        ",
                    "        F   F        ",
                    "                     "
            )
            .fixedLayer('H',
                    "                     ",
                    "        F   F        ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    " F                 F ",
                    "                     ",
                    "                     ",
                    "                     ",
                    " F                 F ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "        F   F        ",
                    "                     "
            )
            .fixedLayer('I',
                    "                     ",
                    "        FDHDF        ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    " F                 F ",
                    " D                 D ",
                    " H                 H ",
                    " F                 D ",
                    " F                 F ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "        FDHDF        ",
                    "                     "
            )
            .fixedLayer('J',
                    "                     ",
                    "        F   F        ",
                    "        W   W        ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    " FW               WF ",
                    "                     ",
                    "                     ",
                    "                     ",
                    " FW               WF ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "        W   W        ",
                    "        F   F        ",
                    "                     "
            )
            .fixedLayer('K',
                    "                     ",
                    "                     ",
                    "        FFFFF        ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "  F               F  ",
                    "  F               F  ",
                    "  F               F  ",
                    "  F               F  ",
                    "  F               F  ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "        FFFFF        ",
                    "                     ",
                    "                     "
            )
            .where('W', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31111, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('S', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31112, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('H', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31113, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('R', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31114, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('D', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31115, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('L', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31116, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('E', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31000, MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN, 0)))
            .where('I', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31000, MultiTileEntityMultiBlockPart.ONLY_ITEM_FLUID, 0)))
            .where('C', new ComputePartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18002)))
            .where('F', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18002)))
            .where('K', new ControllerPredicate())
            .where('A', new AirPredicate())
            .setOffset(-10, 0, 0);

    @Override
    public boolean checkStructure2(ChunkCoordinates aClickedAt, Entity aPlayer, IInventory aInventory) {
        if (!worldObj.blockExists(xCoord, yCoord, zCoord)) return mStructureOkay;
        boolean tBuilding = aPlayer != null || aInventory != null;
        computeNodesCoord.clear();
        lastFailedPos = STRUCTURE.checkStructure(new StructureContext(this,
                tBuilding ? StructureContext.StringBaseMode.SET : StructureContext.StringBaseMode.CHECK,
                worldObj, xCoord, yCoord, zCoord, mFacing, aPlayer, aInventory));
        if (lastFailedPos != null && tBuilding) resetParts();
        return lastFailedPos == null;
    }

    @Override
    public void receiveSpecialPart(ChunkCoordinates aPartPos, TileEntity aPart) {
        if (aPart instanceof IComputePart) computeNodesCoord.add(aPartPos);
    }

    protected List<IComputePart> getComputeNodes() {
        List<IComputePart> rNodes = new ArrayList<>();
        for (ChunkCoordinates tCoord : computeNodesCoord) {
            TileEntity tTile = WD.te(worldObj, tCoord, true);
            if (tTile instanceof IComputePart) rNodes.add((IComputePart)tTile);
        }
        return rNodes;
    }

    private void resetParts() {
        if (!worldObj.blockExists(xCoord, yCoord, zCoord)) return;
        STRUCTURE.checkStructure(new StructureContext(this, StructureContext.StringBaseMode.RESET,
                worldObj, xCoord, yCoord, zCoord, mFacing, null, null));
    }

    @Override
    public void readFromNBT2(net.minecraft.nbt.NBTTagCompound aNBT) {
        super.readFromNBT2(aNBT);
        Map<ComputePower, Long> tRequired = ICircuitChangeableTileEntity.readRequiredCompute(aNBT);
        if (tRequired.containsKey(ComputePower.Normal)) computePowerNeeded = tRequired.get(ComputePower.Normal);
    }

    @Override
    public void onTick2(long aTimer, boolean aIsServerSide) {
        super.onTick2(aTimer, aIsServerSide);
        if (!aIsServerSide) return;
        computePowerEnough = mStructureOkay
                && IComputePart.tryStartForDemand(getComputeNodes(), ComputePower.Normal, computePowerNeeded);
        if (!computePowerEnough) getComputeNodes().forEach(IComputePart::stop);
        setStateOnOff(isControllerAllValid() && computePowerEnough);
    }

    @Override
    public DelegatorTileEntity<IFluidHandler> getFluidOutputTarget(byte aSide, Fluid aOutput) {
        return null;
    }

    @Override
    public DelegatorTileEntity<TileEntity> getItemOutputTarget(byte aSide) {
        return delegator(SIDE_BOTTOM);
    }

    @Override
    public DelegatorTileEntity<IInventory> getItemInputTarget(byte aSide) {
        return new DelegatorTileEntity<IInventory>(this, SIDE_FRONT);
    }

    @Override
    public DelegatorTileEntity<IFluidHandler> getFluidInputTarget(byte aSide) {
        return null;
    }

    @Override
    public boolean isEnergyAcceptingFrom(gregapi.code.TagData aEnergyType, byte aSide, boolean aTheoretical) {
        return aEnergyType == TD.Energy.QU;
    }

    @Override
    public boolean onBlockActivated3(EntityPlayer aPlayer, byte aSide, float aHitX, float aHitY, float aHitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, aPlayer)) return true;
        if (!isServerSide()) return true;
        if (!mStructureOkay) aPlayer.addChatMessage(new ChatComponentText(LH.Chat.RED + LH.get(I18nHandler.STRUCTURE_ERR)));
        ItemStack tEquipped = aPlayer.getCurrentEquippedItem();
        if (tEquipped != null && tEquipped.getItem() instanceof ItemProjector) {
            STRUCTURE.checkStructure(new StructureContext(this, StructureContext.StringBaseMode.PROJECT,
                    worldObj, xCoord, yCoord, zCoord, mFacing, aPlayer, null));
            return true;
        }
        return super.onBlockActivated3(aPlayer, aSide, aHitX, aHitY, aHitZ);
    }

    @Override
    public void onMagnifyingGlass2(List<String> aChatReturn) {
        super.onMagnifyingGlass2(aChatReturn);
        aChatReturn.add(LH.get("ktfru.subquantum.status.compute") + " " + computePowerNeeded + "/t");
        aChatReturn.add(LH.get(computePowerEnough ? "ktfru.subquantum.status.ready" : "ktfru.subquantum.status.no_compute"));
        if (lastFailedPos != null) aChatReturn.add(LH.get(I18nHandler.STRUCTURE_LAST_FAILED_POS) + " " + lastFailedPos);
    }

    @Override
    public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
        aList.add(LH.Chat.CYAN + LH.get(I18nHandler.HAS_PROJECTOR_STRUCTURE));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.tooltip.multiblock.subquantum_interferometer.1"));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.tooltip.multiblock.subquantum_interferometer.2"));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.tooltip.multiblock.subquantum_interferometer.3"));
        super.addToolTips(aList, aStack, aF3_H);
    }

    @Override
    public boolean isInsideStructure(int aX, int aY, int aZ) {
        return STRUCTURE.isInsideStructure(this, mFacing, aX, aY, aZ);
    }

    @Override
    public boolean breakBlock() {
        setStateOnOff(T);
        getComputeNodes().forEach(IComputePart::stop);
        GarbageGT.trash(mTanksInput);
        GarbageGT.trash(mTanksOutput);
        GarbageGT.trash(mOutputItems);
        GarbageGT.trash(mOutputFluids);
        resetParts();
        return super.breakBlock();
    }

    @Override
    public String getTileEntityName() {
        return "ktfru.multitileentity.30086";
    }
}
