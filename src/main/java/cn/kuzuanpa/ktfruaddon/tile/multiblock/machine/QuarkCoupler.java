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
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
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
        LH.add("ktfru.tooltip.multiblock.quark_coupler.1", "13×11×21 Quark Coupler with two opposed assemblies, eight phase coils, and eight subquantum anchors.");
        LH.add("ktfru.tooltip.multiblock.quark_coupler.2", "Combines the light and heavy quark coupling samples with Absolutely Pure Naquadria Dust to make Etched Gold.");
        LH.add("ktfru.tooltip.multiblock.quark_coupler.3", "The energy port accepts QU only. The completed structure requires 1,048,576 Quantum compute per tick.");
        LH.add("ktfru.quark_coupler.status.compute", "Quantum compute per tick:");
        LH.add("ktfru.quark_coupler.status.ready", "Structure complete, Quantum compute available");
        LH.add("ktfru.quark_coupler.status.no_compute", "Insufficient Quantum compute");
    }

    @CheckStringLayout
    private static final IStringBaseStructure STRUCTURE = new LayerStructure(StructureContext.Axis.Y)
            .layerRule("ABCDEFEDCGC")
            // Two coil bases joined by the side rails.
            .fixedLayer('A',
                    "FFFFFF         FFFFFF",
                    "FFFFFFFFFFFFFFFFFFFFF",
                    "FFFFFF    F    FFFFFF",
                    "FFFFFF    F    FFFFFF",
                    "EFFFFF    F    FFFFFF",
                    "FFFFFF    F    FFFFFF",
                    "KFFFFF    S    FFFFFF",
                    "CFFFFF    F    FFFFFF",
                    "IFFFFF    F    FFFFFF",
                    "FFFFFF    F    FFFFFF",
                    "FFFFFF    F    FFFFFF",
                    "FFFFFFFFFFFFFFFFFFFFF",
                    "FFFFFF         FFFFFF"
            )
            .fixedLayer('B',
                    "FFFFFF         FFFFFF",
                    "F    FFFFFFFFFFF    F",
                    "F    F         F    F",
                    "F    F         F    F",
                    "F    F         F    F",
                    "F    F         F    F",
                    "F    F         F    F",
                    "F    F         F    F",
                    "F    F         F    F",
                    "F    F         F    F",
                    "F    F         F    F",
                    "F    FFFFFFFFFFF    F",
                    "FFFFFF         FFFFFF"
            )
            .fixedLayer('C',
                    "                     ",
                    "    FFFFFFFFFFFFF    ",
                    "    F           F    ",
                    "    F           F    ",
                    "    F           F    ",
                    "    F           F    ",
                    "    F           F    ",
                    "    F           F    ",
                    "    F           F    ",
                    "    F           F    ",
                    "    F           F    ",
                    "    FFFFFFFFFFFFF    ",
                    "                     "
            )
            // Opposed phase coils and anchor frames.
            .fixedLayer('D',
                    "                     ",
                    "    Q           Q    ",
                    "    Q           Q    ",
                    "    Q           Q    ",
                    "    D           D    ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "    D           D    ",
                    "    Q           Q    ",
                    "    Q           Q    ",
                    "    Q           Q    ",
                    "                     "
            )
            .fixedLayer('E',
                    "                     ",
                    "    Q           Q    ",
                    "    Q           Q    ",
                    "    M           M    ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "    M           M    ",
                    "    Q           Q    ",
                    "    Q           Q    ",
                    "                     "
            )
            .fixedLayer('F',
                    "                     ",
                    "    Q           Q    ",
                    "    Q           Q    ",
                    "    Q           Q    ",
                    "    Q           Q    ",
                    "    Q           Q    ",
                    "    SAAAAAAAAAAAS    ",
                    "    Q           Q    ",
                    "    Q           Q    ",
                    "    Q           Q    ",
                    "    Q           Q    ",
                    "    Q           Q    ",
                    "                     "
            )
            .fixedLayer('G',
                    "                     ",
                    "    F           F    ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "                     ",
                    "    F           F    ",
                    "                     "
            )
            .where('Q', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31111, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('D', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31121, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('M', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31122, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('S', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31112, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('E', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31000, MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN, 0)))
            .where('I', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31000, MultiTileEntityMultiBlockPart.ONLY_ITEM_FLUID, 0)))
            .where('C', new ComputePartPredicate())
            .where('F', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18002)))
            .where('K', new ControllerPredicate())
            .where('A', new AirPredicate())
            .setOffset(-6, 0, 0);

    private final List<ChunkCoordinates> computeNodesCoord = new ArrayList<>();
    private long computePowerNeeded = COMPUTE_PER_TICK;
    private boolean computePowerEnough;
    private ChunkCoordinates lastFailedPos;

    @Override
    public boolean checkStructure2(ChunkCoordinates aClickedAt, Entity aPlayer, IInventory aInventory) {
        if (!worldObj.blockExists(xCoord, yCoord, zCoord)) return mStructureOkay;
        List<IComputePart> previous = getComputeNodes();
        computeNodesCoord.clear();
        boolean tBuilding = aPlayer != null || aInventory != null;
        lastFailedPos = STRUCTURE.checkStructure(new StructureContext(this,
                tBuilding ? StructureContext.StringBaseMode.SET : StructureContext.StringBaseMode.CHECK,
                worldObj, xCoord, yCoord, zCoord, mFacing, aPlayer, aInventory));
        if (lastFailedPos != null || computeNodesCoord.isEmpty()) {
            previous.forEach(IComputePart::stop);
            computePowerEnough = false;
            if (lastFailedPos != null && tBuilding) resetParts();
        }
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
    public void doWork(long timer) {
        // An idle coupler must release its Quantum lease before the player starts the spacetime array.
        boolean needsCompute = checkStructure(false) && !mStopped && (mMaxProgress > 0 || mCouldUseRecipe);
        if (needsCompute && IComputePart.tryStartForDemand(getComputeNodes(), ComputePower.Quantum, computePowerNeeded)) {
            computePowerEnough = true;
            super.doWork(timer);
            return;
        }
        if (computePowerEnough || needsCompute) getComputeNodes().forEach(IComputePart::stop);
        computePowerEnough = false;
        mActive = doInactive(timer);
        mRunning = mSuccessful = false;
        if (mIgnited > 0) mIgnited--;
    }

    @Override public MachineStatus getStatusOverride() {
        if (mStopped || !mStructureOkay || (mMaxProgress <= 0 && !mCouldUseRecipe)) return null;
        return !computePowerEnough ? MachineStatus.COMPUTE_INSUFFICIENT : !mActive ? MachineStatus.ENERGY_SHORTAGE : null;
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
        return aEnergyType == TD.Energy.QU && (aTheoretical || mStructureOkay && !mStopped && computePowerEnough);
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
        if (mMaxProgress > 0 || mCouldUseRecipe) aChatReturn.add(LH.get(computePowerEnough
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
