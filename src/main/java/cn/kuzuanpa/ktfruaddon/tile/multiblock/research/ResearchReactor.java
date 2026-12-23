package cn.kuzuanpa.ktfruaddon.tile.multiblock.research;

import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import gregapi.tileentity.delegate.DelegatorTileEntity;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.IFluidHandler;

/** Chemical synthesis with the same database and external I/O positions as the workbenches. */
public class ResearchReactor extends ResearchAssembler {
    @CheckStringLayout
    private static final IStringBaseStructure STRUCTURE = new LayerStructure(StructureContext.Axis.Y)
            .layerRule("AA")
            .fixedLayer('A',
                    " W",
                    "GP",
                    "WW"
            )
            .where('W', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18002, MultiTileEntityMultiBlockPart.EVERYTHING)))
            .where('G', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31056)))
            .where('P', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31038)))
            .setOffset(0, 0, 0);
    private static final Design REACTOR = new Design("reactor", STRUCTURE);

    @Override protected Design design() {return REACTOR;}
    @Override public String getTileEntityName() {return "ktfru.multitileentity.multiblock.research.reactor";}

    @Override
    public DelegatorTileEntity<IFluidHandler> getFluidOutputTarget(byte aSide, Fluid aOutput) {
        return getAdjacentTank(aSide);
    }
}
