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

package cn.kuzuanpa.ktfruaddon.tile.multiblock.research;

import cn.kuzuanpa.ktfruaddon.api.i18n.texts.I18nHandler;
import cn.kuzuanpa.ktfruaddon.api.item.ItemList;
import cn.kuzuanpa.ktfruaddon.api.research.ResearchProject;
import cn.kuzuanpa.ktfruaddon.api.research.task.IResearchTask;
import cn.kuzuanpa.ktfruaddon.api.research.task.SubquantumStructureAnalysisTask;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputePower;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ICircuitChangeableTileEntity;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.IComputePart;
import cn.kuzuanpa.ktfruaddon.api.tile.control.MachineControl;
import cn.kuzuanpa.ktfruaddon.api.tile.status.MachineStatus;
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
import gregapi.gui.ContainerClientDefault;
import gregapi.gui.ContainerCommonDefault;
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
import org.jetbrains.annotations.Nullable;
import zmaster587.libVulpes.items.ItemProjector;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static gregapi.data.CS.*;

/** 30116. Advances the subquantum structure task by analysing dedicated interference data. */
public class SubquantumStructureAnalysisStation extends MultiResearchTableBase implements SpecialPartPredicate.IReceiveSpecialPart {
    public static final long COMPUTE_PER_TICK = 262144L;
    public static final int SAMPLES_PER_CYCLE = 4;
    public static final int CYCLE_TICKS = 20;

    public static final String STATUS_UNFORMED = "ktfru.subquantum_analysis.status.unformed";
    public static final String STATUS_NO_MONITOR = "ktfru.subquantum_analysis.status.no_monitor";
    public static final String STATUS_NO_TASK = "ktfru.subquantum_analysis.status.no_task";
    public static final String STATUS_COMPLETED = "ktfru.subquantum_analysis.status.completed";
    public static final String STATUS_NO_SAMPLE = "ktfru.subquantum_analysis.status.no_sample";
    public static final String STATUS_NO_COMPUTE = "ktfru.subquantum_analysis.status.no_compute";
    public static final String STATUS_RUNNING = "ktfru.subquantum_analysis.status.running";

    static {
        LH.add(STATUS_UNFORMED, "Structure incomplete");
        LH.add(STATUS_NO_MONITOR, "No research monitor bound");
        LH.add(STATUS_NO_TASK, "No pending subquantum structure analysis task");
        LH.add(STATUS_COMPLETED, "The current research project is complete");
        LH.add(STATUS_NO_SAMPLE, "Input slot needs subquantum interference data");
        LH.add(STATUS_NO_COMPUTE, "Insufficient Normal compute");
        LH.add(STATUS_RUNNING, "Analysing subquantum interference data");
        LH.add("ktfru.tooltip.multiblock.subquantum_analysis.1", "7×17×7 Subquantum Structure Analysis Station with two readout bridges around a glass sample column. Both ports are in the base.");
        LH.add("ktfru.tooltip.multiblock.subquantum_analysis.2", "Bind a research monitor with a data stick, then feed it subquantum interference data. It advances only the current project's dedicated subquantum analysis task.");
        LH.add("ktfru.tooltip.multiblock.subquantum_analysis.3", "Analyses 4 samples every 20 ticks and requires 262,144 Normal compute per tick.");
        LH.add("ktfru.subquantum_analysis.status.compute", "Normal compute per tick:");
        LH.add("ktfru.subquantum_analysis.status.rate", "Samples analysed every cycle:");
    }

    @CheckStringLayout
    private static final IStringBaseStructure STRUCTURE = new LayerStructure(StructureContext.Axis.Y).layerRule("ABCDECFDCCCGDEHIJ")
            // Sample port and compute node flank the controller.
            .fixedLayer('A',
                    " FFFFF ",
                    "FFFFFFF",
                    "IFFFFFF",
                    "KFFFFFF",
                    "CFFFFFF",
                    "FFFFFFF",
                    " FFFFF "
            )
            .fixedLayer('B',
                    "       ",
                    " FFFFF ",
                    " F   F ",
                    " F G F ",
                    " F   F ",
                    " FFFFF ",
                    "       "
            )
            .fixedLayer('C',
                    "       ",
                    " F   F ",
                    "       ",
                    "   V   ",
                    "       ",
                    " F   F ",
                    "       "
            )
            .fixedLayer('D',
                    "       ",
                    " F   F ",
                    "   Q   ",
                    "  QVQ  ",
                    "   Q   ",
                    " F   F ",
                    "       "
            )
            .fixedLayer('E',
                    "       ",
                    " FFFFF ",
                    " F   F ",
                    " F V F ",
                    " F   F ",
                    " FFFFF ",
                    "       "
            )
            // Lower readout bridge.
            .fixedLayer('F',
                    "       ",
                    " QQQ F ",
                    "   R   ",
                    "   V   ",
                    "       ",
                    " F   F ",
                    "       "
            )
            // Upper readout bridge.
            .fixedLayer('G',
                    "       ",
                    " F   F ",
                    "       ",
                    "   V   ",
                    "   R   ",
                    " F QQQ ",
                    "       "
            )
            .fixedLayer('H',
                    "       ",
                    " FFFFF ",
                    " FFQFF ",
                    " FFVFF ",
                    " FFQFF ",
                    " FFFFF ",
                    "       "
            )
            .fixedLayer('I',
                    "       ",
                    "       ",
                    "  FQF  ",
                    "   L   ",
                    "  FQF  ",
                    "       ",
                    "       "
            )
            .fixedLayer('J',
                    "       ",
                    "       ",
                    "  FFF  ",
                    "  FFF  ",
                    "  FFF  ",
                    "       ",
                    "       "
            )
            .where('Q', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31111, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('R', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31114, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('G', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31112, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('L', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31113, MultiTileEntityMultiBlockPart.NOTHING, 0)))
            .where('I', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31000, MultiTileEntityMultiBlockPart.ONLY_ITEM_FLUID, 0)))
            .where('C', new ComputePartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18002)))
            .where('K', new ControllerPredicate())
            .where('F', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18002)))
            .where('V', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31056)))
            .setOffset(-3, 0, 0);

    private final List<ChunkCoordinates> computeNodesCoord = new ArrayList<>();
    private long computePowerNeeded = COMPUTE_PER_TICK;
    private boolean computePowerEnough;
    private ChunkCoordinates lastFailedPos;
    private String status = STATUS_UNFORMED;

    @Override
    public boolean checkStructure2(ChunkCoordinates aClickedAt, Entity aPlayer, IInventory aInventory) {
        if (!worldObj.blockExists(xCoord, yCoord, zCoord)) return mStructureOkay;
        computeNodesCoord.clear();
        lastFailedPos = STRUCTURE.checkStructure(new StructureContext(this,
                (aPlayer != null || aInventory != null) ? StructureContext.StringBaseMode.SET : StructureContext.StringBaseMode.CHECK,
                worldObj, xCoord, yCoord, zCoord, mFacing, aPlayer, aInventory));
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

    protected List<IComputePart> getComputeNodes() {
        List<IComputePart> rNodes = new ArrayList<>();
        for (ChunkCoordinates tCoord : computeNodesCoord) {
            TileEntity tTile = WD.te(worldObj, tCoord, true);
            if (tTile instanceof IComputePart) rNodes.add((IComputePart)tTile);
        }
        return rNodes;
    }

    @Override
    public void readFromNBT2(NBTTagCompound aNBT) {
        super.readFromNBT2(aNBT);
        Map<ComputePower, Long> tRequired = ICircuitChangeableTileEntity.readRequiredCompute(aNBT);
        if (tRequired.containsKey(ComputePower.Normal)) computePowerNeeded = tRequired.get(ComputePower.Normal);
    }

    @Override
    public void onTick2(long aTimer, boolean aIsServerSide) {
        super.onTick2(aTimer, aIsServerSide);
        if (!aIsServerSide) return;
        if (!getStateOnOff()) {
            getComputeNodes().forEach(IComputePart::stop);
            computePowerEnough = false;
            return;
        }
        if (aTimer % 20 == 0 || monitor == null) updateMonitor();
        if (!mStructureOkay) {
            computePowerEnough = false;
            status = STATUS_UNFORMED;
            return;
        }

        ResearchProject tProject = getCurrentProject();
        if (tProject == null) {
            computePowerEnough = false;
            status = STATUS_NO_MONITOR;
            return;
        }
        if (tProject.isCompleted) {
            computePowerEnough = false;
            status = STATUS_COMPLETED;
            return;
        }

        IResearchTask tTask = getCurrentTask(tProject);
        if (tTask == null) {
            computePowerEnough = false;
            status = STATUS_NO_TASK;
            return;
        }

        computePowerEnough = IComputePart.tryStartForDemand(getComputeNodes(), ComputePower.Normal, computePowerNeeded);
        if (!computePowerEnough) {
            getComputeNodes().forEach(IComputePart::stop);
            status = STATUS_NO_COMPUTE;
            return;
        }

        long tSamples = Math.min(SAMPLES_PER_CYCLE, tTask.getRequiredProgress() - tTask.getProgress());
        if (!hasSample((int)tSamples)) {
            status = STATUS_NO_SAMPLE;
            return;
        }
        if (aTimer % CYCLE_TICKS != 0) {
            status = STATUS_RUNNING;
            return;
        }
        if (consumeSample((int)tSamples)) {
            tryPromoteCurrentProjectProgress(SubquantumStructureAnalysisTask.class, tSamples, false);
        }
        status = STATUS_RUNNING;
    }

    protected @Nullable IResearchTask getCurrentTask(ResearchProject aProject) {
        for (IResearchTask tTask : aProject.getTasks()) {
            if (tTask instanceof SubquantumStructureAnalysisTask && !tTask.isCompleted()) return tTask;
        }
        return null;
    }

    private boolean hasSample(int aAmount) {
        ItemStack tSample = slot(0);
        ItemStack tExpected = ItemList.SubquantumInterferenceData.get(1);
        return tSample != null && tExpected != null
                && tSample.stackSize >= aAmount
                && tSample.getItem() == tExpected.getItem()
                && tSample.getItemDamage() == tExpected.getItemDamage();
    }

    private boolean consumeSample(int aAmount) {
        if (!hasSample(aAmount)) return false;
        if (slot(0).stackSize <= aAmount) slotKill(0);
        else slot(0).stackSize -= aAmount;
        return true;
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
        if (tEquipped != null && bindMonitorFromUSB(aPlayer)) return true;
        return super.onBlockActivated3(aPlayer, aSide, aHitX, aHitY, aHitZ);
    }

    @Override
    public void onMagnifyingGlass2(List<String> aChatReturn) {
        super.onMagnifyingGlass2(aChatReturn);
        aChatReturn.add(LH.get(status));
        aChatReturn.add(LH.get("ktfru.subquantum_analysis.status.compute") + " " + computePowerNeeded + "/t");
        aChatReturn.add(LH.get("ktfru.subquantum_analysis.status.rate") + " " + SAMPLES_PER_CYCLE + "/" + CYCLE_TICKS + "t");
        if (lastFailedPos != null) aChatReturn.add(LH.get(I18nHandler.STRUCTURE_LAST_FAILED_POS) + " " + lastFailedPos);
    }

    @Override
    public void addToolTips(List<String> aList, ItemStack aStack, boolean aF3_H) {
        aList.add(LH.Chat.CYAN + LH.get(I18nHandler.HAS_PROJECTOR_STRUCTURE));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.tooltip.multiblock.subquantum_analysis.1"));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.tooltip.multiblock.subquantum_analysis.2"));
        aList.add(LH.Chat.WHITE + LH.get("ktfru.tooltip.multiblock.subquantum_analysis.3"));
        super.addToolTips(aList, aStack, aF3_H);
    }

    @Override
    public ItemStack[] getDefaultInventory(NBTTagCompound aNBT) {
        return new ItemStack[1];
    }

    @Override
    public boolean canDrop(int aSlot) {
        return true;
    }

    @Override
    public int[] getAccessibleSlotsFromSide2(byte aSide) {
        return new int[]{0};
    }

    @Override
    public boolean canInsertItem2(int aSlot, ItemStack aStack, byte aSide) {
        if (aSlot != 0) return false;
        ItemStack tExpected = ItemList.SubquantumInterferenceData.get(1);
        return tExpected != null
                && aStack.getItem() == tExpected.getItem()
                && aStack.getItemDamage() == tExpected.getItemDamage();
    }

    @Override
    public boolean canExtractItem2(int aSlot, ItemStack aStack, byte aSide) {
        return false;
    }

    @Override
    public Object getGUIClient2(int aGUIID, EntityPlayer aPlayer) {
        return new ContainerClientDefault(aPlayer.inventory, this, aGUIID);
    }

    @Override
    public Object getGUIServer2(int aGUIID, EntityPlayer aPlayer) {
        return new ContainerCommonDefault(aPlayer.inventory, this, aGUIID);
    }

    @Override
    public boolean breakBlock() {
        if (isServerSide()) {
            getComputeNodes().forEach(IComputePart::stop);
            STRUCTURE.checkStructure(new StructureContext(this, StructureContext.StringBaseMode.RESET,
                    worldObj, xCoord, yCoord, zCoord, mFacing, null, null));
        }
        return super.breakBlock();
    }

    @Override
    public String getTileEntityName() {
        return "ktfru.multitileentity.30116";
    }

    @Override public boolean isRunningPossible() {return getCurrentProject() != null && hasSample(1);}
    @Override public boolean isRunning() {return getStateOnOff() && status == STATUS_RUNNING;}
    @Override public MachineStatus getStatusOverride() {
        if (!getStateOnOff() || !mStructureOkay) return null;
        if (status == STATUS_NO_COMPUTE) return MachineStatus.COMPUTE_INSUFFICIENT;
        if (status == STATUS_NO_SAMPLE) return MachineStatus.ITEM_SHORTAGE;
        return null;
    }

}
