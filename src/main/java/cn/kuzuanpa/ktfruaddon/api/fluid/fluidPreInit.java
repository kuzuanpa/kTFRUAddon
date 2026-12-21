/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.

 * kTFRUAddon is Open Source and distributed under the
 * AGPLv3 License: https://www.gnu.org/licenses/agpl-3.0.txt
 *
 */


package cn.kuzuanpa.ktfruaddon.api.fluid;

import cn.kuzuanpa.ktfruaddon.api.material.matList;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import gregapi.data.CS;
import gregapi.data.MT;

public class fluidPreInit {



    public static void init(FMLPreInitializationEvent e){
        final int PlASMA=3;
        final int GAS=2;
        final int LIQUID=1;
        flList.AcidPickledBauxide.register("acidpickledbauxide", "Acid Pickled Bauxide",null,LIQUID);
        flList.SodiumAluminate.register("sodiumaluminate","Sodium Aluminate",null,LIQUID);
        flList.PotassiumAluminate.register("potassiumaluminate","Potassium Aluminate", null,LIQUID);
        flList.SodiumCarbonate.register("sodiumcarbonate","Sodium Carbonate",null,LIQUID);
        flList.PotassiumCarbonate.register("potassiumcarbonate","Potassium Carbonate",null,LIQUID);
        flList.SodiumHeterotungstate.register("sodiumheterotungstate","Sodium Heterotungstate",null,LIQUID);
        flList.AmmoniumTungstate.register("ammoniumtungstate","Ammonium Tungstate",null,LIQUID);

        //甲醛
        flList.Formaldehyde.register("formaldehyde","Formaldehyde",matList.Formaldehyde.mat,GAS,1000,277,8);
        //乙醛
        flList.Acetaldehyde.register("acetaldehyde","Acetaldehyde",matList.Acetaldehyde.mat,GAS,1000,277,-216);
        //丙醛
        flList.Propionaldehyde.register("propionaldehyde","Propionaldehyde",matList.Propionaldehyde.mat, GAS,1000,277,-195);
        //丙酮
        flList.Acetone.register("acetone","Acetone", matList.Acetone.mat,LIQUID,1000,277,1120);
        //乙炔
        flList.Acetylene.register("acetylene","Acetylene",matList.Acetylene.mat, GAS,1000,277,-90);
        //甲醇
        flList.Methanol.register("methanol","Methanol",matList.Methanol.get(), LIQUID,1000,277,790);
        flList.Fluorobenzene.register("fluorobenzene","Fluorobenzene",matList.Fluorobenzene.get(), LIQUID,1000,277,1024);
        flList.Fluorotoluene.register("fluorotoluene","4-Fluorotoluene",matList.Fluorotoluene.get(), LIQUID,1000,277,1004);
        flList.FluorobenzoylChloride.register("fluorobenzoylchloride","4-Fluorobenzoyl Chloride",matList.FluorobenzoylChloride.get(), LIQUID,1000,277,1329);
        //乙醇: FL.BioEthanol
        //丙醇
        flList.Propanol.register("propanol","Propanol",matList.Propanol.get(), LIQUID,1000,277,894);
        //丙二醇
        flList.Propanediol.register("propanediol","Propanediol",matList.Propanediol.get(), LIQUID,1000,277,1036);
        //乙烷
        flList.Ethane.register("ethane","Ethane",matList.Ethane.get(), GAS,1000,277,1036);
        //二甲醚
        flList.Methoxymethane.register("methoxymethane","Methoxymethane",null, LIQUID);

        //次氯酸
        flList.HypochlorousAcid.register("hypochlorousAcid","Hypochlorous Acid",matList.HypochlorousAcid.get(), LIQUID);
        //氯酸
        flList.ChloricAcid.register("chloricAcid","Chloric Acid",matList.ChloricAcid.get(), LIQUID);
        //高氯酸
        flList.PerchloricAcid.register("perchloricAcid","Perchloric Acid",matList.PerchloricAcid.get(),LIQUID);
        //光气
        flList.Phosgene.register("phosgene","Phosgene",matList.Phosgene.get(), GAS,1000,277,-76);
        //苯
        flList.Benzene.register("benzene","Benzene",matList.Benzene.mat, LIQUID);
        //甲苯
        flList.Toluene.register("toluene","Toluene",matList.Toluene.mat, LIQUID);
        //苯酚
        flList.Phenol.register("phenol","Phenol",null, LIQUID);

        //一氯甲烷
        flList.Chloromethane.register("chloromethane","Chloromethane",matList.Chloromethane.get(), GAS);
        //二氯甲烷
        flList.Dichloromethane.register("dichloromethane","Dichloromethane",matList.Dichloromethane.get(), LIQUID,1000,277,1325);
        //三氯甲烷/氯仿
        flList.Chloroform.register("chloroform","Chloroform",matList.Chloroform.get(), LIQUID);
        //氯丙烯
        flList.AllylChloride.register("allylchloride","AllylChloride",matList.AllylChloride.get(), LIQUID);
        //二氯丙醇
        flList.DichloroPropanol.register("dichloropropanol","DichloroPropanol",matList.DichloroPropanol.get(), LIQUID);
        //丙烯醇
        flList.AllylAlcohol.register("allylalcohol","allylalcohol",null, LIQUID);
        //乙酸烯丙酯
        flList.AllylAcetate.register("allylacetate","AllylAcetate",null, LIQUID);
        //环氧氯丙烷
        flList.Epichlorohydrin.register("epichlorohydrin","Epichlorohydrin",matList.Epichlorohydrin.get(), LIQUID);
        //甲基丙烯酸
        flList.MethacrylicAcid.register("methacrylicacid","MethacrylicAcid",null, LIQUID);
        //冰醋酸
        flList.GlacialAceticAcid.register("glacialaceticacid","GlacialAceticAcid",null, LIQUID);
        //硅橡胶液
        flList.SiliconeRubber.registerMolten("siliconerubber","SiliconeRubber",matList.SiliconeRubber.get(), LIQUID);
        //甲基氯化镁
        flList.MethylmagnesiumChloride.register("MethylmagnesiumChloride","MethylmagnesiumChloride",matList.MethylmagnesiumChloride.get(), LIQUID);
        //一甲三氯硅烷
        flList.Methyltrichlorosilane.register("Methyltrichlorosilane","Methyltrichlorosilane",matList.Methyltrichlorosilane.get(), LIQUID);
        //二甲二氯硅烷
        flList.Dichlorodimethylsilane.register("Dichlorodimethylsilane","Dichlorodimethylsilane",matList.Dichlorodimethylsilane.get(), LIQUID);
        //二氯乙烷
        flList.DichloroEthane.register("DichloroEthane","DichloroEthane",matList.DichloroEthane.get(), LIQUID);
        //二氯丙烷
        flList.DichloroPropane.register("DichloroPropane","DichloroPropane",matList.DichloroPropane.get(), LIQUID);
        //氯乙烯
        flList.VinylChloride.register("VinylChloride","VinylChloride",matList.VinylChloride.get(), GAS);
        //乙苯
        flList.Ethylbenzene.register("Ethylbenzene","Ethylbenzene",matList.Ethylbenzene.get(), LIQUID);
        //一氯乙苯
        flList.ChloroPhenylethane.register("ChloroPhenylethane","ChloroPhenylethane",matList.ChloroPhenylethane.get(), LIQUID);
        //乙烯苯
        flList.Styrene.register("Styrene","Styrene",matList.Styrene.get(), LIQUID);
        //丁苯橡胶液
        flList.SBR.registerMolten("SBR","SBR",matList.SBR.get(), LIQUID);
        //异戊二烯
        flList.Isoprene.register("Isoprene","Isoprene",matList.Isoprene.get(), LIQUID);
        //氯乙醇
        flList.Chloroethanol.register("Chloroethanol","Chloroethanol",matList.Chloroethanol.get(), LIQUID);
        //乙二醇
        flList.EthyleneGlycol.register("EthyleneGlycol","EthyleneGlycol",matList.EthyleneGlycol.get(), LIQUID);
        //六氟丙烯
        flList.HexaFluoroPropylene.register("HPF","HPF",matList.HPF.get(), GAS);
        //四氟磺内酯
        flList.TFES.register("TFES","TFES",matList.TFES.get(), LIQUID);
        //全氟环氧丙烷
        flList.HFPO.register("HFPO","HFPO",matList.HFPO.get(), GAS);
        //全氟磺酸单体前体
        flList.PrecursorPSVE.register("PrecursorPSVE","PrecursorPSVE",matList.PrecursorPSVE.get(), LIQUID);
        //全氟磺酸单体
        flList.PSVE.register("PSVE","PSVE",matList.PSVE.get(), LIQUID);
        //八氟环丁烷
        flList.Perfluorocyclobutane.register("perfluorocyclobutane","perfluorocyclobutane",matList.Perfluorocyclobutane.get(), GAS);
        //乙酸乙烯酯
        flList.VinylAcetate.register("VinylAcetate","VinylAcetate",matList.VinylAcetate.get(), LIQUID);
        //丁二烯
        flList.Butadiene.register("Butadiene","Butadiene",matList.Butadiene.get(), GAS);
        //四氟乙烯
        flList.Tetrafluoroethylene.register("tetrafluoroethylene","Tetrafluoroethylene",null,GAS);
        //四氯化硅
        flList.Tetrachorosilane.register("Tetrachorosilane","Tetrachorosilane",matList.Tetrachorosilane.get(), LIQUID);
        //氢溴酸
        flList.HydrobromicAcid.register("HydrobromicAcid","HydrobromicAcid",matList.HydrobromicAcid.get(), GAS);

        flList.AqueousOilExtraHeavy.register("aqueousoilextraheavy","Aqueous Very Heavy Oil",null,LIQUID,1000,277,700,1000);
        flList.AqueousOilHeavy.register("aqueousoilheavy","Aqueous Heavy Oil",null,LIQUID,1000,277,600,1000);
        flList.AqueousOilMedium.register("aqueousoilmedium","Aqueous Medium Oil",null,LIQUID,1000,277,500,1000);
        flList.AqueousOilNormal.register("aqueousoilnormal","Aqueous Oil",null,LIQUID,1000,277,500,1000);
        flList.AqueousOilLight.register("aqueousoillight","Aqueous Light Oil",null,LIQUID,1000,277,400,1000);

        flList.DesaltOilExtraHeavy.register("desaltoilextraheavy","Desalinized Very Heavy Oil",null,LIQUID,1000,277,900,1000);
        flList.DesaltOilHeavy.register("desaltoilheavy","Desalinized Heavy Oil",null,LIQUID,1000,277,800,1000);
        flList.DesaltOilMedium.register("desaltoilmedium","Desalinized Medium Oil",null,LIQUID,1000,277,700,1000);
        flList.DesaltOilNormal.register("desaltoilnormal","Desalinized Oil",null,LIQUID,1000,277,700,1000);
        flList.DesaltOilLight.register("desaltoillight","Desalinized Light Oil",null,LIQUID,1000,277,600,1000);

        flList.OilDesulfurizationer.register("oildesulphurizationer","Oil Desulphurizationer",null,LIQUID);
        flList.SulfuredOilDesulfurizationer.register("sulfuredoildesulphurizationer","Sulfured Oil Desulphurizationer",null,LIQUID);
        flList.OilGas.register("oilgas","Oil Gas",null,GAS,1000,277,100,16);
        flList.CrackedOilGas.register("crackedoilgas","Cracked Oil Gas",null,GAS,1000,277,100,16);

        flList.CarbonMonoxide.register("carbonmonoxide", "carbon Monixide",null,GAS,1000,277,100);
        //初底油
        flList.InitalBottomOil.register("initalbottomoil","Inital Bottom Oil",null, LIQUID,1000,277,500);
        //石脑油
        flList.Naphtha.register("naphtha","Naphtha",null,LIQUID);
        //丙二醇甲醚
        flList.MethoxyPropanol.register("MethoxyPropanol","MethoxyPropanol",matList.MethoxyPropanol.get(), LIQUID);
        //丙二醇甲醚醋酸酯
        flList.PGMEA.register("PGMEA","PGMEA",matList.PGMEA.get(), LIQUID);
        //重氮系光刻胶
        flList.DNQPhotoresist.register("DNQPhotoresist","DNQPhotoresist",matList.DNQPhotoresist.get(), LIQUID,1000,213);
        //环己酮
        flList.Cyclohexanone.register("Cyclohexanone","Cyclohexanone",matList.Cyclohexanone.get(), LIQUID);
        //PMMA系光刻胶
        flList.PMMAPhotoresist.register("PMMAPhotoresist","PMMAPhotoresist",matList.PMMAPhotoresist.get(), LIQUID,1000,228);


        //木煤气
        flList.WoodTar.register("woodtar","Wood Tar",null,LIQUID,1000,277,300,160);
        //煤焦油
        flList.CoalTar.register("coaltar","Coal Tar",null,LIQUID,1000,277,600,120);

        flList.CleanedOilExtraHeavy.register("cleanoilextraheavy","Cleaned Very Heavy Oil",null,LIQUID,1000,277,900,1000);
        flList.CleanedOilHeavy.register("cleanoilheavy","Cleaned Heavy Oil",null,LIQUID,1000,277,800,1000);
        flList.CleanedOilMedium.register("cleanoilmedium","Cleaned Medium Oil",null,LIQUID,1000,277,700,1000);
        flList.CleanedOilNormal.register("cleanoilnormal","Cleaned Oil",null,LIQUID,1000,277,700,1000);
        flList.CleanedOilLight.register("cleanoillight","Cleaned Light Oil",null,LIQUID,1000,277,600,1000);

        flList.BlendedFuel1.register("blendedfuel1","Blended Fuel 1",null, LIQUID);
        flList.BlendedFuel2.register("blendedfuel2","Blended Fuel 2",null, LIQUID);
        flList.BlendedFuel3.register("blendedfuel3","Blended Fuel 3",null, LIQUID);
        flList.BlendedFuel4.register("blendedfuel4","Blended Fuel 4",null, LIQUID);
        flList.BlendedFuel5.register("blendedfuel5","Blended Fuel 5",null, LIQUID);
        flList.BioFuel1.register("biofuel1","Bio Fuel 1",null, LIQUID);
        flList.BioFuel2.register("biofuel2","Bio Fuel 2",null, LIQUID);
        flList.EtchingSolution.register("etchingsolution","Etching Solution",null, LIQUID);
        flList.NegativeColloid.register("negativecolloid","Negative Colloid",null, LIQUID);
        flList.PositiveColloid.register("positivecolloid","Positive Colloid",null, LIQUID);

        //双酚钠盐溶液
        flList.SolutionBPASodium.register("solutionbpasodium","BPA & Sodium Solution",null,LIQUID);
        //氧化钇锆
        flList.YttriumZirconiumOxide.register("yttriumzirconiumoxide","Yttrium-Zirconium Oxide",null,LIQUID,1000,2700);


        flList.MoltenTeflon.registerMolten("teflon","Teflon",MT.Teflon);
        flList.MoltenBakelite.registerMolten("bakelite","Bakelite",MT.Bakelite);
        flList.MoltenNaK.registerMolten("potassiumsodium","Potassium Sodium",matList.PotassiumSodium.mat);
        flList.HotMoltenNaK.registerMolten("potassiumsodiumhot","Hot Potassium Sodium",matList.PotassiumSodium.mat,800); CS.FluidsGT.POWER_CONDUCTING.add(flList.HotMoltenNaK.name);
        flList.MoltenPolycarbonate.registerMolten("polycarbonate","Polycarbonate",MT.Polycarbonate);
        flList.MoltenFluorine.registerMolten("fluorine","Fluorine",MT.F);
        flList.MoltenChlorine.registerMolten("chlorine","Chlorine",MT.Cl);
        flList.MoltenIodine.registerMolten("iodine","Iodine",MT.I);
        flList.MolybdenumOxide.registerMolten("molybdenumoxide","MolybdenumOxide",matList.MolybdenumOxide.get());

        //磷酸三丁酯
        flList.TributylPhosphate.register("tributylphosphate","TributylPhosphate",matList.TributylPhosphate.get(), LIQUID);
        //丁醇
        flList.Butanol.register("butanol","Butanol",matList.Butanol.get(), LIQUID);
        //碳酸铀酰络合离子溶液
        flList.UranylCarbonateSolution.register("uranylcarbonatesolution","UranylCarbonateSolution",matList.UranylCarbonateSolution.get(), LIQUID);
        //甲基叔胺
        flList.MethylTertiaryAmine.register("methyltertiaryamine","MethylTertiaryAmine",matList.MethylTertiaryAmine.get(), LIQUID);
        //油酸乙酯
        flList.EthylOleate.register("ethyloleate","EthylOleate",matList.EthylOleate.get(), LIQUID);
        //铀萃取剂
        flList.UraniumExtractant.register("uraniumextractant","Uranium Extractant",null, LIQUID);
        //用过的铀萃取剂
        flList.UsedUraniumExtractant.register("useduraniumextractant","Used Uranium Extractant",null, LIQUID);
        //萃取的铀
        flList.ExtractedUranium.register("extracteduranium","Extracted Uranium",null, LIQUID);
        flList.ExtractedUranium2.register("ExtractedUranium2","Extracted Uranium 2",null, LIQUID);
        //硅烷
        flList.Silane.register("silane","Silane",matList.Silane.get(), GAS);
        //四氟化硅
        flList.SiliconTetrafluoride.register("silicontetrafluoride","Silicon Tetrafluoride",matList.SiliconTetrafluoride.get(), GAS);
        //硫酸钡
        flList.BariumSulfate.register("bariumsulfate","Barium Sulfate",MT.OREMATS.Barite, LIQUID);
        //醋酸钡
        flList.BariumAcetate.register("bariumacetate","Barium Acetate",matList.BariumAcetate.get(), LIQUID);
        //乙烯酮
        flList.Ketene.register("ketene","Ketene",matList.Ketene.get(), LIQUID);
        //双乙烯酮
        flList.Diketene.register("diketene","Diketene",null, LIQUID);
        //含杂酰化钛
        flList.ImpureTitaniumAcylate.register("ImpureTitaniumAcylate","ImpureTitaniumAcylate",null, LIQUID);
        //粗制酰化钛
        flList.CrudeTitaniumAcylate.register("CrudeTitaniumAcylate","CrudeTitaniumAcylate",null, LIQUID);
        //净化酰化钛
        flList.PurifyTitaniumAcylate.register("PurifyTitaniumAcylate","PurifyTitaniumAcylate",null, LIQUID);
        // 酰化钛
        flList.TitaniumAcylate.register("TitaniumAcylate","TitaniumAcylate",matList.TitaniumAcylate.mat, LIQUID);
        //三甲胺
        flList.Trimethylamine.register("Trimethylamine","Trimethylamine",matList.Trimethylamine.get(), LIQUID);
        //二甲胺
        flList.Dimethylamine.register("Dimethylamine","Dimethylamine",matList.Dimethylamine.get(), LIQUID);
        //对氯甲基苯乙烯
        flList.VinylbenzylChloride.register("VinylbenzylChloride","VinylbenzylChloride",matList.VinylbenzylChloride.get(), LIQUID);
        //一氯乙酸乙酯
        flList.EthylChloroacetate.register("EthylChloroacetate","EthylChloroacetate",matList.EthylChloroacetate.get(), LIQUID);
        //二正己基硫醚
        flList.DinhexylSulfide.register("DinhexylSulfide","DinhexylSulfide",matList.DinhexylSulfide.get(), LIQUID);
        //二甲基乙酰胺
        flList.Dimethylglycine.register("Dimethylglycine","Dimethylglycine",matList.Dimethylglycine.get(), LIQUID);
        //正己烷
        flList.Hexane.register("Hexane","Hexane",matList.Hexane.get(), LIQUID);
        //铂族泥粗处理液
        flList.RoughPlatinumGroupSolution.register("RoughPlatinumGroupSolution","Rough Processed Platinum Group Solution",null, LIQUID);
        //硫浸铂族泥处理液
        flList.SulphurPlatinumGroupSolution.register("SulphurPlatinumGroupSolution","Sulphur Processed Platinum Group Solution",null, LIQUID);
        //萃取铂族处理液上液
        flList.ExtractedPlatinumGroupSolutionUp.register("ExtractedPlatinumGroupSolutionUp","Extracted Platinum Group Solution Up",null, LIQUID);
        //盐酸化铂族处理液上液
        flList.AcidPlatinumGroupSolutionUp.register("AcidPlatinumGroupSolutionUp","Acid Platinum Group Solution Up",null, LIQUID);
        //二正己基硫醚化铂族处理液
        flList.DinhexylSulfidePlatinumGroupSolution.register("DinhexylSulfidePlatinumGroupSolution","Dinhexyl Sulfide Platinum Group Solution",null, LIQUID);
        //萃取铂族处理液下液
        flList.ExtractedPlatinumGroupSolutionDown.register("ExtractedPlatinumGroupSolutionDown","Extracted Platinum Group Solution Down",null, LIQUID);
        //蒸馏铂族处理下液
        flList.DistilledPlatinumGroupSolutionDown.register("DistilledPlatinumGroupSolutionDown","Distilled Platinum Group Solution Up",null, LIQUID);
        //硝酸-三甲胺化铂族处理液上液
        flList.NitricPlatinumGroupSolutionUp.register("NitricPlatinumGroupSolutionUp","Nitric Platinum Group Solution Up",null, LIQUID);
        //硝酸-三甲胺化铂族处理液上液余液
        flList.DeprecatedNitricPlatinumGroupSolutionUp.register("DeprecatedNitricPlatinumGroupSolutionUp","Deprecated Nitric Platinum Group Solution Up",null, LIQUID);
        //硝酸-三甲胺化铂族处理液下液
        flList.NitricPlatinumGroupSolutionDown.register("NitricPlatinumGroupSolutionDown","Nitric Platinum Group Solution Down",null, LIQUID);
        //电解硝酸-三甲胺化铂族处理液
        flList.ElectrolyzedNitricPlatinumGroupSolution.register("ElectrolyzedNitricPlatinumGroupSolution","Electrolyzed Nitric Platinum Group Solution",null, LIQUID);
        //铱铂族处理液
        flList.IridiumPlatinumGroupSolution.register("IridiumPlatinumGroupSolution","Iridium Platinum Group Solution",null, LIQUID);
        //一甲胺
        flList.Methylamine.register("Methylamine" ,"Methylamine" , matList.Methylamine.mat, LIQUID);

        flList.RecycledFuel0.register("RecycledFuel0","#0 Recycled Fuel",null, LIQUID);
        flList.RecycledFuel1.register("RecycledFuel1","#1 Recycled Fuel",null, LIQUID);
        flList.RecycledFuel2.register("RecycledFuel2","#2 Recycled Fuel",null, LIQUID);
        flList.RecycledFuel3.register("RecycledFuel3","#3 Recycled Fuel",null, LIQUID);
        flList.RecycledFuel4.register("RecycledFuel4","#4 Recycled Fuel",null, LIQUID);

        flList.HighCarbonExhaust.register("highcarbonexhaust","High-Carbon Mixed Exhaust",null, GAS, 1000, 1200);
        flList.HighWaterExhaust.register("highwaterexhaust","High-Water Mixed Exhaust",null, GAS, 1000, 1200);
        flList.NitrogenHighCarbonExhaust.register("nitrogenhighcarbonexhaust","Nitrogen-Rich High-Carbon Mixed Exhaust",null, GAS, 1000, 1200);
        flList.NitrogenHighWaterExhaust.register("nitrogenhighwaterexhaust","Nitrogen-Rich High-Water Mixed Exhaust",null, GAS, 1000, 1200);

        flList.CrackedNaphthaLow.register("CrackedNaphthaLow","Cracked Naphtha (Low Temperature)",null, LIQUID);
        flList.CrackedNaphthaMedium.register("CrackedNaphthaMedium","Cracked Naphtha (Medium Temperature)",null, LIQUID);
        flList.CrackedNaphthaHigh.register("CrackedNaphthaHigh","Cracked Naphtha (High Temperature)",null, LIQUID);
        flList.CrackedPetrolLow.register("CrackedPetrolLow","Cracked Petrol (Low Temperature)",null, LIQUID);
        flList.CrackedPetrolMedium.register("CrackedPetrolMedium","Cracked Petrol (Medium Temperature)",null, LIQUID);
        flList.CrackedPetrolHigh.register("CrackedPetrolHigh","Cracked Petrol (High Temperature)",null, LIQUID);

        flList.Bittern.register("Bittern","Bittern",null,LIQUID);
        flList.Brine.register("Brine","Brine",null,LIQUID);
        flList.BrineMgFree.register("BrineMgFree","Magnesium Free Brine",null,LIQUID);
        flList.BrineBrRich.register("BrineBrRich","Bromine Rich Brine",null,LIQUID);
        flList.BrineWaste.register("BrineWaste","Waste Brine",null,LIQUID);

        flList.Butynediol.register("Butynediol","Butynediol", null, LIQUID);
        flList.Butanediol.register("Butanediol","Butanediol", null, LIQUID);
        flList.Butyrolactone.register("Butyrolactone" ,"Butyrolactone" , null, LIQUID);
        flList.Methylpyrrolidone.register("Methylpyrrolidone" ,"Methylpyrrolidone" , null, LIQUID);
        flList.Graphite_Methylpyrrolidone.register("Graphite_Methylpyrrolidone","Graphite_Methylpyrrolidone", null, LIQUID);
    }
}
