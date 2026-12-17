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
import net.minecraft.item.ItemStack;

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

        // GT has no ordinary dust for hydrogen or helium. Use the frozen gas products.
        registerQuarkEvidence(prefixList.CommercialPureDust.mat(MT.H, 8), ItemList.QuarkEvidenceUp);
        registerQuarkEvidence(prefixList.CommercialPureDust.mat(MT.He, 8), ItemList.QuarkEvidenceDown);
        registerQuarkEvidence(OP.dust.mat(MT.Li, 8), ItemList.QuarkEvidenceStrange);
        registerQuarkEvidence(OP.dust.mat(MT.Be, 8), ItemList.QuarkEvidenceCharm);
        registerQuarkEvidence(OP.dust.mat(MT.B, 8), ItemList.QuarkEvidenceBottom);
        registerQuarkEvidence(OP.dust.mat(MT.C, 8), ItemList.QuarkEvidenceTop);

        registerEtchedGoldProperties();
    }

    /** Each destructive test advances one specimen and produces its own research record. */
    private static void registerEtchedGoldProperties() {
        recipeMaps.SubquantumInterferometry.addRecipeX(F, 8192, 1200,
                ST.array(OP.ingot.mat(matList.EtchedGold.mat, 1),
                        ItemList.QuantumControlElement.get(1),
                        OP.foil.mat(matList.MirrorGold.mat, 4),
                        prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 4)),
                ItemList.EtchedGoldMarkedSample.get(1));

        recipeMaps.SubquantumInterferometry.addRecipeX(F, 4096, 2400,
                ST.array(ItemList.EtchedGoldMarkedSample.get(1),
                        ItemList.QuantumControlElement.get(1),
                        prefixList.AbsolutelyPureDust.mat(MT.Nq_522, 4)),
                ItemList.EtchedGoldRetentionSample.get(1),
                ItemList.EtchedGoldRetentionData.get(1));

        recipeMaps.SubquantumInterferometry.addRecipeX(F, 8192, 3600,
                ST.array(ItemList.EtchedGoldRetentionSample.get(1),
                        ItemList.QuantumControlElement.get(1),
                        OP.foil.mat(matList.QuantumSilver.mat, 4),
                        prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 4)),
                ItemList.EtchedGoldAddressedSample.get(1),
                ItemList.EtchedGoldAddressingData.get(1));

        recipeMaps.SubquantumInterferometry.addRecipeX(F, 8192, 3600,
                ST.array(ItemList.EtchedGoldAddressedSample.get(1),
                        ItemList.QuantumControlElement.get(1),
                        OP.foil.mat(matList.MirrorGold.mat, 4),
                        prefixList.AbsolutelyPureDust.mat(MT.Nq_522, 4)),
                ItemList.EtchedGoldVerifiedSample.get(1),
                ItemList.EtchedGoldIsolationData.get(1));
    }

    private static void registerQuarkEvidence(ItemStack aCalibrationDust, ItemList aEvidence) {
        // GT drops null inputs, which would let this recipe match every other calibration.
        if (!ST.valid(aCalibrationDust)) throw new IllegalStateException("Missing calibration dust for " + aEvidence);
        recipeMaps.SubquantumInterferometry.addRecipeX(F, 8192, 2400,
                ST.array(ItemList.SubquantumInterferenceData.get(1),
                        ItemList.QuantumControlElement.get(1),
                        prefixList.AbsolutelyPureDust.mat(matList.Ij.mat, 4),
                        aCalibrationDust),
                aEvidence.get(8));
    }
}
