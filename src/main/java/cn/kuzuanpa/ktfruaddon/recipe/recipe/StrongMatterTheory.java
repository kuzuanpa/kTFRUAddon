/*
 * Part of kTFRUAddon. Distributed under the AGPLv3.
 */
package cn.kuzuanpa.ktfruaddon.recipe.recipe;

import cn.kuzuanpa.ktfruaddon.api.item.ItemList;
import cn.kuzuanpa.ktfruaddon.api.material.matList;
import cn.kuzuanpa.ktfruaddon.api.material.prefix.prefixList;
import cn.kuzuanpa.ktfruaddon.api.recipe.recipeMaps;
import gregapi.data.MT;
import gregapi.data.OP;
import gregapi.util.ST;

import static gregapi.data.CS.F;

/** Nuclear-scale observations for theory research, without producing Strong Matter. */
public final class StrongMatterTheory {
    private StrongMatterTheory() { }

    public static void init() {
        recipeMaps.SubquantumInterferometry.addRecipeX(F, 8192, 2400,
                ST.array(OP.foil.mat(matList.EtchedGold.mat, 1),
                        prefixList.AnalyticalPureDust.mat(MT.U_238, 8),
                        ItemList.Neutron.get(8),
                        prefixList.AbsolutelyPureDust.mat(MT.Nq_522, 4)),
                ItemList.NuclearBindingResponseData.get(4));

        recipeMaps.SubquantumInterferometry.addRecipeX(F, 8192, 3600,
                ST.array(OP.plate.mat(matList.EtchedGold.mat, 1),
                        ItemList.SubquantumInterferenceData.get(4),
                        ItemList.QuantumControlElement.get(1),
                        prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 4)),
                ItemList.NuclearScaleConfinementData.get(4));
    }
}
