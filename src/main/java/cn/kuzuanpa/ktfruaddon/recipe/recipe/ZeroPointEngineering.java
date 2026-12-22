/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.recipe.recipe;

import cn.kuzuanpa.ktfruaddon.api.item.ItemList;
import cn.kuzuanpa.ktfruaddon.api.recipe.ExtractionMode;
import cn.kuzuanpa.ktfruaddon.api.recipe.FieldProcess;
import cn.kuzuanpa.ktfruaddon.api.recipe.recipeMaps;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import gregapi.block.multitileentity.MultiTileEntityRegistry;
import gregapi.data.FL;
import gregapi.data.IL;
import gregapi.data.MT;
import gregapi.data.OP;
import gregapi.oredict.OreDictMaterial;
import gregapi.util.ST;
import net.minecraft.item.ItemStack;

import static cn.kuzuanpa.ktfruaddon.api.item.ItemList.*;
import static cn.kuzuanpa.ktfruaddon.api.material.matList.*;
import static cn.kuzuanpa.ktfruaddon.api.recipe.FieldProcess.*;
import static gregapi.data.CS.*;

public final class ZeroPointEngineering {
    private ZeroPointEngineering() { }

    public static void init() {
        assembleEquipment(GTTileEntityRegistry.ktfruaddon);
        observeAndExtract();
        generateMatter();
        writeStructures();
        compileRules();
    }

    private static void assembleEquipment(MultiTileEntityRegistry k) {
        // Structural runs yield 16 parts; sensors, stabilizers and controllers are individual instruments.
        assemble(31135, 16, 1200, OP.plate.mat(StrongMatter.mat, 1), OP.plate.mat(MirrorGold.mat, 4),
                OP.foil.mat(QuantumSilver.mat, 8), OP.plate.mat(MT.Ir, 8));
        assemble(30093, 1, 2400, k.getItem(31135, 2), k.getItem(31123), IL.Sensor_LuV.get(2),
                QuantumControlElement.get(2), NuclearBindingResponseData.get(1));
        assemble(30092, 1, 3600, k.getItem(31135, 4), k.getItem(30093), k.getItem(31121, 2),
                IL.Emitter_LuV.get(4), IL.Circuit_Ultimate.get(4), NuclearScaleConfinementData.get(1));

        assemble(31136, 16, 1600, OP.plate.mat(StrongMatter.mat, 1), OP.plate.mat(MirrorGold.mat, 4),
                OP.plate.mat(QuantumSilver.mat, 2), OP.foil.mat(EtchedGold.mat, 4), VacuumFieldData.get(0));
        assemble(30095, 1, 2400, k.getItem(31136, 2), k.getItem(31122, 2), QuantumControlElement.get(2),
                IL.Sensor_LuV.get(2), VacuumFieldData.get(1));
        assemble(31128, 1, 1800, k.getItem(31000), OP.plate.mat(StrongMatter.mat, 1),
                IL.Emitter_LuV.get(4), QuantumControlElement.get(2), VacuumFieldData.get(0));
        assemble(30094, 1, 4800, k.getItem(31136, 4), k.getItem(30095), k.getItem(30093),
                IL.Circuit_Ultimate.get(8), VacuumSample.get(1));

        assemble(31137, 16, 1800, OP.plate.mat(MT.Ad, 8), OP.plate.mat(EtchedGold.mat, 1),
                OP.plate.mat(QuantumSilver.mat, 2), k.getItem(31122), VacuumFieldData.get(0));
        assemble(30096, 1, 4800, k.getItem(31137, 4), k.getItem(30095, 2), OP.plate.mat(StrongMatter.mat, 2),
                IL.Emitter_LuV.get(4), IL.Circuit_Ultimate.get(8), VacuumSample.get(2));
        assemble(30097, 1, 3600, k.getItem(31137, 4), k.getItem(31133, 2), IL.Sensor_LuV.get(4),
                QuantumControlElement.get(4), ZeroPointMatter.get(2));

        assemble(30110, 1, 2400, ZeroPointLattice.get(1), k.getItem(31083), k.getItem(31122, 2), IL.Sensor_LuV.get(4));
        assemble(30111, 1, 2400, ZeroPointLattice.get(1), k.getItem(30095), k.getItem(31121, 2), IL.Emitter_LuV.get(4));
        assemble(30112, 1, 2400, ZeroPointLattice.get(1), k.getItem(31133, 2), IL.Circuit_Ultimate.get(4), QuantumControlElement.get(2));
        assemble(30113, 1, 2400, ZeroPointLattice.get(1), k.getItem(31000), VacuumFieldData.get(1), QuantumControlElement.get(4));
        assemble(31129, 1, 1800, k.getItem(31000), k.getItem(31083), OP.plate.mat(EtchedGold.mat, 2), IL.Sensor_LuV.get(2));
        assemble(30098, 1, 4800, k.getItem(31137, 4), ZeroPointLattice.get(2), VacuumSample.get(2),
                OP.plate.mat(StrongMatter.mat, 2), IL.Circuit_Ultimate.get(8));

        assemble(30127, 1, 3600, PackingModule.get(1), k.getItem(30095), ZeroPointLattice.get(2),
                OP.plate.mat(StrongMatter.mat, 1), QuantumControlElement.get(4));
        assemble(30125, 1, 7200, k.getItem(31137, 8), k.getItem(30110), k.getItem(30111),
                ExchangeModule.get(1), PackingModule.get(1), OP.plate.mat(StrongMatter.mat, 4));
    }

    private static void assemble(int id, int count, int ticks, ItemStack... inputs) {
        recipeMaps.ResearchAssembler.addRecipeX(F, count == 1 ? 524288 : 131072, ticks,
                DraconicRecipes.assemblyInputs(id, inputs), FL.array(MT.SolderingAlloy.liquid(U8, F)), ZL_FS,
                GTTileEntityRegistry.ktfruaddon.getItem(id, count));
    }

    private static void observeAndExtract() {
        run(OBSERVE, 1200, VacuumFieldData.get(4), OP.foil.mat(EtchedGold.mat, 1), NuclearScaleConfinementData.get(1));
        run(OBSERVE, 2400, VacuumSample.get(4), VacuumFieldData.get(1), OP.foil.mat(QuantumSilver.mat, 2));

        // Each reusable selector defines one output packet. Only actually delivered packets advance the batch.
        extraction(MT.Cu, ExtractionMode.COPPER);
        extraction(MT.Au, ExtractionMode.GOLD);
        extraction(EtchedGold.mat, ExtractionMode.ETCHED_GOLD);
        extraction(StrongMatter.mat, ExtractionMode.STRONG_MATTER);
    }

    private static void extraction(OreDictMaterial selector, ExtractionMode mode) {
        EXTRACT.recipes().addRecipe(F,
                ST.array(VacuumSample.get(1), VacuumFieldData.get(0), OP.plate.mat(selector, 0)),
                ST.array(ExtractionRecord.get(1)), NI, ZL_LONG, ZL_FS, ZL_FS, ExtractionMode.DURATION, mode.drive, mode.packet);
    }

    private static void generateMatter() {
        run(GENERATE, 2400, ZeroPointMatter.get(16), VacuumSample.get(1),
                OP.ingot.mat(StrongMatter.mat, 1), VacuumFieldData.get(0));
        // The template is not consumed. A heavier nucleus costs more stock and more quantum work.
        element(MT.C, 1, 16, 160);
        element(MT.Si, 1, 16, 240);
        element(MT.Fe, 1, 12, 320);
        element(MT.Cu, 1, 12, 360);
        element(MT.Au, 2, 8, 640);
        element(MT.U_238, 3, 4, 960);
        for (OreDictMaterial rare : new OreDictMaterial[]{MT.Pt, MT.Ir, MT.Os}) {
            run(GENERATE, 1200, OP.dust.mat(rare, 8), ZeroPointMatter.get(2), OP.dust.mat(rare, 0), ExchangeModule.get(0));
        }
    }

    private static void element(OreDictMaterial material, int cost, int yield, int ticks) {
        run(GENERATE, ticks, OP.dust.mat(material, yield), ZeroPointMatter.get(cost), OP.dust.mat(material, 0));
    }

    private static void writeStructures() {
        // Separate programs, not a superset of the same recipe: the GT matcher ignores extra input stacks.
        lattice(VacuumFieldData, 4);
        lattice(PackingModule, 8);
        run(WRITE, 600, OP.gem.mat(MT.Diamond, 8), ZeroPointMatter.get(1), OP.dust.mat(MT.C, 8), OP.gem.mat(MT.Diamond, 0));
        run(WRITE, 1200, OP.plate.mat(PEEK.mat, 8), ZeroPointMatter.get(2), OP.dust.mat(MT.C, 8), OP.plate.mat(PEEK.mat, 0));
        run(WRITE, 1800, OP.plate.mat(MT.Graphene, 8), ZeroPointMatter.get(2), OP.dust.mat(MT.C, 8), OP.plate.mat(MT.Graphene, 0));
    }

    private static void lattice(ItemList program, int yield) {
        run(WRITE, 1600, ZeroPointLattice.get(yield), program.get(0), ZeroPointMatter.get(2),
                OP.dust.mat(MT.C, 4), OP.dust.mat(MT.Si, 4));
    }

    private static void compileRules() {
        run(COMPILE, 2400, ExchangeModule.get(4), ZeroPointLattice.get(2), ZeroPointMatter.get(2),
                VacuumSample.get(1), OP.ingot.mat(MT.Au, 0));
        run(COMPILE, 2400, PackingModule.get(4), ZeroPointLattice.get(2), ZeroPointMatter.get(2),
                VacuumSample.get(1), OP.gem.mat(MT.Diamond, 0));
        run(SYNTHESIZE, 7200, OP.ingot.mat(MT.Infinity, 8), OP.ingot.mat(StrongMatter.mat, 2),
                ZeroPointMatter.get(8), VacuumSample.get(4), ExchangeModule.get(1));
    }

    private static void run(FieldProcess process, int ticks, ItemStack result, ItemStack... inputs) {
        process.recipes().addRecipeX(F, process.qu, ticks, inputs, result);
    }
}
