/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.recipe.recipe;

import cn.kuzuanpa.ktfruaddon.api.item.ItemList;
import cn.kuzuanpa.ktfruaddon.api.material.matList;
import cn.kuzuanpa.ktfruaddon.api.material.prefix.prefixList;
import cn.kuzuanpa.ktfruaddon.api.recipe.recipeMaps;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import gregapi.block.multitileentity.MultiTileEntityRegistry;
import gregapi.data.FL;
import gregapi.data.IL;
import gregapi.data.MT;
import gregapi.data.OP;
import gregapi.util.ST;

import static gregapi.data.CS.*;

public final class StrongMatterProduction {
    public static final long QU_PER_TICK = 1048576L;
    public static final long NU_PER_BATCH = 8388608L;

    private StrongMatterProduction() { }

    public static void init() {
        MultiTileEntityRegistry registry = GTTileEntityRegistry.ktfruaddon;

        recipeMaps.ResearchAssembler.addRecipeX(F, 262144, 2400,
                DraconicRecipes.assemblyInputs(31123, OP.plateCurved.mat(MT.Ad, 4), OP.plate.mat(matList.EtchedGold.mat, 2), registry.getItem(31122, 2),
                        prefixList.AbsolutelyPureDust.mat(MT.Nq_522, 4), IL.Circuit_Ultimate.get(2)),
                FL.array(MT.SolderingAlloy.liquid(U8, F)), ZL_FS, registry.getItem(31123));
        recipeMaps.ResearchAssembler.addRecipeX(F, 262144, 2400,
                ST.array(registry.getItem(31000), OP.plate.mat(matList.EtchedGold.mat, 1),
                        OP.wireFine.mat(MT.Nq, 8), ItemList.QuantumControlElement.get(2)),
                FL.array(MT.SolderingAlloy.liquid(U8, F)), ZL_FS, registry.getItem(31124));
        recipeMaps.ResearchAssembler.addRecipeX(F, 524288, 3600,
                DraconicRecipes.assemblyInputs(30091, OP.plate.mat(matList.EtchedGold.mat, 4), registry.getItem(31123, 2),
                        ItemList.QuantumControlElement.get(4), prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 8),
                        IL.Sensor_LuV.get(4)),
                FL.array(MT.SolderingAlloy.liquid(U16, F)), ZL_FS, registry.getItem(30091));
        recipeMaps.ResearchAssembler.addRecipeX(F, 524288, 4800,
                ST.array(OP.casingMachineDouble.mat(MT.Ad, 1), OP.plate.mat(matList.EtchedGold.mat, 4),
                        registry.getItem(31123, 2), registry.getItem(31121, 4), ItemList.QuantumControlElement.get(4),
                        IL.Circuit_Ultimate.get(8)),
                FL.array(MT.SolderingAlloy.liquid(U32, F)), ZL_FS, registry.getItem(30090));

        recipeMaps.StrongMatterSynthesis.addRecipe(F,
                ST.array(OP.ingot.mat(matList.EtchedGold.mat, 2), OP.dust.mat(MT.Naquadria, 4),
                        prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 8),
                        prefixList.AbsolutelyPureDust.mat(MT.Nq_522, 8)),
                ST.array(OP.ingot.mat(matList.StrongMatter.mat, 2)), NI, ZL_LONG, ZL_FS, ZL_FS, 7200, QU_PER_TICK, NU_PER_BATCH);
    }
}
