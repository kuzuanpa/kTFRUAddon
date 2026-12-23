/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.recipe.recipe;

import cn.kuzuanpa.ktfruaddon.api.recipe.recipeMaps;
import cn.kuzuanpa.ktfruaddon.compat.draconic.DraconicIntegration;
import cn.kuzuanpa.ktfruaddon.compat.draconic.EquipmentInfusions;
import gregapi.data.IL;
import gregapi.data.MT;
import gregapi.data.OP;
import gregapi.recipes.Recipe;
import gregapi.util.ST;
import net.minecraft.item.ItemStack;

import java.util.Arrays;

import static cn.kuzuanpa.ktfruaddon.api.item.ItemList.*;
import static cn.kuzuanpa.ktfruaddon.api.material.matList.EtchedGold;
import static cn.kuzuanpa.ktfruaddon.api.material.matList.MirrorGold;
import static cn.kuzuanpa.ktfruaddon.api.recipe.FieldProcess.GENERATE;
import static cn.kuzuanpa.ktfruaddon.api.recipe.FieldProcess.OBSERVE;
import static cn.kuzuanpa.ktfruaddon.compat.draconic.DraconicIntegration.de;

public final class DraconicRecipes {
    private DraconicRecipes() {}

    public static void init() {
        if (!DraconicIntegration.enabled()) return;
        add(recipeMaps.Assembler, 8192, 600, BlankResurrectionPlate.get(1),
                OP.foil.mat(EtchedGold.mat, 1), OP.foil.mat(MirrorGold.mat, 2), QuantumControlElement.get(1));
        // Four workbench batches, with the same CPU and platinum-group metals.
        add(recipeMaps.Assembler, 8192, 600, de("draconicCore", 8, 0),
                CPUGT3660v3.get(4), IL.Circuit_Crystal_Diamond.get(4), OP.ingot.mat(MT.Draconium, 16),
                OP.plateTiny.mat(MT.Ru, 4), OP.plateTiny.mat(MT.Rh, 4), OP.plateTiny.mat(MT.Pd, 4));

        // GT requires zero-count inputs in distinct slots but does not consume them.
        add(recipeMaps.SubquantumInterferometry, 8192, 2400, DragonConfinementData.get(4),
                de("dragonHeart", 0, 0), OP.ingot.mat(MT.Draconium, 0), OP.foil.mat(EtchedGold.mat, 1), QuantumControlElement.get(1));
        add(recipeMaps.SubquantumInterferometry, 8192, 3600, DragonCoherenceData.get(4),
                ResurrectionImprint.get(0), DragonConfinementData.get(0), OP.ingot.mat(MT.DraconiumAwakened, 0), OP.foil.mat(EtchedGold.mat, 1));
        add(OBSERVE.recipes(), OBSERVE.qu, 2400, de("draconicBlock", 2, 0),
                DragonCoherenceData.get(0), de("draconium", 2, 2), de("draconicCore", 2, 0), VacuumSample.get(1));
        add(GENERATE.recipes(), GENERATE.qu, 1200, OP.dust.mat(MT.Draconium, 32),
                OP.ingot.mat(MT.Draconium, 0), DragonCoherenceData.get(0), ZeroPointMatter.get(2));
        add(OBSERVE.recipes(), OBSERVE.qu, 4800, ChaosPerturbationData.get(4),
                de("chaosShard", 0, 0), DragonCoherenceData.get(0), ZeroPointLattice.get(1), VacuumSample.get(1));

        add(recipeMaps.SubquantumInterferometry, 8192, 1200, InfusionKey.get(1),
                DragonCoherenceData.get(0), OP.foil.mat(EtchedGold.mat, 1), de("draconicCore", 1, 0), de("draconiumIngot", 1, 0));
        contacts(ChaosPhaseSplitter.get(1), 5);
        contacts(de("chaosFragment", 1, 1), 1);
        contacts(de("chaosFragment", 1, 2), 9);
        EquipmentInfusions.register();
    }

    private static void contacts(ItemStack source, int count) {
        add(OBSERVE.recipes(), OBSERVE.qu, 240 * count, ChaosContact.get(count),
                ChaosPerturbationData.get(0), source, de("draconiumIngot", count, 0), VacuumSample.get(1));
    }

    private static void add(Recipe.RecipeMap map, int power, int ticks, ItemStack output, ItemStack... inputs) {
        if (!ST.valid(output) || Arrays.stream(inputs).anyMatch(ST::invalid)
                || map.addRecipeX(false, power, ticks, inputs, output) == null)
            throw new IllegalStateException("Invalid draconic recipe in " + map.mNameInternal + " for " + output);
    }

    /** Extend the original recipe, never register a second, cheaper match for the same output. */
    static ItemStack[] assemblyInputs(int id, ItemStack... base) {
        if (!DraconicIntegration.enabled()) return base;
        ItemStack[] extra;
        switch (id) {
            case 31123: // confinement ring
            case 31088: // four gravitic anchors
                extra = ST.array(OP.ingot.mat(MT.Draconium, 2)); break;
            case 30091: // nuclear stabilizer
            case 31128: // energy outlet
                extra = ST.array(de("wyvernCore", 1, 0)); break;
            case 30095: extra = ST.array(OP.ingot.mat(MT.DraconiumAwakened, 2), de("awakenedCore", 1, 0)); break;
            case 30097: extra = ST.array(DragonCoherenceData.get(0)); break;
            case 30111: extra = ST.array(de("chaoticCore", 1, 0), ChaosPerturbationData.get(0)); break;
            case 30127: extra = ST.array(OP.ingot.mat(MT.DraconiumAwakened, 2), DragonCoherenceData.get(0)); break;
            default: return base;
        }
        ItemStack[] inputs = Arrays.copyOf(base, base.length + extra.length);
        System.arraycopy(extra, 0, inputs, base.length, extra.length);
        if (inputs.length > recipeMaps.ResearchAssembler.mInputItemsCount || Arrays.stream(inputs).anyMatch(ST::invalid))
            throw new IllegalStateException("Invalid research assembly inputs for " + id);
        return inputs;
    }
}
