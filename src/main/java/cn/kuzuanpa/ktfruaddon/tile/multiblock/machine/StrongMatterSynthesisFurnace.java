/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.tile.multiblock.machine;

import cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputePower;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.IComputePart;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatusReport;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.ControllerPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.AirPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.SpecialPartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.special.ComputePartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.tileentity.delegate.DelegatorTileEntity;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import gregapi.tileentity.multiblocks.TileEntityBase10MultiBlockMachine;
import gregapi.util.UT;
import gregapi.util.WD;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.IFluidHandler;
import zmaster587.libVulpes.items.ItemProjector;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import static gregapi.data.CS.*;
import static gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN;
import static gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart.ONLY_ITEM;

public class StrongMatterSynthesisFurnace extends TileEntityBase10MultiBlockMachine
        implements IMachineStatus, IWailaTile, SpecialPartPredicate.IReceiveSpecialPart {
    private static final long QUANTUM_PER_TICK = 262144L;
    private static final long SPACETIME_PER_TICK = 1024L;
    private static final long NU_PACKET = 8192L;
    private static final int QU_PORT = 31000;
    private static final int NU_PORT = 31124;
    private static final List<TagData> INPUT_TYPES = Collections.unmodifiableList(Arrays.asList(TD.Energy.QU, TD.Energy.NU));

    @CheckStringLayout
    private static final IStringBaseStructure STRUCTURE = new LayerStructure(StructureContext.Axis.Y)
            .layerRule("ABCDEFGHIJJKL")
            // Open front service bay leaves space for the controller item output target.
            .fixedLayer('A',
                    "    FFFFQFFFF    ",
                    "   FFFFFFFFFFF   ",
                    "  FFFFFFFFFFFFF  ",
                    " FFFFFFFFFFFFFFF ",
                    "FFFFFFFFFFFFFFFFF",
                    "      FFFFFFFFFFF",
                    "      FFFFFFFFFFF",
                    "      FFFFFFFFFFF",
                    "K     FFFFFFFFFFF",
                    "      FFFFFFFFFFF",
                    "      FFFFFFFFFFF",
                    "I     FFFFFFFFFFF",
                    "FFFFFFFFFFFFFFFFF",
                    " FFFFFFFFFFFFFFF ",
                    "  FFFFFFFFFFFFF  ",
                    "   FFFFFFFFFFF   ",
                    "    FFFFNFFFF    "
            )
            .fixedLayer('B',
                    "                 ",
                    "   F    F    F   ",
                    "                 ",
                    "                 ",
                    "FFFFF            ",
                    "F                ",
                    "F                ",
                    "C                ",
                    "F                ",
                    "C                ",
                    "F                ",
                    "F                ",
                    "FFFFF            ",
                    "                 ",
                    "                 ",
                    "   F    F    F   ",
                    "                 "
            )
            .fixedLayer('C',
                    "                 ",
                    "   F    F    F   ",
                    "   FFFFFFFFFFF   ",
                    "   F    F    F   ",
                    "   FF   F    F   ",
                    "   F    F    F   ",
                    "   F    F    F   ",
                    "   F    F    F   ",
                    "   F    F    F   ",
                    "   F    F    F   ",
                    "   F    F    F   ",
                    "   F    F    F   ",
                    "   FF   F    F   ",
                    "   F    F    F   ",
                    "   FFFFFFFFFFF   ",
                    "   F    F    F   ",
                    "                 "
            )
            .fixedLayer('D',
                    "                 ",
                    "   F    F    F   ",
                    "   W    W    W   ",
                    "   F    F    F   ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "   F    F    F   ",
                    "   W    W    W   ",
                    "   F    F    F   ",
                    "                 "
            )
            .fixedLayer('E',
                    "                 ",
                    "   F    F    F   ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "   F    F    F   ",
                    "                 "
            )
            // Confinement ring supports.
            .fixedLayer('F',
                    "                 ",
                    "   F    W    F   ",
                    "   F    W        ",
                    "   F    W        ",
                    "   F    W        ",
                    "   F    W        ",
                    "   F             ",
                    "   F             ",
                    " WWWWWFFFFFWWWWW ",
                    "   F             ",
                    "   F             ",
                    "   F    WFFFFF   ",
                    "        W    F   ",
                    "        W    F   ",
                    "        W    F   ",
                    "   F    W    F   ",
                    "                 "
            )
            .fixedLayer('G',
                    "                 ",
                    "   F    F    F   ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "        R        ",
                    "                 ",
                    "                 ",
                    "     R  A  R     ",
                    "                 ",
                    "                 ",
                    "        R        ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "   F    F    F   ",
                    "                 "
            )
            .fixedLayer('H',
                    "                 ",
                    "   F    F    F   ",
                    "   FFFFFFFFFFF   ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "   FFFFFFFFFFF   ",
                    "   F    F    F   ",
                    "                 "
            )
            .fixedLayer('I',
                    "                 ",
                    "   F    F    F   ",
                    "   F    F    F   ",
                    "   W    W    W   ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "   W    W    W   ",
                    "   F    F    F   ",
                    "   F    F    F   ",
                    "                 "
            )
            .fixedLayer('J',
                    "                 ",
                    "                 ",
                    "   F    F    F   ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "   F    F    F   ",
                    "                 ",
                    "                 "
            )
            // Overhead nuclear-scale stabilizer.
            .fixedLayer('K',
                    "                 ",
                    "                 ",
                    "   FFFFFFFFFFF   ",
                    "   F    F    F   ",
                    "   F    F    F   ",
                    "   W    W    W   ",
                    "   F    F    F   ",
                    "   F    F    F   ",
                    "   F    S    F   ",
                    "   F    F    F   ",
                    "   F    F    F   ",
                    "   W    W    W   ",
                    "   F    F    F   ",
                    "   F    F    F   ",
                    "   FFFFFFFFFFF   ",
                    "                 ",
                    "                 "
            )
            .fixedLayer('L',
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "        F        ",
                    "        F        ",
                    "        F        ",
                    "        F        ",
                    "        F        ",
                    "        F        ",
                    "        F        ",
                    "        F        ",
                    "        F        ",
                    "                 ",
                    "                 ",
                    "                 ",
                    "                 "
            )
            .where('W', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31111)))
            .where('R', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31123)))
            .where('S', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 30091)))
            .where('Q', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, QU_PORT, ONLY_ENERGY_IN)))
            .where('N', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, NU_PORT, ONLY_ENERGY_IN)))
            .where('I', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31000, ONLY_ITEM)))
            .where('C', new ComputePartPredicate())
            .where('A', new AirPredicate())
            .where('F', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18002)))
            .where('K', new ControllerPredicate())
            .setOffset(-8, 0, 0);

    static {
        LH.add("ktfru.strong_matter.structure", "17×13×17 furnace with three portal frames, four confinement rings, and separate QU and NU inputs.");
        LH.add("ktfru.strong_matter.compute", "Install one Quantum and one Spacetime compute node. Need %d Quantum/t and %d Spacetime/t.");
        LH.add("ktfru.strong_matter.charging", "Remaining batch charge: %d NU");
    }

    private final List<IComputePart> computeNodes = new ArrayList<>(2);
    private ChunkCoordinates lastFailedPos;
    private boolean computeReady;

    @Override
    public boolean checkStructure2(ChunkCoordinates clickedAt, Entity player, IInventory inventory) {
        if (!worldObj.blockExists(xCoord, yCoord, zCoord)) return mStructureOkay;
        List<IComputePart> previousNodes = new ArrayList<>(computeNodes);
        computeNodes.clear();
        boolean building = player != null || inventory != null;
        lastFailedPos = runStructure(building ? StructureContext.StringBaseMode.SET : StructureContext.StringBaseMode.CHECK, player, inventory);
        for (IComputePart node : previousNodes) {
            if (lastFailedPos != null || !computeNodes.contains(node)) node.stop();
        }
        if (lastFailedPos != null) {
            stopCompute();
            if (building) runStructure(StructureContext.StringBaseMode.RESET, null, null);
        }
        return lastFailedPos == null;
    }

    private ChunkCoordinates runStructure(StructureContext.StringBaseMode mode, Entity player, IInventory inventory) {
        return STRUCTURE.checkStructure(new StructureContext(this, mode, worldObj, xCoord, yCoord, zCoord, mFacing, player, inventory));
    }

    @Override public boolean[] getValidSides() { return SIDES_HORIZONTAL; }
    @Override public boolean isInsideStructure(int x, int y, int z) { return STRUCTURE.isInsideStructure(this, mFacing, x, y, z); }

    @Override
    public void receiveSpecialPart(ChunkCoordinates position, TileEntity part) {
        computeNodes.add((IComputePart) part);
    }

    private boolean startCompute() {
        IComputePart quantum = null, spacetime = null;
        for (IComputePart node : computeNodes) {
            if (((TileEntity) node).isInvalid()) continue;
            if (node.getType() == ComputePower.Quantum) quantum = node;
            if (node.getType() == ComputePower.Spacetime) spacetime = node;
        }
        return quantum != null && spacetime != null
                && IComputePart.tryStartForDemand(Collections.singletonList(quantum), ComputePower.Quantum, QUANTUM_PER_TICK)
                && IComputePart.tryStartForDemand(Collections.singletonList(spacetime), ComputePower.Spacetime, SPACETIME_PER_TICK);
    }

    private void stopCompute() {
        computeNodes.forEach(IComputePart::stop);
        computeReady = false;
    }

    @Override
    public void doWork(long timer) {
        if (checkStructure(false) && !mStopped && (mMaxProgress > 0 || mCouldUseRecipe) && startCompute()) {
            computeReady = true;
            // GT normally waits for the first QU packet before taking the ingredients.
            // Reserve this batch first so the NU port can charge it without burning QU.
            if (mMaxProgress <= 0 && checkRecipe(true, true) == FOUND_AND_SUCCESSFULLY_USED_RECIPE) onProcessStarted();
            if (mMaxProgress > 0) {
                super.doWork(timer);
                return;
            }
        }
        stopCompute();
        mActive = doInactive(timer);
        mRunning = mSuccessful = false;
        mEnergy = 0;
        if (mIgnited > 0) mIgnited--;
        if (mStructureOkay && !mDisabledItemOutput && timer % 20 == 0) doOutputItems();
    }

    @Override
    public int checkRecipe(boolean applyRecipe, boolean useAutoIO) {
        int result = super.checkRecipe(applyRecipe && computeReady, useAutoIO);
        // GT can retain the previous recipe when it starts a second identical batch.
        if (result == FOUND_AND_SUCCESSFULLY_USED_RECIPE) mChargeRequirement = mCurrentRecipe.mSpecialValue;
        return result;
    }

    private TagData getPortEnergy(MultiTileEntityMultiBlockPart part) {
        if (part.mMode != ONLY_ENERGY_IN) return null; // the item port also uses an aluminium wall
        if (part.getMultiTileEntityID() == NU_PORT) return TD.Energy.NU;
        if (part.getMultiTileEntityID() == QU_PORT) return TD.Energy.QU;
        return null;
    }

    @Override public boolean isEnergyType(TagData type, byte side, boolean emitting) { return !emitting && INPUT_TYPES.contains(type); }
    @Override public Collection<TagData> getEnergyTypes(byte side) { return INPUT_TYPES; }
    @Override public boolean isEnergyAcceptingFrom(TagData type, byte side, boolean theoretical) { return false; }

    @Override
    public boolean isEnergyType(MultiTileEntityMultiBlockPart part, TagData type, byte side, boolean emitting) {
        return !emitting && type != null && type == getPortEnergy(part);
    }

    @Override
    public Collection<TagData> getEnergyTypes(MultiTileEntityMultiBlockPart part, byte side) {
        TagData type = getPortEnergy(part);
        return type == null ? Collections.emptyList() : type.AS_LIST;
    }

    @Override
    public boolean isEnergyAcceptingFrom(MultiTileEntityMultiBlockPart part, TagData type, byte side, boolean theoretical) {
        if (!isEnergyType(part, type, side, false)) return false;
        if (theoretical) return true;
        if (!mStructureOkay || mStopped || !computeReady || mMaxProgress <= 0) return false;
        return type == TD.Energy.NU ? mChargeRequirement > 0 : mChargeRequirement == 0 && mEnergy < mInputMax;
    }

    @Override
    public long getEnergyDemanded(MultiTileEntityMultiBlockPart part, TagData type, byte side, long size) {
        return doEnergyInjection(part, type, side, size, Long.MAX_VALUE, false);
    }

    // The GT default delegates to the controller face, which must reject direct injection.
    @Override
    public synchronized long doEnergyInjection(MultiTileEntityMultiBlockPart part, TagData type, byte side,
                                               long size, long amount, boolean inject) {
        if (amount <= 0 || !isEnergyAcceptingFrom(part, type, side, false)) return 0;
        size = Math.abs(size);
        if (size <= 0 || size < getEnergySizeInputMin(type, side) || size > getEnergySizeInputMax(type, side)) return 0;
        long packets = type == TD.Energy.NU ? UT.Code.divup(mChargeRequirement, size) : (mInputMax - mEnergy) / size;
        long accepted = Math.min(amount, packets);
        if (!inject || accepted == 0) return accepted;
        if (type == TD.Energy.NU) {
            mChargeRequirement = Math.max(0, mChargeRequirement - accepted * size);
        } else {
            mEnergy += accepted * size;
        }
        receivedEnergy.add(new MeterData(type, size, accepted));
        return accepted;
    }

    @Override public long getEnergySizeInputMin(TagData type, byte side) { return type == TD.Energy.NU ? 1 : super.getEnergySizeInputMin(type, side); }
    @Override public long getEnergySizeInputRecommended(TagData type, byte side) { return type == TD.Energy.NU ? NU_PACKET : super.getEnergySizeInputRecommended(type, side); }
    @Override public long getEnergySizeInputMax(TagData type, byte side) { return type == TD.Energy.NU ? NU_PACKET * 4 : super.getEnergySizeInputMax(type, side); }

    @Override
    public DelegatorTileEntity<TileEntity> getItemOutputTarget(byte side) {
        return WD.te(worldObj, getOffsetN(mFacing, 3), mFacing, false);
    }

    @Override public DelegatorTileEntity<IInventory> getItemInputTarget(byte side) { return null; }
    @Override public DelegatorTileEntity<IFluidHandler> getFluidInputTarget(byte side) { return null; }
    @Override public DelegatorTileEntity<IFluidHandler> getFluidOutputTarget(byte side, Fluid output) { return null; }

    @Override
    public MachineStatus getStatusOverride() {
        if (mStopped || !mStructureOkay || (mMaxProgress <= 0 && !mCouldUseRecipe)) return null;
        if (!computeReady) return MachineStatus.COMPUTE_INSUFFICIENT;
        return mMaxProgress > 0 && !mActive ? MachineStatus.ENERGY_SHORTAGE : null;
    }

    @Override
    public String getStatusDetail() {
        if (mStopped || !mStructureOkay) return null;
        if (!computeReady && (mMaxProgress > 0 || mCouldUseRecipe)) return computeDescription();
        return mChargeRequirement > 0 ? String.format(LH.get("ktfru.strong_matter.charging"), mChargeRequirement) : null;
    }

    private String computeDescription() {
        return String.format(LH.get("ktfru.strong_matter.compute"), QUANTUM_PER_TICK, SPACETIME_PER_TICK);
    }

    @Override
    public NBTTagCompound getWailaNBT(TileEntity tile, NBTTagCompound nbt) {
        super.getWailaNBT(tile, nbt);
        // The base machine already displays the outstanding NU charge.
        if (mChargeRequirement == 0 || !computeReady) MachineStatusReport.writeWaila(tile, nbt);
        return nbt;
    }

    @Override
    public List<String> getWailaBody(List<String> tooltip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        super.getWailaBody(tooltip, accessor, config);
        MachineStatusReport.addWailaLine(tooltip, accessor.getNBTData());
        return tooltip;
    }

    @Override
    public void addToolTips(List<String> list, ItemStack stack, boolean detailed) {
        list.add(LH.Chat.CYAN + LH.get(I18nHandler.HAS_PROJECTOR_STRUCTURE));
        list.add(LH.get("ktfru.strong_matter.structure"));
        list.add(computeDescription());
        super.addToolTips(list, stack, detailed);
    }

    @Override
    public void onMagnifyingGlass(List<String> chat) {
        super.onMagnifyingGlass(chat);
        MachineControl.of(this).getStatusReport().renderLines(chat);
        if (lastFailedPos != null) chat.add(LH.get(I18nHandler.STRUCTURE_LAST_FAILED_POS) + " " + lastFailedPos);
    }

    @Override
    public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        if (isServerSide() && MachineControl.onFishRightClick(this, player)) return true;
        ItemStack equipped = player.getCurrentEquippedItem();
        if (equipped != null && equipped.getItem() instanceof ItemProjector) {
            if (isServerSide()) runStructure(StructureContext.StringBaseMode.PROJECT, player, null);
            return true;
        }
        return super.onBlockActivated3(player, side, hitX, hitY, hitZ);
    }

    @Override
    public boolean breakBlock() {
        stopCompute();
        runStructure(StructureContext.StringBaseMode.RESET, null, null);
        return super.breakBlock();
    }

    @Override
    public void onChunkUnload() {
        stopCompute();
        super.onChunkUnload();
    }

    @Override public String getTileEntityName() { return "ktfru.multitileentity.30090"; }
}
