/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * kTFRUAddon is Open Source and distributed under the
 * AGPLv3 License: https://www.gnu.org/licenses/agpl-3.0.txt
 */

package cn.kuzuanpa.ktfruaddon.recipe.recipe;

import cn.kuzuanpa.ktfruaddon.api.item.ItemList;
import cn.kuzuanpa.ktfruaddon.api.material.matList;
import cn.kuzuanpa.ktfruaddon.api.material.prefix.prefixList;
import cn.kuzuanpa.ktfruaddon.api.recipe.recipeMaps;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import gregapi.data.MT;
import gregapi.data.OP;
import gregapi.util.ST;

import static gregapi.data.CS.F;

/** Q4-01. Produces records for the dedicated subquantum structure research task. */
public final class SubquantumStructure {
    private SubquantumStructure() { }

    public static void init() {
        recipeMaps.SubquantumInterferometry.addRecipeX(F, 4096, 2400,
                ST.array(OP.plate.mat(matList.QuantumSilver.mat, 4),
                        OP.foil.mat(matList.MirrorGold.mat, 8),
                        prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 8),
                        prefixList.AbsolutelyPureDust.mat(MT.Nq_522, 8)),
                ItemList.SubquantumInterferenceData.get(8));

        recipeMaps.SubquantumInterferometry.addRecipeX(F, 8192, 3600,
                ST.array(ItemList.QuantumControlElement.get(1),
                        GTTileEntityRegistry.ktfruaddon.getItem(31114, 4),
                        prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 8),
                        prefixList.AbsolutelyPureDust.mat(MT.Nq_522, 8)),
                ItemList.SubquantumInterferenceData.get(16));

        registerQuarkEvidence(MT.H, ItemList.QuarkEvidenceUp);
        registerQuarkEvidence(MT.He, ItemList.QuarkEvidenceDown);
        registerQuarkEvidence(MT.Li, ItemList.QuarkEvidenceStrange);
        registerQuarkEvidence(MT.Be, ItemList.QuarkEvidenceCharm);
        registerQuarkEvidence(MT.B, ItemList.QuarkEvidenceBottom);
        registerQuarkEvidence(MT.C, ItemList.QuarkEvidenceTop);
    }

    private static void registerQuarkEvidence(gregapi.oredict.OreDictMaterial aCalibrationMaterial,
                                               ItemList aEvidence) {
        recipeMaps.SubquantumInterferometry.addRecipeX(F, 8192, 2400,
                ST.array(ItemList.SubquantumInterferenceData.get(1),
                        ItemList.QuantumControlElement.get(1),
                        prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 4),
                        OP.dust.mat(aCalibrationMaterial, 8)),
                aEvidence.get(8));
    }
}
