/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.tile.multiblock.machine.laser;

import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.CheckStringLayout;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.IStringBaseStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.StructureContext;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.mode.layer.LayerStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.AirPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.ControllerPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.stringBased.predicate.PartPredicate;
import cn.kuzuanpa.ktfruaddon.api.tile.util.TileDesc;
import cn.kuzuanpa.ktfruaddon.client.kTFRUAddonARProjectorCompact;
import gregapi.tileentity.multiblocks.MultiTileEntityMultiBlockPart;
import zmaster587.libVulpes.block.BlockMeta;

/** Industrial target chamber with focusing arrays distributed from base to crown. */
public final class LaserFusionIndustrial extends LaserFusionControllerBase {
    private static final int FOCUSING_ARRAY = 31060;
    private static final short DOWNWARD_FACING = 1;
    private static final ChamberTextures TEXTURES = new ChamberTextures("machines/fusion/laser/industrial");

    @CheckStringLayout
    private static final IStringBaseStructure STRUCTURE = new LayerStructure(StructureContext.Axis.Y).layerRule("ABCDEFGHGFEDIJK")
            // Stainless service base with four focusing arrays.
            .fixedLayer('A',
                    "                   ",
                    "                   ",
                    "                   ",
                    "                   ",
                    "                   ",
                    "      LPPPPPP      ",
                    "     PPPPPPPPL     ",
                    "     PPPPPPPPP     ",
                    "     PPPPPPPPP     ",
                    "     KPPPPPPPP     ",
                    "     PPPPPPPPP     ",
                    "     PPPPPPPPP     ",
                    "     LPPPPPPPP     ",
                    "      PPPPPPL      ",
                    "                   ",
                    "                   ",
                    "                   ",
                    "                   ",
                    "                   "
            )
            .fixedLayer('B',
                    "                   ",
                    "                   ",
                    "                   ",
                    "                   ",
                    "      PPPSPPP      ",
                    "     PAGGPGGPP     ",
                    "    PP       AP    ",
                    "    IG       GC    ",
                    "    PG       GP    ",
                    "    SP       PS    ",
                    "    PG       GP    ",
                    "    IG       GC    ",
                    "    PA       PP    ",
                    "     PPGGPGGAP     ",
                    "      PPPSPPP      ",
                    "                   ",
                    "                   ",
                    "                   ",
                    "                   "
            )
            // Lower shoulder arrays.
            .fixedLayer('C',
                    "                   ",
                    "                   ",
                    "                   ",
                    "     LGGGSGGGL     ",
                    "    PGPGGPGGPGP    ",
                    "   LGP       PGL   ",
                    "   GP         PG   ",
                    "   GG         GC   ",
                    "   GG         GG   ",
                    "   SP         PS   ",
                    "   GG         GG   ",
                    "   GG         GC   ",
                    "   GP         PG   ",
                    "   LGP       PGL   ",
                    "    PGPGGPGGPGP    ",
                    "     LGGGSGGGL     ",
                    "                   ",
                    "                   ",
                    "                   "
            )
            .fixedLayer('D',
                    "                   ",
                    "                   ",
                    "     PGGGPGGGP     ",
                    "    PAGGGPGGGAG    ",
                    "   GP         PP   ",
                    "  PA           AP  ",
                    "  GG           GG  ",
                    "  GG           GG  ",
                    "  GG           GG  ",
                    "  PP           PP  ",
                    "  GG           GG  ",
                    "  GG           GG  ",
                    "  GG           GG  ",
                    "  PA           AP  ",
                    "   PP         PG   ",
                    "    GAGGGPGGGAP    ",
                    "     PGGGPGGGP     ",
                    "                   ",
                    "                   "
            )
            // Lower focusing ring.
            .fixedLayer('E',
                    "                   ",
                    "     PPLPPPLPP     ",
                    "    LPGAGPGAGPL    ",
                    "   PA         AP   ",
                    "  LA           AL  ",
                    " PP             PP ",
                    " PG             GP ",
                    " LA             AL ",
                    " PG             GP ",
                    " PP      A      PP ",
                    " PG             GP ",
                    " LA             AL ",
                    " PG             GP ",
                    " PP             PP ",
                    "  LA           AL  ",
                    "   PA         AP   ",
                    "    LPGAGPGAGPL    ",
                    "     PPLPPPLPP     ",
                    "                   "
            )
            .fixedLayer('F',
                    "                   ",
                    "     PGGGPGGGP     ",
                    "    G         G    ",
                    "   P           P   ",
                    "  G             G  ",
                    " P               P ",
                    " G               G ",
                    " G               G ",
                    " G      AAA      G ",
                    " P      AAA      P ",
                    " G      AAA      G ",
                    " G               G ",
                    " G               G ",
                    " P               P ",
                    "  G             G  ",
                    "   P           P   ",
                    "    G         G    ",
                    "     PGGGPGGGP     ",
                    "                   "
            )
            .fixedLayer('G',
                    "    PGGGGPGGGGP    ",
                    "   GGPGGGPGGGPGG   ",
                    "  PGG         GGP  ",
                    " GGP           PGG ",
                    "PGG             GGP",
                    "GP               PG",
                    "GG               GG",
                    "GG               GG",
                    "GG      AAA      GG",
                    "PP      AAA      PP",
                    "GG      AAA      GG",
                    "GG               GG",
                    "GG               GG",
                    "GP               PG",
                    "PGG             GGP",
                    " GGP           PGG ",
                    "  PGG         GGP  ",
                    "   GGPGGGPGGGPGG   ",
                    "    PGGGGPGGGGP    "
            )
            // Equatorial focusing ring.
            .fixedLayer('H',
                    "    PPPLPPPLPPP    ",
                    "   L           L   ",
                    "  P             P  ",
                    " L               L ",
                    "P                 P",
                    "P                 P",
                    "P                 P",
                    "L                 L",
                    "P       AAA       P",
                    "P       AAA       P",
                    "P       AAA       P",
                    "L                 L",
                    "P                 P",
                    "P                 P",
                    "P                 P",
                    " L               L ",
                    "  P             P  ",
                    "   L           L   ",
                    "    PPPLPPPLPPP    "
            )
            // Upper shoulder arrays.
            .fixedLayer('I',
                    "                   ",
                    "                   ",
                    "                   ",
                    "     UGGGPGGGU     ",
                    "    PGPGGPGGPGP    ",
                    "   UGP       PGU   ",
                    "   GP         PG   ",
                    "   GG         GG   ",
                    "   GG         GG   ",
                    "   PP         PP   ",
                    "   GG         GG   ",
                    "   GG         GG   ",
                    "   GP         PG   ",
                    "   UGP       PGU   ",
                    "    PGPGGPGGPGP    ",
                    "     UGGGPGGGU     ",
                    "                   ",
                    "                   ",
                    "                   "
            )
            .fixedLayer('J',
                    "                   ",
                    "                   ",
                    "                   ",
                    "                   ",
                    "      PPPPPPP      ",
                    "     PAGGPGGPP     ",
                    "    PP       AP    ",
                    "    PG       GP    ",
                    "    PG       GP    ",
                    "    PP       PP    ",
                    "    PG       GP    ",
                    "    PG       GP    ",
                    "    PA       PP    ",
                    "     PPGGPGGAP     ",
                    "      PPPPPPP      ",
                    "                   ",
                    "                   ",
                    "                   ",
                    "                   "
            )
            // Crown arrays between the roof panes.
            .fixedLayer('K',
                    "                   ",
                    "                   ",
                    "                   ",
                    "                   ",
                    "                   ",
                    "      UPPPPPP      ",
                    "     PGGGPGGGU     ",
                    "     PGGGPGGGP     ",
                    "     PGGGPGGGP     ",
                    "     PPPPPPPPP     ",
                    "     PGGGPGGGP     ",
                    "     PGGGPGGGP     ",
                    "     UGGGPGGGP     ",
                    "      PPPPPPU      ",
                    "                   ",
                    "                   ",
                    "                   ",
                    "                   ",
                    "                   "
            )
            .where('P', new PartPredicate(new TileDesc(GTTileEntityRegistry.gregtech, 18002)))
            .where('S', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31062)))
            // Air recesses expose the focusing face while the outer mounting surface stays intact.
            .where('L', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, FOCUSING_ARRAY, MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN)))
            .where('U', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, FOCUSING_ARRAY, MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN, DOWNWARD_FACING)) {
                @Override
                public boolean project(StructureContext ctx, int x, int y, int z) {
                    BlockMeta array = getMetaBlockForGTTile(GTTileEntityRegistry.ktfruaddon, FOCUSING_ARRAY);
                    ((MultiTileEntityMultiBlockPart) array.GTTile).mDesign = DOWNWARD_FACING;
                    kTFRUAddonARProjectorCompact.projectBlock(ctx.world, x, y, z, array);
                    return true;
                }
            })
            .where('I', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31061, MultiTileEntityMultiBlockPart.ONLY_ITEM_IN)))
            .where('A', new AirPredicate())
            .where('C', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31063, MultiTileEntityMultiBlockPart.ONLY_ITEM_FLUID_OUT)))
            .where('G', new PartPredicate(new TileDesc(GTTileEntityRegistry.ktfruaddon, 31056)))
            .where('K', new ControllerPredicate())
            .setOffset(-9, 0, -5);

    @Override protected IStringBaseStructure getStructure() { return STRUCTURE; }
    @Override protected int laserArrayCount() { return 72; }
    @Override protected int pulseStorageCount() { return 8; }
    @Override protected long pulseCapacityPerStorage() { return 134217728L; }
    @Override protected long peakEnergyPerLaserArray() { return 41943040L; }
    @Override protected long maxPulseInputPacket() { return 2097152L; }
    @Override protected int cooldownTicks() { return 20 * 4; }

    @Override
    public String getTileEntityName() {
        return "ktfru.multitileentity.multiblock.laser_fusion.industrial";
    }

    @Override protected ChamberTextures getChamberTextures() { return TEXTURES; }
}
