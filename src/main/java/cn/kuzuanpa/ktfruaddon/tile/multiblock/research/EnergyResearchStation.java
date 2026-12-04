/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.tile.multiblock.research;

import cn.kuzuanpa.ktfruaddon.api.research.ResearchProject;
import cn.kuzuanpa.ktfruaddon.api.research.task.EnergyTask;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.ControllerPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonResearch;
import gregapi.code.TagData;
import gregapi.data.LH;
import gregapi.data.TD;
import gregapi.old.Textures;
import gregapi.render.BlockTextureDefault;
import gregapi.render.BlockTextureMulti;
import gregapi.render.IIconContainer;
import gregapi.render.ITexture;
import gregapi.tileentity.multiblocks.IMultiBlockEnergy;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import gregapi.util.UT;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChunkCoordinates;
import zmaster587.libVulpes.items.ItemProjector;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

import static gregapi.data.CS.SIDES_HORIZONTAL;
import static gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN;

public class EnergyResearchStation extends MultiResearchTableBase implements IMultiBlockEnergy {
    public static final int BASIC_ID = 30122, ADVANCED_ID = 30123;
    public static final int BASIC_CASING = 31140, ADVANCED_CASING = 31141;
    public static final int EU_PORT = 31142, RU_PORT = 31143, LU_PORT = 31144, MU_PORT = 31145;
    public static final int CU_PORT = 31146, NU_PORT = 31147, QU_PORT = 31148, TU_PORT = 31149;
    private static final long MAX_PACKET = 16777216L;

    @CheckStringLayout
    private static final IStringBaseStructure BASIC = new LayerStructure(StructureContext.Axis.Y)
            .layerRule("A")
            .fixedLayer('A',
                    "CEC",
                    "KCR",
                    "CLC")
            .where('K', new ControllerPredicate())
            .where('C', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, BASIC_CASING)))
            .where('E', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, EU_PORT, ONLY_ENERGY_IN)))
            .where('R', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, RU_PORT, ONLY_ENERGY_IN)))
            .where('L', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, LU_PORT, ONLY_ENERGY_IN)))
            .setOffset(-1, 0, 0);

    @CheckStringLayout
    private static final IStringBaseStructure ADVANCED = new LayerStructure(StructureContext.Axis.Y)
            .layerRule("A")
            .fixedLayer('A',
                    "CMC",
                    "KCN",
                    "QUT")
            .where('K', new ControllerPredicate())
            .where('C', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, ADVANCED_CASING)))
            .where('M', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, MU_PORT, ONLY_ENERGY_IN)))
            .where('U', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, CU_PORT, ONLY_ENERGY_IN)))
            .where('N', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, NU_PORT, ONLY_ENERGY_IN)))
            .where('Q', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, QU_PORT, ONLY_ENERGY_IN)))
            .where('T', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, TU_PORT, ONLY_ENERGY_IN)))
            .setOffset(-1, 0, 0);

    private static final IIconContainer BASE = new Textures.BlockIcons.CustomIcon("machines/research/monitor/base");
    private static final IIconContainer FRONT = new Textures.BlockIcons.CustomIcon("machines/research/monitor/front");

    static {
        LH.add("ktfru.research.energy.basic", "3x1x3 research station with separate EU, RU and LU inputs.");
        LH.add("ktfru.research.energy.advanced", "3x1x3 research station with separate MU, CU, NU, QU and TU inputs.");
        LH.add("ktfru.research.energy.bind", "Use a projector for the layout and a monitor-linked USB stick to select the research network.");
    }

    // Structure and monitor
    private IStringBaseStructure structure() {
        return getMultiTileEntityID() == ADVANCED_ID ? ADVANCED : BASIC;
    }

    @Override
    public boolean checkStructure2(ChunkCoordinates clickedAt, Entity player, IInventory inventory) {
        if (isClientSide() || !worldObj.blockExists(xCoord, yCoord, zCoord)) return mStructureOkay;
        StructureContext.StringBaseMode mode = player != null || inventory != null
                ? StructureContext.StringBaseMode.SET : StructureContext.StringBaseMode.CHECK;
        return checkLayout(mode, player, inventory);
    }

    private boolean checkLayout(StructureContext.StringBaseMode mode, Entity player, IInventory inventory) {
        return structure().checkStructure(new StructureContext(this, mode,
                worldObj, xCoord, yCoord, zCoord, mFacing, player, inventory)) == null;
    }

    @Override public boolean isInsideStructure(int x, int y, int z) {return structure().isInsideStructure(this, mFacing, x, y, z);}
    @Override public boolean[] getValidSides() {return SIDES_HORIZONTAL;}

    @Override
    public void onTick2(long timer, boolean server) {
        super.onTick2(timer, server);
        if (server && (monitor == null || timer % 20 == 0)) updateMonitor();
    }

    @Override
    public boolean onBlockActivated3(EntityPlayer player, byte side, float hitX, float hitY, float hitZ) {
        if (isClientSide()) return true;
        ItemStack held = player.getCurrentEquippedItem();
        if (held != null && held.getItem() instanceof ItemProjector) {
            checkLayout(StructureContext.StringBaseMode.PROJECT, player, null);
            return true;
        }
        return bindMonitorFromUSB(player) || super.onBlockActivated3(player, side, hitX, hitY, hitZ);
    }

    @Override
    public boolean breakBlock() {
        if (isServerSide()) checkLayout(StructureContext.StringBaseMode.RESET, null, null);
        return super.breakBlock();
    }

    // Energy input
    private TagData portType(MultiTileEntityMultiBlockPart part) {
        switch (part.getMultiTileEntityID()) {
            case EU_PORT: return TD.Energy.EU;
            case RU_PORT: return TD.Energy.RU;
            case LU_PORT: return TD.Energy.LU;
            case MU_PORT: return TD.Energy.MU;
            case CU_PORT: return TD.Energy.CU;
            case NU_PORT: return TD.Energy.NU;
            case QU_PORT: return TD.Energy.QU;
            case TU_PORT: return TD.Energy.TU;
            default: return null;
        }
    }

    @Override public boolean isEnergyType(MultiTileEntityMultiBlockPart part, TagData type, byte side, boolean emitting) {
        return !emitting && type != null && portType(part) == type;
    }

    @Override public Collection<TagData> getEnergyTypes(MultiTileEntityMultiBlockPart part, byte side) {
        TagData type = portType(part);
        return type == null ? Collections.emptyList() : type.AS_LIST;
    }

    @Override public boolean isEnergyAcceptingFrom(MultiTileEntityMultiBlockPart part, TagData type, byte side, boolean theoretical) {
        return isEnergyType(part, type, side, false) && (theoretical || mStructureOkay && getStateOnOff());
    }

    @Override
    public long doEnergyInjection(MultiTileEntityMultiBlockPart part, TagData type, byte side,
                                  long size, long amount, boolean commit) {
        if (!isServerSide() || !isEnergyAcceptingFrom(part, type, side, false) || amount <= 0) return 0;
        long packet = Math.abs(size);
        if (packet <= 0 || packet > MAX_PACKET) return 0;
        ResearchProject project = getCurrentProject();
        if (project == null || !project.isUnlocked || project.isCompleted
                || project.printItemMeta == DysonResearch.FIELD_RESEARCH) return 0;

        EnergyTask.EnergyCompound energy = new EnergyTask.EnergyCompound();
        energy.type = type;
        energy.voltage = packet;
        energy.ampere = amount;
        synchronized (project) {
            long points = tryPromoteCurrentProjectProgress(EnergyTask.class, energy, !commit);
            return UT.Code.divup(points, packet);
        }
    }

    @Override public long getEnergyDemanded(MultiTileEntityMultiBlockPart part, TagData type, byte side, long size) {
        return doEnergyInjection(part, type, side, size, Long.MAX_VALUE, false);
    }

    @Override public long getEnergySizeInputMin(MultiTileEntityMultiBlockPart part, TagData type, byte side) {return 1;}
    @Override public long getEnergySizeInputRecommended(MultiTileEntityMultiBlockPart part, TagData type, byte side) {return type == TD.Energy.NU ? 8192 : 32;}
    @Override public long getEnergySizeInputMax(MultiTileEntityMultiBlockPart part, TagData type, byte side) {return MAX_PACKET;}

    // Display
    @Override public String getTileEntityName() {return "ktfru.multitileentity.research.energy";}

    @Override
    public void addToolTips(List<String> tips, ItemStack stack, boolean debug) {
        super.addToolTips(tips, stack, debug);
        tips.add(LH.get(stack.getItemDamage() == ADVANCED_ID ? "ktfru.research.energy.advanced" : "ktfru.research.energy.basic"));
        tips.add(LH.get("ktfru.research.energy.bind"));
    }

    @Override
    public ITexture getTexture2(Block block, int pass, byte side, boolean[] visible) {
        if (!visible[side]) return null;
        ITexture base = BlockTextureDefault.get(BASE, mRGBa);
        return side == mFacing ? BlockTextureMulti.get(base, BlockTextureDefault.get(FRONT)) : base;
    }
}
