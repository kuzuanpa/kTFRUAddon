/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 */
package cn.kuzuanpa.ktfruaddon.tile.multiblock.machine;

import cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.base.TileEntityBaseControlledMachine;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputePower;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ICircuitChangeableTileEntity;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.IComputePart;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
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
import net.minecraft.nbt.NBTTagCompound;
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

/** Q4-02. Couples six quark signatures into Etched Gold. */
public class QuarkCoupler extends TileEntityBaseControlledMachine
        implements SpecialPartPredicate.IReceiveSpecialPart {
    public static final long COMPUTE_PER_TICK = 1048576L;

    static {
        LH.add("ktfru.tooltip.multiblock.quark_coupler.1", "5x5x4 Quark Coupler: quark phase coils and subquantum anchor layers surround a QU energy port, item port and Quantum compute slot.");
        LH.add("ktfru.tooltip.multiblock.quark_coupler.2", "Runs the light-quark and heavy-quark coupling trials, then combines both samples with evidence of all six quark flavors.");
        LH.add("ktfru.tooltip.multiblock.quark_coupler.3", "The energy port accepts QU only. The completed structure requires 1,048,576 Quantum compute per tick.");
        LH.add("ktfru.quark_coupler.status.compute", "Quantum compute per tick:");
        LH.add("ktfru.quark_coupler.status.ready", "Structure complete, Quantum compute available");
        LH.add("ktfru.quark_coupler.status.no_compute", "Insufficient Quantum compute");
    }

    private static final IStringBaseStructure STRUCTURE = new LayerStructure(StructureContext.Axis.Y)
            .layerRule("ABCD")
            .fixedLayer('A',
                    "QQQQQ",
                    "QEQIQ",
                    "Q K Q",
                    "QSCSQ",
                    "QQQQQ")
            .fixedLayer('B',
                    "QQQQQ",
                    "QDMDQ",
                    "QMQMQ",
                    "QDMDQ",
                    "QQQQQ")
            .fixedLayer('C',
                    "QQQQQ",
                    "QMDMQ",
                    "DQSQD",
                    "QMDMQ",
                    "QQQQQ")
            .fixedLayer('D',
                    "QQQQQ",
                    "QQQQQ",
                    "QQQQQ",
                    "QQQQQ",
                    "QQQQQ")
            .where('Q', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31111, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('D', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31121, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('M', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31122, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('S', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31112, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('E', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31000, MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN, 0)))
            .where('I', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31000, MultiTileEntityMultiBlockPart.ONLY_ITEM_FLUID, 0)))
            .where('C', new ComputePartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31111, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .setOffset(-2, 0, -2);

    private final List<ChunkCoordinates> computeNodesCoord = new ArrayList<>();
    private long computePowerNeeded = COMPUTE_PER_TICK;
    private boolean computePowerEnough;
    private ChunkCoordinates lastFailedPos;

    @Override
    public boolean checkStructure2(ChunkCoordinates aClickedAt, Entity aPlayer, IInventory aInventory) {
        if (!worldObj.blockExists(xCoord, yCoord, zCoord)) return mStructureOkay;
        computeNodesCoord.clear();
        boolean tBuilding = aPlayer != null || aInventory != null;
        lastFailedPos = STRUCTURE.checkStructure(new StructureContext(this,
                tBuilding ? StructureContext.StringBaseMode.SET : StructureContext.StringBaseMode.CHECK,
                worldObj, xCoord, yCoord, zCoord, mFacing, aPlayer, aInventory));
        if (lastFailedPos != null && tBuilding) resetParts();
        return lastFailedPos == null;
    }

    @Override
    public boolean isInsideStructure(int aX, int aY, int aZ) {
        return STRUCTURE.isInsideStructure(this, mFacing, aX, aY, aZ);
    }

    @Override
    public void receiveSpecialPart(ChunkCoordinates aPartPos, TileEntity aPart) {
        if (aPart instanceof IComputePart) computeNodesCoord.add(aPartPos);
    }

    private List<IComputePart> getComputeNodes() {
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
    public void readFromNBT2(NBTTagCompound aNBT) {
        super.readFromNBT2(aNBT);
        Map<ComputePower, Long> tRequired = ICircuitChangeableTileEntity.readRequiredCompute(aNBT);
        if (tRequired.containsKey(ComputePower.Quantum)) computePowerNeeded = tRequired.get(ComputePower.Quantum);
    }

    @Override
    public void onTick2(long aTimer, boolean aIsServerSide) {
        super.onTick2(aTimer, aIsServerSide);
        if (!aIsServerSide) return;
        computePowerEnough = mStructureOkay
                && IComputePart.tryStartForDemand(getComputeNodes(), ComputePower.Quantum, computePowerNeeded);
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
        aChatReturn.add(LH.get("ktfru.quark_coupler.status.compute") + " " + computePowerNeeded + "/t");
        aChatReturn.add(LH.get(computePowerEnough
                ? "ktfru.quark_coupler.status.ready"
                : "ktfru.quark_coupler.status.no_compute"));
        if (lastFailedPos != null) aChatReturn.add(LH.get(I18nHandler.STRUCTURE_LAST_FAILED_POS) + " " + lastFailedPos);
    }

    @Override
    public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
        aList.add(LH.Chat.CYAN + LH.get(I18nHandler.HAS_PROJECTOR_STRUCTURE));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.tooltip.multiblock.quark_coupler.1"));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.tooltip.multiblock.quark_coupler.2"));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.tooltip.multiblock.quark_coupler.3"));
        super.addToolTips(aList, aStack, aF3_H);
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
        return "ktfru.multitileentity.30087";
    }
}
