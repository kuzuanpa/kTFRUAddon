/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 */
package cn.kuzuanpa.ktfruaddon.recipe.recipe;

import cn.kuzuanpa.ktfruaddon.api.material.matList;
import cn.kuzuanpa.ktfruaddon.api.recipe.recipeMaps;
import gregapi.data.MT;

/**
 * Q3-R02. Targets are deliberately curated: every target can be assembled
 * from the C/H/O/N/S/Cl/F/Si feedstock handled by this machine.
 */
public final class QuantumOrganic {
    private QuantumOrganic() { }

    public static void init() {
        recipeMaps.QuantumMoleculeOperator.addTarget(MT.Plastic, 1, null);
        recipeMaps.QuantumMoleculeOperator.addTarget(MT.Rubber, 1, null);
        recipeMaps.QuantumMoleculeOperator.addTarget(MT.Polycarbonate, 1, null);
        recipeMaps.QuantumMoleculeOperator.addTarget(matList.SBR.mat, 1, null);
        recipeMaps.QuantumMoleculeOperator.addTarget(matList.PolyVinylAcetate.mat, 1, null);
        recipeMaps.QuantumMoleculeOperator.addTarget(MT.PVC, 1, MT.Cl);

        recipeMaps.QuantumMoleculeOperator.addTarget(matList.PolymethylMethacrylate.mat, 2, null);
        recipeMaps.QuantumMoleculeOperator.addTarget(matList.PEEK.mat, 2, null);
        recipeMaps.QuantumMoleculeOperator.addTarget(matList.EpoxyResin.mat, 2, MT.Cl);
        recipeMaps.QuantumMoleculeOperator.addTarget(matList.SiliconeRubber.mat, 2, MT.Si);
        recipeMaps.QuantumMoleculeOperator.addTarget(MT.Teflon, 2, MT.F);

        recipeMaps.QuantumMoleculeOperator.addTarget(matList.PMMAPhotoresist.mat, 3, null);
        recipeMaps.QuantumMoleculeOperator.addTarget(matList.DNQPhotoresist.mat, 3, null);
        recipeMaps.QuantumMoleculeOperator.addTarget(matList.PFSA.mat, 3, MT.F);
    }
}
