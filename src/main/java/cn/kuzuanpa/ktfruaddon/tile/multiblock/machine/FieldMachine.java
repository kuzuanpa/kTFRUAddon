/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.tile.multiblock.machine;

import cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler;
import cn.kuzuanpa.ktfruaddon.api.recipe.ExtractionMode;
import cn.kuzuanpa.ktfruaddon.api.recipe.FieldProcess;
import cn.kuzuanpa.ktfruaddon.api.tile.IWailaTile;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputePower;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.IComputePart;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.IMachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatusReport;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.SpecialPartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.utils;
import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.old.Textures;
import gregapi.render.BlockTextureDefault;
import gregapi.render.BlockTextureMulti;
import gregapi.render.IIconContainer;
import gregapi.render.ITexture;
import gregapi.tileentity.delegate.DelegatorTileEntity;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import gregapi.tileentity.multiblocks.TileEntityBase10MultiBlockMachine;
import gregapi.util.WD;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import net.minecraft.block.Block;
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
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static gregapi.data.CS.*;

/** GT owns input matching, pending products and progress. The field only advances on a fully supplied tick. */
public class FieldMachine extends TileEntityBase10MultiBlockMachine
        implements SpecialPartPredicate.IReceiveSpecialPart, IMachineStatus, IWailaTile {
    private FieldProcess process;
    private final List<IComputePart> nodes = new ArrayList<>(4);
    private ChunkCoordinates failedAt;
    private long storedTU;
    protected MachineStatus waiting;
    protected String detail;

    protected FieldProcess process() {
        if (process == null) process = FieldProcess.forId(getMultiTileEntityID());
        return process;
    }

    // Structure
    @Override public boolean[] getValidSides() {return SIDES_HORIZONTAL;}

    @Override
    public boolean isInsideStructure(int x, int y, int z) {
        return EndgameLayouts.forMachine(getMultiTileEntityID()).isInsideStructure(this, mFacing, x, y, z);
    }

    private ChunkCoordinates layout(StructureContext.StringBaseMode mode, Entity player, IInventory inventory) {
        return EndgameLayouts.forMachine(getMultiTileEntityID()).checkStructure(
                new StructureContext(this, mode, worldObj, xCoord, yCoord, zCoord, mFacing, player, inventory));
    }

    @Override
    public boolean checkStructure2(ChunkCoordinates pos, Entity player, IInventory inventory) {
        if (isClientSide() || !worldObj.blockExists(xCoord, yCoord, zCoord)) return mStructureOkay;
        List<IComputePart> previous = new ArrayList<>(nodes);
        nodes.clear();
        if (player != null || inventory != null) {
            layout(StructureContext.StringBaseMode.SET, player, inventory);
            nodes.clear();
        }
        failedAt = layout(StructureContext.StringBaseMode.CHECK, null, null);
        for (IComputePart node : previous) if (!nodes.contains(node)) node.stop();
        if (failedAt != null) releaseCompute();
        return failedAt == null;
    }

    @Override
    public void receiveSpecialPart(ChunkCoordinates position, TileEntity part) {
        nodes.add((IComputePart) part);
    }

    protected Map<ComputePower, Long> requirements(long qu) {return process().compute;}

    private boolean reserveCompute(long qu) {
        Map<ComputePower, Long> required = requirements(qu);
        // Each field layout has exactly one socket per type. Never pass mixed types to
        // tryStartForDemand: it releases every node of the other types.
        for (Map.Entry<ComputePower, Long> entry : required.entrySet()) {
            boolean ready = false;
            for (IComputePart node : nodes) {
                if (node.getType() != entry.getKey() || ((TileEntity) node).isInvalid()) continue;
                ready = IComputePart.tryStartForDemand(Collections.singletonList(node), entry.getKey(), entry.getValue());
                break;
            }
            if (!ready) {
                detail = entry.getKey().prefixedDesc(entry.getValue());
                return false;
            }
        }
        return true;
    }

    protected void releaseCompute() {
        for (IComputePart node : nodes) if (node.isActive()) node.stop();
    }

    // Processing
    protected void loseField() { }
    protected boolean hasLoad(long qu) {return true;}
    protected boolean advanceField() {return true;}

    protected void pause(MachineStatus reason) {
        waiting = reason;
        releaseCompute();
        loseField();
    }

    @Override
    public void doWork(long timer) {
        mActive = mRunning = mSuccessful = false;
        if (mIgnited > 0) mIgnited--;
        detail = null;
        if (!checkStructure(false) || mStopped) {
            pause(null);
            return;
        }
        if (!mDisabledItemOutput && timer % 20 == 0) doOutputItems();
        boolean starting = mMaxProgress <= 0;
        waiting = null;
        if (starting) {
            boolean retry = mCouldUseRecipe || mInventoryChanged || mIgnited > 0 || timer % 20 == 0;
            if (!retry || checkRecipe(false, false) != FOUND_AND_COULD_HAVE_USED_RECIPE) {
                pause(mOutputBlocked != 0 ? MachineStatus.OUTPUT_BLOCKED_ITEM : MachineStatus.NO_RECIPE);
                return;
            }
        } else if (mProgress >= mMaxProgress) {
            // Retry a blocked GT output without charging a second time or emitting an extra packet.
            doActive(timer, 0);
            pause(mMaxProgress > 0 ? MachineStatus.OUTPUT_BLOCKED_ITEM : null);
            return;
        }

        long qu = starting ? mLastRecipe.mEUt : mMinEnergy;
        if (mEnergy < qu || storedTU < process().tu) {
            detail = mEnergy < qu ? qu + " QU/t" : process().tu + " TU/t";
            pause(MachineStatus.ENERGY_SHORTAGE);
            return;
        }
        if (!hasLoad(qu)) return;
        if (!reserveCompute(qu)) {
            pause(MachineStatus.COMPUTE_INSUFFICIENT);
            return;
        }
        if (starting) {
            if (checkRecipe(true, false) != FOUND_AND_SUCCESSFULLY_USED_RECIPE) {
                pause(MachineStatus.NO_RECIPE);
                return;
            }
            onProcessStarted();
        }
        if (!advanceField()) return;
        mEnergy -= qu;
        storedTU -= process().tu;
        mRunning = mActive = doActive(timer, qu);
        if (mMaxProgress <= 0) releaseCompute();
    }

    // GT's built-in TU charge ticks down by itself. Buffer one actual maximum TU packet instead.
    @Override public void readFromNBT2(NBTTagCompound nbt) {
        super.readFromNBT2(nbt);
        storedTU = nbt.getLong("field.tu");
    }

    @Override public void writeToNBT2(NBTTagCompound nbt) {
        super.writeToNBT2(nbt);
        nbt.setLong("field.tu", storedTU);
    }

    @Override public boolean isEnergyAcceptingFrom(TagData type, byte side, boolean theoretical) {return false;}
    @Override public boolean isEnergyEmittingTo(TagData type, byte side, boolean theoretical) {return false;}
    @Override public boolean isEnergyType(TagData type, byte side, boolean emitting) {return false;}
    @Override public Collection<TagData> getEnergyTypes(byte side) {return Collections.emptyList();}

    @Override
    public boolean isEnergyType(MultiTileEntityMultiBlockPart part, TagData type, byte side, boolean emitting) {
        if (emitting || part.mMode != MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN) return false;
        return type == TD.Energy.QU && part.getMultiTileEntityID() == 31000
                || type == TD.Energy.TU && part.getMultiTileEntityID() == 31129 && process().tu > 0;
    }

    @Override
    public Collection<TagData> getEnergyTypes(MultiTileEntityMultiBlockPart part, byte side) {
        if (isEnergyType(part, TD.Energy.QU, side, false)) return TD.Energy.QU.AS_LIST;
        if (isEnergyType(part, TD.Energy.TU, side, false)) return TD.Energy.TU.AS_LIST;
        return Collections.emptyList();
    }

    @Override
    public boolean isEnergyAcceptingFrom(MultiTileEntityMultiBlockPart part, TagData type, byte side, boolean theoretical) {
        return isEnergyType(part, type, side, false) && (theoretical || mStructureOkay && !mStopped);
    }

    @Override public long getEnergySizeInputRecommended(TagData type, byte side) {return type == TD.Energy.TU ? process().tu : mInput;}
    @Override public long getEnergySizeInputMax(TagData type, byte side) {return type == TD.Energy.TU ? ExtractionMode.STRONG_MATTER.packet : mInputMax;}

    @Override
    public long getEnergyDemanded(MultiTileEntityMultiBlockPart part, TagData type, byte side, long size) {
        if (size <= 0 || !isEnergyAcceptingFrom(part, type, side, false)) return 0;
        long buffered = type == TD.Energy.TU ? storedTU : mEnergy;
        return Math.max(0, getEnergySizeInputMax(type, side) - buffered) / size;
    }

    @Override
    public synchronized long doEnergyInjection(MultiTileEntityMultiBlockPart part, TagData type, byte side, long size, long amount, boolean commit) {
        if (amount <= 0) return 0;
        long accepted = Math.min(amount, getEnergyDemanded(part, type, side, size));
        if (commit && accepted > 0) {
            if (type == TD.Energy.TU) storedTU += accepted * size;
            else mEnergy += accepted * size;
            receivedEnergy.add(new MeterData(type, size, accepted));
        }
        return accepted;
    }

    @Override
    public DelegatorTileEntity<TileEntity> getItemOutputTarget(byte side) {
        return WD.te(worldObj, utils.getRealCoord(mFacing, xCoord, yCoord, zCoord, 2, 0, -1), OPOS[mFacing], false);
    }

    @Override public DelegatorTileEntity<IInventory> getItemInputTarget(byte side) {return null;}
    @Override public DelegatorTileEntity<IFluidHandler> getFluidInputTarget(byte side) {return null;}
    @Override public DelegatorTileEntity<IFluidHandler> getFluidOutputTarget(byte side, Fluid output) {return null;}

    // Status and interaction
    @Override public MachineStatus getStatusOverride() {return mStopped || !mStructureOkay ? null : waiting;}
    @Override public String getStatusDetail() {return mStopped || !mStructureOkay ? null : detail;}

    @Override
    public NBTTagCompound getWailaNBT(TileEntity tile, NBTTagCompound nbt) {
        super.getWailaNBT(tile, nbt);
        MachineStatusReport.writeWaila(tile, nbt);
        return nbt;
    }

    @Override
    public List<String> getWailaBody(List<String> tooltip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        super.getWailaBody(tooltip, accessor, config);
        MachineStatusReport.addWailaLine(tooltip, accessor.getNBTData());
        return tooltip;
    }

    @Override
    public void addToolTips(List<String> tips, ItemStack stack, boolean detailed) {
        FieldProcess p = FieldProcess.forId(stack.getItemDamage());
        tips.add(LH.Chat.CYAN + LH.get(I18nHandler.HAS_PROJECTOR_STRUCTURE) + " " + p.dimensions);
        tips.add(LH.get("ktfru.field.ports"));
        tips.add(LH.get("ktfru.field." + p.id));
        if (p.tu > 0) tips.add(String.format(LH.get("ktfru.field.tu"), p.tu));
        tips.addAll(ComputePower.getDesc(p.compute));
        super.addToolTips(tips, stack, detailed);
    }

    @Override
    public void onMagnifyingGlass(List<String> chat) {
        super.onMagnifyingGlass(chat);
        MachineControl.of(this).getStatusReport().renderLines(chat);
        if (failedAt != null) chat.add(LH.get(I18nHandler.STRUCTURE_LAST_FAILED_POS) + " " + failedAt);
    }

    @Override
    public boolean onBlockActivated3(EntityPlayer player, byte side, float x, float y, float z) {
        if (isServerSide() && MachineControl.onFishRightClick(this, player)) return true;
        if (player.getCurrentEquippedItem() != null && player.getCurrentEquippedItem().getItem() instanceof ItemProjector) {
            if (isServerSide()) layout(StructureContext.StringBaseMode.PROJECT, player, null);
            return true;
        }
        return super.onBlockActivated3(player, side, x, y, z);
    }

    @Override public boolean breakBlock() {
        releaseCompute();
        if (isServerSide()) layout(StructureContext.StringBaseMode.RESET, null, null);
        return super.breakBlock();
    }

    @Override public void onChunkUnload() {
        releaseCompute();
        super.onChunkUnload();
    }

    // Icons
    private static final IIconContainer BASE = new Textures.BlockIcons.CustomIcon("machines/research/monitor/base");
    private static final Map<FieldProcess, IIconContainer> FACES = new EnumMap<>(FieldProcess.class);
    static {
        for (FieldProcess p : FieldProcess.values()) FACES.put(p, new Textures.BlockIcons.CustomIcon("machines/field/" + p.id));
    }

    @Override
    public ITexture getTexture2(Block block, int pass, byte side, boolean[] visible) {
        if (!visible[side]) return null;
        ITexture base = BlockTextureDefault.get(BASE, mRGBa);
        return side == mFacing ? BlockTextureMulti.get(base, BlockTextureDefault.get(FACES.get(process()), mActive)) : base;
    }

    @Override public String getTileEntityName() {return "ktfru.multitileentity.field";}
}
