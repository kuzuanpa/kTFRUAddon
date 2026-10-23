/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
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

/** Q4-02. Deterministic quark combinations used to discover and produce Etched Gold. */
public final class QuarkCoupling {
    private QuarkCoupling() { }

    public static void init() {
        recipeMaps.QuarkCoupling.addRecipeX(F, 262144, 3600,
                ST.array(ItemList.QuarkEvidenceUp.get(4),
                        ItemList.QuarkEvidenceDown.get(4),
                        ItemList.QuarkEvidenceStrange.get(4),
                        prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 4)),
                ItemList.LightQuarkCouplingSample.get(1));

        recipeMaps.QuarkCoupling.addRecipeX(F, 524288, 4800,
                ST.array(ItemList.QuarkEvidenceCharm.get(4),
                        ItemList.QuarkEvidenceBottom.get(4),
                        ItemList.QuarkEvidenceTop.get(4),
                        prefixList.AbsolutelyPureDust.mat(MT.Nq_522, 4)),
                ItemList.HeavyQuarkCouplingSample.get(1));

        recipeMaps.QuarkCoupling.addRecipeX(F, 4194304, 9600,
                ST.array(ItemList.LightQuarkCouplingSample.get(1),
                        ItemList.HeavyQuarkCouplingSample.get(1),
                        ItemList.QuarkEvidenceUp.get(1),
                        ItemList.QuarkEvidenceDown.get(1),
                        ItemList.QuarkEvidenceStrange.get(1),
                        ItemList.QuarkEvidenceCharm.get(1),
                        ItemList.QuarkEvidenceBottom.get(1),
                        ItemList.QuarkEvidenceTop.get(1),
                        OP.plate.mat(matList.QuantumSilver.mat, 1),
                        OP.plate.mat(matList.MirrorGold.mat, 1),
                        prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 8),
                        OP.dustTiny.mat(MT.Nq_522, 4)),
                OP.ingot.mat(matList.EtchedGold.mat, 1));
    }
}
