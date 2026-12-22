/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 */
package cn.kuzuanpa.ktfruaddon.recipe.recipe;

import cn.kuzuanpa.ktfruaddon.api.material.matList;
import cn.kuzuanpa.ktfruaddon.api.material.prefix.prefixList;
import cn.kuzuanpa.ktfruaddon.api.recipe.recipeMaps;
import gregapi.block.multitileentity.MultiTileEntityRegistry;
import gregapi.data.FL;
import gregapi.data.IL;
import gregapi.data.MT;
import gregapi.data.OP;
import gregapi.data.RM;
import gregapi.data.CS;
import gregapi.util.ST;

/**
 * Q1-R01 through Q1-R06.  R01 stays on its own recipe map so ordinary
 * machines cannot bypass the paired-relay conditions.
 */
public final class QuantumEntry {
    private QuantumEntry() { }

    public static void init() {
        MultiTileEntityRegistry registry = MultiTileEntityRegistry.getRegistry("ktfru.multitileentity");

        // Q1-R01: each end contributes its own analytical-pure material. The
        // relay only settles the primary-side completion and its QU reward.
        recipeMaps.QuantumCommunication.addRecipeX(CS.F, 8192, 3600,
                ST.array(prefixList.AnalyticalPureDust.mat(matList.Ij.mat, 4)),
                CS.ZL_FS, CS.ZL_FS, OP.ingot.mat(matList.MirrorGold.mat, 1));

        // Q1-R01b: the consuming end runs the same map but produces no item, so
        // the pair can tell the producing end from the one that only supplies
        // its own analytical-pure material and LU.
        recipeMaps.QuantumCommunication.addRecipeX(CS.F, 8192, 3600,
                ST.array(prefixList.AnalyticalPureDust.mat(MT.Nq_522, 4)),
                CS.ZL_FS, CS.ZL_FS);

        // Q1-R02: economical re-synthesis after the first live-relay sample has
        // been studied. The sample is a seed: one ingot becomes two, while each
        // additional ingot costs half the analytical-pure input of R01.
        recipeMaps.MirrorGoldSynthesis.addRecipeX(CS.F, 8192, 2400,
                ST.array(OP.ingot.mat(matList.MirrorGold.mat, 1),
                        prefixList.AnalyticalPureDust.mat(matList.Ij.mat, 2),
                        prefixList.AnalyticalPureDust.mat(MT.Nq_522, 2),
                        OP.nugget.mat(matList.Ij.mat, 4)),
                CS.ZL_FS, CS.ZL_FS, OP.ingot.mat(matList.MirrorGold.mat, 2));

        // Q1-R03: production-grade Mirror Gold plates have an absolute-purity
        // hard gate. 30073 is an 8192 EU/t machine, so the recipe must fit it.
        recipeMaps.MirrorGoldSynthesis.addRecipeX(CS.F, 8192, 4800,
                ST.array(prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 8),
                        prefixList.AbsolutelyPureDust.mat(MT.Nq_522, 4),
                        prefixList.AbsolutelyPureDust.mat(MT.Pt, 4),
                        OP.nugget.mat(matList.Ij.mat, 16),
                        OP.ingot.mat(matList.MirrorGold.mat, 1)),
                CS.ZL_FS, CS.ZL_FS, OP.plate.mat(matList.MirrorGold.mat, 2));

        // Mirror Gold plates still require the high-purity synthesis above.
        RM.RollingMill.addRecipe1(CS.F, 16, 128, OP.ingot.mat(matList.Ij.mat, 1), OP.plate.mat(matList.Ij.mat, 1));
        RM.RollingMill.addRecipe1(CS.F, 16, 128, OP.ingot.mat(matList.QuantumSilver.mat, 1), OP.plate.mat(matList.QuantumSilver.mat, 1));
        RM.RollingMill.addRecipe1(CS.F, 16, 128, OP.ingot.mat(matList.EtchedGold.mat, 1), OP.plate.mat(matList.EtchedGold.mat, 1));
        RM.ClusterMill.addRecipe1(CS.F, 16, 128, OP.plate.mat(matList.MirrorGold.mat, 1), OP.foil.mat(matList.MirrorGold.mat, 4));
        RM.ClusterMill.addRecipe1(CS.F, 16, 128, OP.plate.mat(matList.QuantumSilver.mat, 1), OP.foil.mat(matList.QuantumSilver.mat, 4));
        RM.RollingMill.addRecipe1(CS.F, 2048, 400, OP.ingot.mat(matList.StrongMatter.mat, 1), OP.plate.mat(matList.StrongMatter.mat, 1));
        RM.ClusterMill.addRecipe1(CS.F, 16, 128, OP.plate.mat(matList.EtchedGold.mat, 1), OP.foil.mat(matList.EtchedGold.mat, 4));

        // Q1-R04: analytical purity is sufficient for a first substrate; the
        // absolute-purity Ij core is reserved for the coherence-critical parts.
        recipeMaps.Assembler.addRecipeX(CS.F, 4096, 1200,
                ST.array(prefixList.AnalyticalPureDust.mat(MT.Pt, 4),
                        OP.foil.mat(MT.Pt, 4),
                        OP.wireFine.mat(MT.Naquadah, 16),
                        IL.Circuit_Elite.get(1)),
                FL.array(MT.SolderingAlloy.liquid(CS.U2, CS.F)), CS.ZL_FS,
                registry.getItem(31112));

        // Q1-R05: the discovery relay uses iridium shielding and a platinum substrate.
        recipeMaps.Assembler.addRecipeX(CS.F, 8192, 1600,
                ST.array(OP.plate.mat(MT.Ir, 4), registry.getItem(31112)),
                FL.array(MT.SolderingAlloy.liquid(CS.U4, CS.F)), CS.ZL_FS, registry.getItem(31111));

        // Q1-R06: simple platinum channels bootstrap the relay. Readout coils
        // still consume mirror gold after the first successful run.
        recipeMaps.Assembler.addRecipeX(CS.F, 8192, 2400,
                ST.array(OP.plate.mat(MT.Pt, 1),
                        prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 4),
                        IL.Emitter_LuV.get(1), IL.Circuit_Ultimate.get(1)),
                FL.array(MT.SolderingAlloy.liquid(CS.U4, CS.F)), CS.ZL_FS,
                registry.getItem(31113));
        recipeMaps.Assembler.addRecipeX(CS.F, 4096, 1600,
                ST.array(OP.foil.mat(matList.MirrorGold.mat, 2),
                        prefixList.AnalyticalPureDust.mat(matList.Ij.mat, 2),
                        OP.wireFine.mat(MT.Naquadah, 16), IL.Circuit_Elite.get(1)),
                FL.array(MT.SolderingAlloy.liquid(CS.U2, CS.F)), CS.ZL_FS,
                registry.getItem(31114));

        // Q2-R01: quantumization is an in-machine operation, not an
        // intermediate material.  It prepares the field components that the
        // synthesis chamber must contain before it can form Quantum Gold.
        recipeMaps.MirrorGoldQuantumization.addRecipeX(CS.F, 16384, 2400,
                ST.array(OP.plate.mat(matList.MirrorGold.mat, 1),
                        prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 8),
                        prefixList.AbsolutelyPureDust.mat(MT.Nq_522, 4),
                        IL.Emitter_LuV.get(2), IL.Circuit_Ultimate.get(1)),
                FL.array(MT.SolderingAlloy.liquid(CS.U4, CS.F)), CS.ZL_FS,
                registry.getItem(31115));
        recipeMaps.MirrorGoldQuantumization.addRecipeX(CS.F, 16384, 2400,
                ST.array(OP.foil.mat(matList.MirrorGold.mat, 4),
                        prefixList.AbsolutelyPureDust.mat(MT.Nq_522, 4),
                        registry.getItem(31112), OP.wireFine.mat(MT.Nq, 16),
                        IL.Circuit_Ultimate.get(1)),
                FL.array(MT.SolderingAlloy.liquid(CS.U4, CS.F)), CS.ZL_FS,
                registry.getItem(31116));

        // Produce the first research sample before the synthesis chamber is unlocked.
        recipeMaps.MirrorGoldQuantumization.addRecipeX(CS.F, 16384, 19200,
                ST.array(OP.plate.mat(matList.MirrorGold.mat, 2),
                        OP.dustTiny.mat(MT.Nq_522, 8),
                        OP.nugget.mat(matList.Ij.mat, 16),
                        prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 16)),
                CS.ZL_FS, CS.ZL_FS, OP.ingot.mat(matList.QuantumSilver.mat, 1));

        // The multiblock produces Quantum Gold faster and uses less Mirror Gold and pure Ij.
        recipeMaps.QuantumSilverSynthesis.addRecipeX(CS.F, 65536, 4800,
                ST.array(OP.plate.mat(matList.MirrorGold.mat, 1),
                        OP.dustTiny.mat(MT.Nq_522, 8),
                        OP.nugget.mat(matList.Ij.mat, 16),
                        prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 8)),
                CS.ZL_FS, CS.ZL_FS, OP.ingot.mat(matList.QuantumSilver.mat, 1));

    }
}
