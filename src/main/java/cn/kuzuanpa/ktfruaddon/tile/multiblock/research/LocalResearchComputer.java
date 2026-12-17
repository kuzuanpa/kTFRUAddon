/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.tile.multiblock.research;

import cn.kuzuanpa.ktfruaddon.api.research.ResearchProject;
import cn.kuzuanpa.ktfruaddon.api.research.task.ComputeTask;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputePower;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.ControllerPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.SpecialPartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import cn.kuzuanpa.ktfruaddon.item.items.random.itemComputer;
import cn.kuzuanpa.ktfruaddon.tile.multiblock.parts.CommonPart;
import cn.kuzuanpa.ktfruaddon.tile.multiblock.parts.ItemComputePartBase;
import gregapi.data.LH;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import zmaster587.libVulpes.items.ItemProjector;

import java.util.ArrayList;
import java.util.List;

import static cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext.StringBaseMode;
import static gregapi.data.CS.SIDES_HORIZONTAL;

/** Supplies Normal research directly, before wireless controllers are researchable. */
public class LocalResearchComputer extends MultiResearchTableBase implements SpecialPartPredicate.IReceiveSpecialPart {
    public static final int ID = 32050, FIRST_CIRCUIT = 32051, TIERS = 6;
    private static final int CASING = EnergyResearchStation.BASIC_CASING;
    private static final String NBT_REMAINDER = "researchComputeQuarters";
    private final List<ItemComputePartBase> racks = new ArrayList<>(3);
    private long circuitQuarters, remainder;

    // Structure, from left to right. Each section runs from front to back, bottom row first.
    @CheckStringLayout
    private static final IStringBaseStructure STRUCTURE = new LayerStructure(StructureContext.Axis.X)
            .layerRule("ABA")
            .fixedLayer('A',
                    "CC",
                    "CC")
            .fixedLayer('B',
                    "KP",
                    "PP")
            .where('K', new ControllerPredicate())
            .where('C', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, CASING)))
            .where('P', new SpecialPartPredicate(computeOptions()))
            .setOffset(-1, 0, 0);

    private static TileDesc[] computeOptions() {
        TileDesc[] options = new TileDesc[TIERS + 3];
        options[0] = new TileDesc(GTTileEntityRegistry.ktfruaddon, CASING);
        options[1] = new TileDesc(GTTileEntityRegistry.ktfruaddon, 32006);
        options[2] = new TileDesc(GTTileEntityRegistry.ktfruaddon, 32005);
        for (int i = 0; i < TIERS; i++) options[i + 3] = new TileDesc(GTTileEntityRegistry.ktfruaddon, FIRST_CIRCUIT + i);
        return options;
    }

    @Override
    public void receiveSpecialPart(ChunkCoordinates pos, TileEntity part) {
        if (part instanceof CircuitPart) circuitQuarters += ((CircuitPart) part).quarterUnits();
        if (part instanceof ItemComputePartBase) racks.add((ItemComputePartBase) part);
    }

    private boolean layout(StringBaseMode mode, Entity player, IInventory inventory) {
        return STRUCTURE.checkStructure(new StructureContext(this, mode, worldObj, xCoord, yCoord, zCoord, mFacing, player, inventory)) == null;
    }

    @Override
    public boolean checkStructure2(ChunkCoordinates clickedAt, Entity player, IInventory inventory) {
        if (isClientSide() || !worldObj.blockExists(xCoord, yCoord, zCoord)) return mStructureOkay;
        if (player != null || inventory != null) return layout(StringBaseMode.SET, player, inventory);
        stopRacks();
        racks.clear();
        circuitQuarters = 0;
        if (layout(StringBaseMode.CHECK, null, null)) return true;
        racks.clear();
        circuitQuarters = 0;
        return false;
    }

    @Override public boolean isInsideStructure(int x, int y, int z) {return STRUCTURE.isInsideStructure(this, mFacing, x, y, z);}
    @Override public boolean[] getValidSides() {return SIDES_HORIZONTAL;}

    // Only the fraction carries over. Rebuild capacity from the actual parts on load.
    @Override
    public void readFromNBT2(NBTTagCompound tag) {
        super.readFromNBT2(tag);
        remainder = tag.getByte(NBT_REMAINDER) & 3;
    }

    @Override
    public void writeToNBT2(NBTTagCompound tag) {
        super.writeToNBT2(tag);
        tag.setByte(NBT_REMAINDER, (byte) remainder);
    }

    // Research
    @Override
    public boolean isRunningPossible() {
        ResearchProject project = getCurrentProject();
        return mStructureOkay && (circuitQuarters > 0 || !racks.isEmpty())
                && project != null && project.isUnlocked && !project.isCompleted
                && tryPromoteCurrentProjectProgress(ComputeTask.class, ComputePower.Normal.asEntry(1), true) > 0;
    }

    @Override
    public void onTick2(long timer, boolean server) {
        super.onTick2(timer, server);
        if (!server) return;
        if (monitor == null || timer % 20 == 0) updateMonitor();
        if (!checkStructure(false) || !isRunningPossible()) {
            stopRacks();
            return;
        }

        // The board computers use eight circuits. A two-circuit block contributes exactly 1/4.
        long quarters = circuitQuarters + remainder;
        for (ItemComputePartBase rack : racks) {
            if (rack.isInvalid() || rack.getTarget(false) != this) {
                onStructureChange();
                return;
            }
            if (!rack.isActive()) {
                rack.updateComputePower();
                if (rack.getComputePower() <= 0 || !rack.tryStart(rack.getComputePower())) continue;
            }
            quarters += 4 * rack.getComputePower();
        }
        if (quarters < 4) return;
        tryPromoteCurrentProjectProgress(ComputeTask.class, ComputePower.Normal.asEntry(quarters / 4), false);
        if (remainder != quarters % 4) {
            remainder = quarters % 4;
            worldObj.markTileEntityChunkModified(xCoord, yCoord, zCoord, this);
        }
    }

    private void stopRacks() {
        for (ItemComputePartBase rack : racks) if (rack.isActive() && rack.getTarget2() == this) rack.stop();
    }

    @Override
    public void onStructureChange() {
        super.onStructureChange();
        if (isServerSide()) stopRacks();
    }

    @Override
    public void onChunkUnload() {
        stopRacks();
        super.onChunkUnload();
    }

    @Override
    public boolean breakBlock() {
        if (isServerSide()) {
            stopRacks();
            layout(StringBaseMode.RESET, null, null);
        }
        return super.breakBlock();
    }

    // Binding and display
    @Override
    public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        if (isClientSide()) return true;
        ItemStack held = player.getCurrentEquippedItem();
        if (held != null && held.getItem() instanceof ItemProjector) {
            layout(StringBaseMode.PROJECT, player, null);
            return true;
        }
        return bindMonitorFromUSB(player) || super.onBlockActivated3(player, side, hitX, hitY, hitZ);
    }

    static {
        LH.add("ktfru.research.local.layout", "3x2x2 bronze research casings. Controller at the bottom center of the front face.");
        LH.add("ktfru.research.local.parts", "The other three center positions accept casings, circuit blocks or 2/4-slot compute clusters.");
        LH.add("ktfru.research.local.bind", "Use a projector for the layout. Bind directly to a research monitor with its USB stick.");
        LH.add("ktfru.research.local.power", "Local research capacity: %s Normal/t");
    }

    @Override
    public void addToolTips(List<String> tips, ItemStack stack, boolean debug) {
        super.addToolTips(tips, stack, debug);
        tips.add(LH.get("ktfru.research.local.layout"));
        tips.add(LH.get("ktfru.research.local.parts"));
        tips.add(LH.get("ktfru.research.local.bind"));
    }

    @Override
    public void onMagnifyingGlass2(List<String> lines) {
        super.onMagnifyingGlass2(lines);
        long quarters = circuitQuarters;
        for (ItemComputePartBase rack : racks) quarters += 4 * rack.getComputePower();
        lines.add(String.format(LH.get("ktfru.research.local.power"), quarters / 4.0));
    }

    @Override public String getTileEntityName() {return "ktfru.multitileentity.research.local_computer";}

    public static class CircuitPart extends CommonPart {
        private long quarterUnits() {return itemComputer.getComputePowerFromID(24 + getMultiTileEntityID() - FIRST_CIRCUIT);}

        @Override
        public void addToolTips(List<String> tips, ItemStack stack, boolean debug) {
            super.addToolTips(tips, stack, debug);
            tips.add(String.format(LH.get("ktfru.research.local.power"), quarterUnits() / 4.0));
        }

        @Override public String getTileEntityName() {return "ktfru.multitileentity.research.local_circuit";}
    }
}
