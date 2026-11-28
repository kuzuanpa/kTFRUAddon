/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.tile.multiblock.machine.laser;

import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.ControllerPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.AirPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;

/** Experimental target chamber with stainless steel ribs, glass panes and axial focusing arrays. */
public final class LaserFusionExperimental extends LaserFusionControllerBase {
    private static final ChamberTextures TEXTURES = new ChamberTextures("machines/fusion/laser/experimental");

    @CheckStringLayout
    private static final IStringBaseStructure STRUCTURE = new LayerStructure(StructureContext.Axis.Y).layerRule("ABCDEFGHIJK")
            // Stainless base and service connections.
            .fixedLayer('A',
                    "             ",
                    "             ",
                    "             ",
                    "   PPPPPPP   ",
                    "   PPPSPPP   ",
                    "   PPPPPPP   ",
                    "   KPPLPPP   ",
                    "   PPPPPPP   ",
                    "   PPPSPPP   ",
                    "   PPPPPPP   ",
                    "             ",
                    "             ",
                    "             "
            )
            .fixedLayer('B',
                    "             ",
                    "             ",
                    "   PPPPPPP   ",
                    "  PFGGFGGFP  ",
                    "  IG     GC  ",
                    "  PG     GP  ",
                    "  PF     FC  ",
                    "  PG     GP  ",
                    "  IG     GC  ",
                    "  PFGGFGGFP  ",
                    "   PPPPPPP   ",
                    "             ",
                    "             "
            )
            .fixedLayer('C',
                    "             ",
                    "   PGGPGGP   ",
                    "  GFGGFGGFG  ",
                    " PF       FP ",
                    " GG       GG ",
                    " GG       GG ",
                    " PF       FP ",
                    " GG       GG ",
                    " GG       GG ",
                    " PF       FP ",
                    "  GFGGFGGFG  ",
                    "   PGGPGGP   ",
                    "             "
            )
            // Lower focusing ring.
            .fixedLayer('D',
                    "             ",
                    "   PPPPPPP   ",
                    "  P       P  ",
                    " P         P ",
                    " P         P ",
                    " P         P ",
                    " L         L ",
                    " P         P ",
                    " P         P ",
                    " P         P ",
                    "  P       P  ",
                    "   PPPPPPP   ",
                    "             "
            )
            .fixedLayer('E',
                    "   PPGPGPP   ",
                    "  GFGGFGGFG  ",
                    " GG       GG ",
                    "PF         FP",
                    "PG         GP",
                    "GG         GG",
                    "PF         FP",
                    "GG         GG",
                    "PG         GP",
                    "PF         FP",
                    " GG       GG ",
                    "  GFGGFGGFG  ",
                    "   PPGPGPP   "
            )
            // Equatorial focusing ring.
            .fixedLayer('F',
                    "    FPLPF    ",
                    "   F     F   ",
                    "  L       L  ",
                    " F         F ",
                    "F           F",
                    "P     A     P",
                    "L    AAA    L",
                    "P     A     P",
                    "F           F",
                    " F         F ",
                    "  L       L  ",
                    "   F     F   ",
                    "    FFLFF    "
            )
            .fixedLayer('G',
                    "   FFGFGFF   ",
                    "  GFGGFGGFG  ",
                    " GG       GG ",
                    "FF         FF",
                    "FG         GF",
                    "GG         GG",
                    "FF         FF",
                    "GG         GG",
                    "FG         GF",
                    "FF         FF",
                    " GG       GG ",
                    "  GFGGFGGFG  ",
                    "   FFGFGFF   "
            )
            // Upper focusing ring.
            .fixedLayer('H',
                    "             ",
                    "   FFFLFFF   ",
                    "  F       F  ",
                    " F         F ",
                    " F         F ",
                    " F         F ",
                    " F         F ",
                    " F         F ",
                    " F         F ",
                    " F         F ",
                    "  F       F  ",
                    "   FFFLFFF   ",
                    "             "
            )
            .fixedLayer('I',
                    "             ",
                    "   FGGFGGF   ",
                    "  GFGGFGGFG  ",
                    " FF       FF ",
                    " GG       GG ",
                    " GG       GG ",
                    " FF       FF ",
                    " GG       GG ",
                    " GG       GG ",
                    " FF       FF ",
                    "  GFGGFGGFG  ",
                    "   FGGFGGF   ",
                    "             "
            )
            .fixedLayer('J',
                    "             ",
                    "             ",
                    "   FFFFFFF   ",
                    "  FFGGFGGFF  ",
                    "  FG     GF  ",
                    "  FG     GF  ",
                    "  FF     FF  ",
                    "  FG     GF  ",
                    "  FG     GF  ",
                    "  FFGGFGGFF  ",
                    "   FFFFFFF   ",
                    "             ",
                    "             "
            )
            .fixedLayer('K',
                    "             ",
                    "             ",
                    "             ",
                    "   FFFFFFF   ",
                    "   FGGFGGF   ",
                    "   FGGFGGF   ",
                    "   FFFLFFF   ",
                    "   FGGFGGF   ",
                    "   FGGFGGF   ",
                    "   FFFFFFF   ",
                    "             ",
                    "             ",
                    "             "
            )
            .where('P', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18002, MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN)))
            .where('S', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31062)))
            .where('L', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31060, MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN)))
            .where('I', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31061, MultiTileEntityMultiBlockPart.ONLY_ITEM_IN)))
            .where('A', new AirPredicate())
            .where('C', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31063, MultiTileEntityMultiBlockPart.ONLY_ITEM_FLUID_OUT)))
            .where('G', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31056)))
            .where('K', new ControllerPredicate())
            .where('F', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18002)))
            .setOffset(-6, 0, -3);

    @Override protected IStringBaseStructure getStructure() { return STRUCTURE; }
    @Override protected int laserArrayCount() { return 14; }
    @Override protected int pulseStorageCount() { return 2; }
    @Override protected long pulseCapacityPerStorage() { return 8L * 1024L * 1024L; }
    @Override protected long peakEnergyPerLaserArray() { return 2L * 1024L * 1024L; }
    @Override protected long maxPulseInputPacket() { return 131072L; }
    @Override protected int cooldownTicks() { return 20 * 12; }

    @Override
    public String getTileEntityName() {
        return "ktfru.multitileentity.multiblock.laser_fusion.experimental";
    }

    @Override protected ChamberTextures getChamberTextures() { return TEXTURES; }
}
