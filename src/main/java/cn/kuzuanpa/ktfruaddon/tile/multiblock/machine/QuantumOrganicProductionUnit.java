/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 */
package cn.kuzuanpa.ktfruaddon.tile.multiblock.machine;

import cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler;
import cn.kuzuanpa.ktfruaddon.api.recipe.RecipeMapQuantumOrganic;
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

/** Q3-04. Rebuilds curated organic materials from their GT6 molecular scan data. */
public class QuantumOrganicProductionUnit extends TileEntityBaseControlledMachine implements SpecialPartPredicate.IReceiveSpecialPart {
    private ChunkCoordinates lastFailedPos;
    private final List<ChunkCoordinates> computeNodesCoord = new ArrayList<>();
    private long computePowerNeeded = 65536L;
    private boolean computePowerEnough;

    static {
        LH.add("ktfru.tooltip.multiblock.quantumorganic.1", "17×11×13 Quantum Organic Production Unit: two service bays flank a central chamber with four drives and a lattice stabilizer.");
        LH.add("ktfru.tooltip.multiblock.quantumorganic.2", "Put a T3 data stick written by the GT6 Molecular Scanner into the special slot. Its gt.replicator.data selects the target; the stick is not consumed.");
        LH.add("ktfru.tooltip.multiblock.quantumorganic.3", "Each run consumes distilled water and Quantum Pure C/N/S dusts; targets with Cl, F or Si consume the matching Quantum Pure dust as well.");
        LH.add("ktfru.tooltip.multiblock.quantumorganic.4", "Tier I: 65,536 QU / 512t. Tier II: 262,144 QU / 2,048t. Tier III: 1,048,576 QU / 8,192t. Energy port accepts QU only.");
        LH.add("ktfru.tooltip.multiblock.quantumorganic.5", "Requires 65,536 Normal compute per tick. The controller occupies the blank centre of the bottom layer.");
        LH.add("ktfru.organic.status.compute", "Normal compute per tick:");
        LH.add("ktfru.organic.status.ready", "Structure complete, compute available");
        LH.add("ktfru.organic.status.no_compute", "Insufficient Normal compute");
        LH.add("ktfru.organic.status.target", "Scan target:");
        LH.add("ktfru.organic.status.no_scan", "Special slot needs a T3 molecular scan data stick");
        LH.add("ktfru.organic.status.not_whitelisted", "Scanned material is not in the quantum organic whitelist");
        LH.add("ktfru.organic.status.qu", "QU per completed run:");
    }

    @CheckStringLayout
    private static final IStringBaseStructure STRUCTURE = new LayerStructure(StructureContext.Axis.Y).layerRule("ABCDEFGHIJK")
            // Two service bays and the central reconstruction vessel.
            .fixedLayer('A',
                    "  FFFFFFFFF  ",
                    "  FFFFFFFFF  ",
                    "  FFFFFFFFF  ",
                    "  EFFFFFFFF  ",
                    "FFFFFFFFFFFFF",
                    "FFFFFFFFFFFFF",
                    "FFFFFFFFFFFFF",
                    "FFFFFFFFFFFFF",
                    "KFFFFFFFFFFFF",
                    "CFFFFFFFFFFFF",
                    "FFFFFFFFFFFFF",
                    "FFFFFFFFFFFFF",
                    "FFFFFFFFFFFFF",
                    "  DFFFFFFFF  ",
                    "  FFFFFFFFF  ",
                    "  FFFFFFFFF  ",
                    "  FFFFFFFFF  "
            )
            .fixedLayer('B',
                    "  QFFFFFFFQ  ",
                    "  F       F  ",
                    "  F       F  ",
                    "  F       F  ",
                    "QQQQQQQQQQQQQ",
                    "Q           Q",
                    "Q   Q   Q   Q",
                    "Q           Q",
                    "Q     Q     Q",
                    "Q           Q",
                    "Q   Q   Q   Q",
                    "Q           Q",
                    "QQQQQQQQQQQQQ",
                    "  F       F  ",
                    "  F       F  ",
                    "  F       F  ",
                    "  QFFFFFFFQ  "
            )
            .fixedLayer('C',
                    "  QFFFFFFFQ  ",
                    "  V       V  ",
                    "  V       V  ",
                    "  V       V  ",
                    "QFFFFFFFFFFFQ",
                    "V           V",
                    "V   S   S   V",
                    "V           V",
                    "V     Q     V",
                    "V           V",
                    "V   S   S   V",
                    "V           V",
                    "QFQFFFFFFFQFQ",
                    "  V       V  ",
                    "  V       V  ",
                    "  V       V  ",
                    "  QFFFFFFFQ  "
            )
            // Four drives around the reconstruction core.
            .fixedLayer('D',
                    "  QFFFFFFFQ  ",
                    "  V       V  ",
                    "  V       V  ",
                    "  V       V  ",
                    "QFFFFFFFFFFFQ",
                    "V           V",
                    "V   G   G   V",
                    "V           V",
                    "V     L     V",
                    "V           V",
                    "V   G   G   V",
                    "V           V",
                    "QFQFFFFFFFQFQ",
                    "  V       V  ",
                    "  V       V  ",
                    "  V       V  ",
                    "  QFFFFFFFQ  "
            )
            .fixedLayer('E',
                    "  QFFFFFFFQ  ",
                    "  V       V  ",
                    "  V       V  ",
                    "  V       V  ",
                    "QQQQQQQQQQQQQ",
                    "Q           Q",
                    "Q           Q",
                    "Q           Q",
                    "Q           Q",
                    "Q           Q",
                    "Q           Q",
                    "Q           Q",
                    "QQQQQQQQQQQQQ",
                    "  V       V  ",
                    "  V       V  ",
                    "  V       V  ",
                    "  QFFFFFFFQ  "
            )
            .fixedLayer('F',
                    "  QFFFFFFFQ  ",
                    "  V       V  ",
                    "  V       V  ",
                    "  V       V  ",
                    "QFFFFFFFFFFFQ",
                    "V           V",
                    "V           V",
                    "V           V",
                    "V           R",
                    "V           V",
                    "V           V",
                    "V           V",
                    "QFQFFFFFFFQFQ",
                    "  V       V  ",
                    "  V       V  ",
                    "  V       V  ",
                    "  QFFFFFFFQ  "
            )
            .fixedLayer('G',
                    "  QFFFFFFFQ  ",
                    "  F       F  ",
                    "  F       F  ",
                    "  F       F  ",
                    "QFFFFFFFFFFFQ",
                    "V           V",
                    "V           V",
                    "V           V",
                    "V           V",
                    "V           V",
                    "V           V",
                    "V           V",
                    "QFQFFFFFFFQFQ",
                    "  F       F  ",
                    "  F       F  ",
                    "  F       F  ",
                    "  QFFFFFFFQ  "
            )
            .fixedLayer('H',
                    "  FFFFFFFFF  ",
                    "  FFFFFFFFF  ",
                    "  FFFFFFFFF  ",
                    "  FFFFFFFFF  ",
                    "QQQQQQQQQQQQQ",
                    "Q           Q",
                    "Q           Q",
                    "Q           Q",
                    "Q           Q",
                    "Q           Q",
                    "Q           Q",
                    "Q           Q",
                    "QQQQQQQQQQQQQ",
                    "  FFFFFFFFF  ",
                    "  FFFFFFFFF  ",
                    "  FFFFFFFFF  ",
                    "  FFFFFFFFF  "
            )
            .fixedLayer('I',
                    "             ",
                    "             ",
                    "             ",
                    "             ",
                    "QFFFFFFFFFFFQ",
                    "V           V",
                    "V           V",
                    "V           V",
                    "V           V",
                    "V           V",
                    "V           V",
                    "V           V",
                    "QFFFFFFFFFFFQ",
                    "             ",
                    "             ",
                    "             ",
                    "             "
            )
            .fixedLayer('J',
                    "             ",
                    "             ",
                    "             ",
                    "             ",
                    "QQQQQQQQQQQQQ",
                    "Q           Q",
                    "Q           Q",
                    "Q           Q",
                    "Q           Q",
                    "Q           Q",
                    "Q           Q",
                    "Q           Q",
                    "QQQQQQQQQQQQQ",
                    "             ",
                    "             ",
                    "             ",
                    "             "
            )
            .fixedLayer('K',
                    "             ",
                    "             ",
                    "             ",
                    "             ",
                    "FFFFFFFFFFFFF",
                    "FFFFFFFFFFFFF",
                    "FFFFFFFFFFFFF",
                    "FFFFFFFFFFFFF",
                    "FFFFFFFFFFFFF",
                    "FFFFFFFFFFFFF",
                    "FFFFFFFFFFFFF",
                    "FFFFFFFFFFFFF",
                    "FFFFFFFFFFFFF",
                    "             ",
                    "             ",
                    "             ",
                    "             "
            )
            .where('Q', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31111, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('G', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31115, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('L', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31116, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('S', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31112, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('R', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31113, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('E', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31000, MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN, 0)))
            .where('D', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31000, MultiTileEntityMultiBlockPart.ONLY_ITEM_FLUID, 0)))
            .where('C', new ComputePartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18002)))
            .where('F', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18002)))
            .where('K', new ControllerPredicate())
            .where('V', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31056)))
            .setOffset(-8, 0, 0);

    // Structure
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

    @Override public void receiveSpecialPart(ChunkCoordinates aPartPos, TileEntity aPart) {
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

    // Tick / NBT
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
        computePowerEnough = mStructureOkay && IComputePart.tryStartForDemand(getComputeNodes(), ComputePower.Normal, computePowerNeeded);
        if (!computePowerEnough) getComputeNodes().forEach(IComputePart::stop);
        setStateOnOff(isControllerAllValid() && computePowerEnough);
    }

    // I/O
    @Override public DelegatorTileEntity<IFluidHandler> getFluidOutputTarget(byte aSide, Fluid aOutput) {return getAdjacentTank(SIDE_BOTTOM);}
    @Override public DelegatorTileEntity<TileEntity> getItemOutputTarget(byte aSide) {return delegator(SIDE_BOTTOM);}
    @Override public DelegatorTileEntity<IInventory> getItemInputTarget(byte aSide) {return new DelegatorTileEntity<IInventory>(this, SIDE_FRONT);}
    @Override public DelegatorTileEntity<IFluidHandler> getFluidInputTarget(byte aSide) {return new DelegatorTileEntity<IFluidHandler>(this, SIDE_TOP);}

    @Override public boolean isEnergyAcceptingFrom(gregapi.code.TagData aEnergyType, byte aSide, boolean aTheoretical) {return aEnergyType == TD.Energy.QU;}

    // GUI / Tooltip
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
        aChatReturn.add(LH.get("ktfru.organic.status.compute") + " " + computePowerNeeded + "/t");
        aChatReturn.add(LH.get(computePowerEnough ? "ktfru.organic.status.ready" : "ktfru.organic.status.no_compute"));
        ItemStack tScan = slot(getInputItemsCount() + getOutputItemsCount());
        RecipeMapQuantumOrganic.Target tTarget = RecipeMapQuantumOrganic.getTarget(tScan);
        if (tTarget != null) {
            aChatReturn.add(LH.get("ktfru.organic.status.target") + " " + tTarget.material.mNameLocal);
            aChatReturn.add(LH.get("ktfru.organic.status.qu") + " " + (tTarget.recipe.mEUt * tTarget.recipe.mDuration));
        } else if (RecipeMapQuantumOrganic.isScanData(tScan)) {
            aChatReturn.add(LH.get("ktfru.organic.status.not_whitelisted"));
        } else {
            aChatReturn.add(LH.get("ktfru.organic.status.no_scan"));
        }
        if (lastFailedPos != null) aChatReturn.add(LH.get(I18nHandler.STRUCTURE_LAST_FAILED_POS) + " " + lastFailedPos);
    }

    @Override
    public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
        aList.add(LH.Chat.CYAN + LH.get(I18nHandler.HAS_PROJECTOR_STRUCTURE));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.tooltip.multiblock.quantumorganic.1"));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.tooltip.multiblock.quantumorganic.2"));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.tooltip.multiblock.quantumorganic.3"));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.tooltip.multiblock.quantumorganic.4"));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.tooltip.multiblock.quantumorganic.5"));
        super.addToolTips(aList, aStack, aF3_H);
    }

    @Override public boolean isInsideStructure(int aX, int aY, int aZ) {return STRUCTURE.isInsideStructure(this, mFacing, aX, aY, aZ);}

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

    @Override public String getTileEntityName() {return "ktfru.multitileentity.30083";}
}
