package cn.kuzuanpa.ktfruaddon.tile.multiblock.machine;

import cn.kuzuanpa.ktfruaddon.api.code.BoundingBox;
import cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.base.TileEntityBaseControlledMachine;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext.StringBaseMode;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.SpecialPartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import cn.kuzuanpa.ktfruaddon.api.tile.util.utils;
import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.recipes.Recipe;
import gregapi.render.BlockTextureDefault;
import gregapi.render.BlockTextureMulti;
import gregapi.render.ITexture;
import gregapi.tileentity.delegate.DelegatorTileEntity;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import gregapi.util.ST;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.IFluidHandler;
import zmaster587.libVulpes.items.ItemProjector;

import java.util.List;

import static gregapi.data.CS.*;
import static gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart.*;

public abstract class MaskAlignerScannerBase extends TileEntityBaseControlledMachine implements SpecialPartPredicate.IReceiveSpecialPart {
    static final String TIP = "ktfru.tooltip.multiblock.maskaligner.";
    private static final String SUPPLY = "ktfru.supplyTicks";
    private static final String WET_JOB = "ktfru.immersion";
    public boolean immersionHead, immersionJob, clientJob;
    public int clientTicks;
    protected int supplyTicks;
    private byte previousVisual;
    private MachineStatus supplyProblem;
    private boolean applying;
    private long requiredLU;

    protected abstract IStringBaseStructure layout();
    protected abstract MultiTileEntityMultiBlockPart inputPort();
    protected abstract String tipKey();
    protected boolean hasHead() {return false;}
    protected boolean needsHead(Recipe recipe) {return false;}
    protected abstract MachineStatus checkSupply(boolean wet);
    protected abstract void useSupply(boolean wet);
    protected abstract void refill();

    // Structure
    static TileDesc hidden(int id, int mode) {return new TileDesc(GTTileEntityRegistry.ktfruaddon, id, mode, 1);}
    static PartPredicate part(int id) {return part(id, NOTHING);}
    static PartPredicate part(int id, int mode) {return new PartPredicate(hidden(id, mode));}
    static SpecialPartPredicate power(int id) {return new SpecialPartPredicate(hidden(id, ONLY_ENERGY_IN));}

    // WD.te can still return LAST_BROKEN_TILEENTITY during the removal tick.
    @Override public TileEntity getTileEntity(ChunkCoordinates pos) {return getTileEntity(pos.posX, pos.posY, pos.posZ);}
    @Override public TileEntity getTileEntity(int x, int y, int z) {
        return worldObj != null && worldObj.blockExists(x, y, z) ? worldObj.getTileEntity(x, y, z) : null;
    }

    protected MultiTileEntityMultiBlockPart port(int x, int y, int z) {
        TileEntity tile = getTileEntity(utils.getRealCoord(mFacing, xCoord, yCoord, zCoord, x, y, z));
        if (!(tile instanceof MultiTileEntityMultiBlockPart)) return null;
        MultiTileEntityMultiBlockPart part = (MultiTileEntityMultiBlockPart)tile;
        return part.getTarget(false) == this ? part : null;
    }

    private StructureContext context(StringBaseMode mode, byte facing, Entity player, IInventory inventory) {
        return new StructureContext(this, mode, worldObj, xCoord, yCoord, zCoord, facing, player, inventory);
    }

    private void release(byte facing) {
        layout().checkStructure(context(StringBaseMode.RESET, facing, null, null));
        ConditionPartsPos.clear();
        immersionHead = false;
    }

    @Override
    public boolean checkStructure2(ChunkCoordinates clicked, Entity player, IInventory inventory) {
        if (isClientSide() || !worldObj.blockExists(xCoord, yCoord, zCoord)) return mStructureOkay;
        if (player != null || inventory != null) layout().checkStructure(context(StringBaseMode.SET, mFacing, player, inventory));
        ConditionPartsPos.clear();
        if (layout().checkStructure(context(StringBaseMode.CHECK, mFacing, null, null)) != null || ConditionPartsPos.size() != 1) {
            release(mFacing);
            return false;
        }
        immersionHead = hasHead();
        return true;
    }

    @Override public void receiveSpecialPart(ChunkCoordinates pos, TileEntity part) {ConditionPartsPos.add(new ChunkCoordinates(pos));}
    @Override public boolean isInsideStructure(int x, int y, int z) {return layout().isInsideStructure(this, mFacing, x, y, z);}

    @Override
    public void onFacingChange(byte previous) {
        if (worldObj != null && isServerSide() && mStructureOkay && previous != mFacing && SIDES_HORIZONTAL[previous]) release(previous);
        super.onFacingChange(previous);
    }

    @Override
    public boolean breakBlock() {
        if (isServerSide()) release(mFacing);
        return super.breakBlock();
    }

    @Override
    public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        ItemStack held = player.getCurrentEquippedItem();
        if (held != null && held.getItem() instanceof ItemProjector) {
            if (isServerSide()) layout().checkStructure(context(StringBaseMode.PROJECT, mFacing, player, null));
            return true;
        }
        return super.onBlockActivated3(player, side, hitX, hitY, hitZ);
    }

    // Only the two roof sockets accept LU. The controller itself has no external energy face.
    @Override public boolean isEnergyAcceptingFrom(TagData type, byte side, boolean theoretical) {return false;}
    @Override public boolean isEnergyAcceptingFrom(MultiTileEntityMultiBlockPart part, TagData type, byte side, boolean theoretical) {
        return part.mMode == ONLY_ENERGY_IN && side == SIDE_TOP && type == TD.Energy.LU && (theoretical || !mStopped);
    }
    @Override
    public synchronized long doEnergyInjection(MultiTileEntityMultiBlockPart part, TagData type, byte side, long size, long amount, boolean inject) {
        if (!isEnergyAcceptingFrom(part, type, side, false) || amount <= 0 || Math.abs(size) < mInputMin) return 0;
        return doInject(type, side, size, amount, inject);
    }

    // Recipe and power. GT checks canOutput after auto-input and cached lookup, before consuming anything.
    @Override
    public int checkRecipe(boolean apply, boolean autoIO) {
        if (mMaxProgress > 0 || !checkStructure(false)) return DID_NOT_FIND_RECIPE;
        applying = apply && getStateOnOff() && isControllerAllValid();
        requiredLU = 0;
        supplyProblem = null;
        try {
            int result = super.checkRecipe(applying, autoIO);
            if (result == FOUND_AND_SUCCESSFULLY_USED_RECIPE) immersionJob = needsHead(mCurrentRecipe);
            return result;
        } finally {
            applying = false;
        }
    }

    @Override
    public int canOutput(Recipe recipe) {
        supplyProblem = checkSupply(needsHead(recipe));
        if (supplyProblem != null) return 0;
        int count = super.canOutput(recipe);
        if (count <= 0) return 0;
        mOutputBlocked = 0;
        requiredLU = Math.max(mInputMin, recipe.mEUt);
        return applying && mEnergy < requiredLU ? 0 : 1;
    }

    // A pipe or a player can fill the reserved output slot after the recipe starts.
    private boolean outputFull() {
        if (mMaxProgress <= 0 || mOutputItems.length == 0 || mOutputItems[0] == null) return false;
        ItemStack current = slot(getInputItemsCount()), pending = mOutputItems[0];
        return current != null && (!ST.equal(current, pending) || current.stackSize + pending.stackSize > getInventoryStackLimit());
    }

    @Override public boolean isControllerAllValid() {
        return ConditionPartsPos.size() == 1 && !outputFull()
                && (mMaxProgress <= 0 || checkSupply(immersionJob) == null) && super.isControllerAllValid();
    }

    @Override
    public void doWork(long timer) {
        // Re-probe idle inputs to wake the conditional EU port. During a job only replenish process supplies.
        if (timer % 20 == 5) {
            boolean changed = mStructureOkay ? immersionHead != hasHead() : mMaxProgress > 0;
            if (changed || timer % (mStructureOkay ? 100 : 200) == 5) checkStructure(true);
            if (mStructureOkay && outputFull()) doOutputItems();
            if (mMaxProgress <= 0) mInventoryChanged = true;
            else if (mStructureOkay && !mStopped && supplyTicks == 0) refill();
        }
        if (timer <= 40 && mMaxProgress > 0 && mEnergy < Math.max(mInputMin, mMinEnergy)) mActive = mRunning = false;
        super.doWork(timer);
        if (mMaxProgress <= 0) immersionJob = false;
    }

    @Override
    public boolean doActive(long timer, long energy) {
        if (!super.doActive(timer, energy)) return false;
        useSupply(immersionJob);
        return true;
    }

    // GT persists pending outputs. Save the process type and the unused portion of each water/tin charge separately.
    @Override
    public void readFromNBT2(NBTTagCompound nbt) {
        super.readFromNBT2(nbt);
        immersionJob = mMaxProgress > 0 && nbt.getBoolean(WET_JOB);
        supplyTicks = Math.max(0, nbt.getInteger(SUPPLY));
    }

    @Override
    public void writeToNBT2(NBTTagCompound nbt) {
        super.writeToNBT2(nbt);
        nbt.setBoolean(WET_JOB, immersionJob);
        nbt.setInteger(SUPPLY, supplyTicks);
    }

    @Override public byte getVisualData() {
        return (byte)(super.getVisualData() | (immersionHead ? 4 : 0) | (immersionJob ? 8 : 0) | (mMaxProgress > 0 && !mStopped ? 16 : 0));
    }

    @Override
    public void setVisualData(byte data) {
        super.setVisualData(data);
        immersionHead = (data & 4) != 0;
        immersionJob = (data & 8) != 0;
        clientJob = (data & 16) != 0;
    }

    @Override public boolean onTickCheck(long timer) {return super.onTickCheck(timer) || previousVisual != getVisualData();}
    @Override public void onTickResetChecks(long timer, boolean server) {
        super.onTickResetChecks(timer, server);
        previousVisual = getVisualData();
    }

    @Override
    public void onTick2(long timer, boolean server) {
        super.onTick2(timer, server);
        if (server) return;
        if (!clientJob) clientTicks = 0;
        else if (mActive && mStructureOkay) clientTicks = (clientTicks + 1) % 480;
    }

    // I/O. Pull through the actual part so automatic and piped insertion use identical filters.
    @Override public int[] getAccessibleSlotsFromSide(MultiTileEntityMultiBlockPart part, byte side) {
        return part.mMode == ONLY_ITEM_IN ? ACCESSIBLE_INPUTS : part.mMode == ONLY_ITEM_OUT ? ACCESSIBLE_OUTPUTS : ZL_INTEGER;
    }
    @Override public boolean canInsertItem(MultiTileEntityMultiBlockPart part, int slot, ItemStack stack, byte side) {
        return part.mMode == ONLY_ITEM_IN && super.canInsertItem2(slot, stack, side);
    }
    @Override public boolean isItemValidForSlot(MultiTileEntityMultiBlockPart part, int slot, ItemStack stack) {
        return canInsertItem(part, slot, stack, SIDE_ANY);
    }
    @Override public int[] getAccessibleSlotsFromSide2(byte side) {return ZL_INTEGER;}
    @Override public boolean canInsertItem2(int slot, ItemStack stack, byte side) {return false;}
    @Override public boolean canExtractItem2(int slot, ItemStack stack, byte side) {return false;}
    @Override public boolean canExtractItem(MultiTileEntityMultiBlockPart part, int slot, ItemStack stack, byte side) {
        return part.mMode == ONLY_ITEM_OUT && super.canExtractItem2(slot, stack, side);
    }

    protected void pull(MultiTileEntityMultiBlockPart part) {
        if (part != null) ST.moveAll(part.getAdjacentInventory(mFacing), part.delegator(mFacing));
    }
    @Override public void doInputItems() {if (!mDisabledItemInput) pull(inputPort());}
    @Override public DelegatorTileEntity<IInventory> getItemInputTarget(byte side) {
        MultiTileEntityMultiBlockPart part = inputPort();
        return part == null ? null : part.getAdjacentInventory(mFacing);
    }
    @Override public DelegatorTileEntity<TileEntity> getItemOutputTarget(byte side) {
        MultiTileEntityMultiBlockPart part = port(2, 0, 0);
        return part == null ? null : part.getAdjacentTileEntity(mFacing);
    }
    @Override public void doOutputItems() {
        if (mDisabledItemOutput) return;
        MultiTileEntityMultiBlockPart part = port(2, 0, 0);
        if (part != null) ST.moveAll(part.delegator(mFacing), part.getAdjacentTileEntity(mFacing));
    }
    @Override public DelegatorTileEntity<IFluidHandler> getFluidInputTarget(byte side) {return null;}
    @Override public DelegatorTileEntity<IFluidHandler> getFluidOutputTarget(byte side, Fluid output) {return null;}

    // Status and rendering
    protected MachineStatus supplyStatus() {
        if (!mStructureOkay || mStopped || mActive) return null;
        return mMaxProgress > 0 ? checkSupply(immersionJob) : supplyProblem;
    }

    @Override public MachineStatus getStatusOverride() {
        if (!mStructureOkay || mStopped || mActive) return null;
        MachineStatus problem = supplyStatus();
        if (problem != null) return problem;
        if (outputFull() || (mMaxProgress <= 0 && mOutputBlocked != 0)) return MachineStatus.OUTPUT_BLOCKED_ITEM;
        if (requiredLU > mEnergy && mMaxProgress == 0) return MachineStatus.ENERGY_SHORTAGE;
        return null;
    }

    @Override
    public void addToolTips(List<String> lines, ItemStack stack, boolean debug) {
        lines.add(LH.Chat.CYAN + LH.get(I18nHandler.HAS_PROJECTOR_STRUCTURE));
        for (int i = 1; i <= 4; i++) lines.add(LH.Chat.WHITE + LH.get(TIP + tipKey() + "." + i));
        super.addToolTips(lines, stack, debug);
    }

    @Override public AxisAlignedBB getRenderBoundingBox() {
        BoundingBox box = layout().getWorldBounds(this, mFacing);
        return AxisAlignedBB.getBoundingBox(box.minX, box.minY, box.minZ, box.maxX + 1, box.maxY + 1, box.maxZ + 1);
    }
    @Override public ITexture getTexture2(Block block, int pass, byte side, boolean[] visible) {
        if (mStructureOkay || !visible[side]) return null;
        ITexture casing = BlockTextureDefault.get(MaskAlignerUVPlus.sTextureSides, mRGBa);
        return side == mFacing ? BlockTextureMulti.get(casing, BlockTextureDefault.get(MaskAlignerUVPlus.sOverlayFront)) : casing;
    }
}
