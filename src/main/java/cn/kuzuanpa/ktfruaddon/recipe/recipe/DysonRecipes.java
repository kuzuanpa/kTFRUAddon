package cn.kuzuanpa.ktfruaddon.recipe.recipe;

import cn.kuzuanpa.ktfruaddon.api.item.ItemList;
import cn.kuzuanpa.ktfruaddon.api.recipe.recipeMaps;
import cn.kuzuanpa.ktfruaddon.api.tile.GTTileEntityRegistry;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonResearch;
import gregapi.data.FL;
import gregapi.data.IL;
import gregapi.data.MT;
import gregapi.data.OP;
import gregapi.oredict.OreDictMaterial;
import gregapi.util.ST;
import net.minecraft.item.ItemStack;

import static gregapi.data.CS.*;

public final class DysonRecipes {
    private DysonRecipes() {}

    public static void init() {
        machine(DysonResearch.MONITOR, MT.StainlessSteel, 600, IL.Sensor_EV.get(2), IL.Emitter_EV.get(2), IL.Circuit_Elite.get(2));
        machine(DysonResearch.PACKAGER, MT.StainlessSteel, 800, IL.Robot_Arm_EV.get(2), IL.Electric_Piston_EV.get(2), IL.Circuit_Elite.get(2));
        machine(DysonResearch.LAUNCHER, MT.Titanium, 1200, IL.Sensor_EV.get(2), IL.Emitter_EV.get(2),
                IL.Circuit_Elite.get(4), IL.Electric_Pump_EV.get(4), OP.plate.mat(MT.TungstenSteel, 8));
        machine(DysonResearch.RECEIVER, MT.Titanium, 1200, IL.Sensor_EV.get(4), IL.Emitter_EV.get(4),
                ItemList.DysonGuidance.get(2), OP.lens.mat(MT.Glass, 4), IL.Circuit_Elite.get(4));

        machine(DysonResearch.ASSEMBLER, MT.Titanium, 1400, IL.Robot_Arm_EV.get(4), IL.Sensor_EV.get(2),
                IL.Electric_Piston_EV.get(2), IL.Circuit_Elite.get(4));
        machine(DysonResearch.DOCK, MT.Titanium, 1000, IL.Emitter_EV.get(2), ItemList.DysonGuidance.get(4),
                IL.Circuit_Elite.get(2), OP.plate.mat(MT.TungstenSteel, 8));

        machine(DysonResearch.CONVERTER, MT.Titanium, 2400, IL.Emitter_EV.get(8), OP.lens.mat(MT.Glass, 16),
                OP.plateDouble.mat(MT.Cu, 16), IL.Circuit_Elite.get(8));
        machine(DysonResearch.LIGHT_PORT, MT.Titanium, 800, IL.Emitter_EV.get(2), IL.Sensor_EV.get(2), OP.lens.mat(MT.Glass, 8));
        recipeMaps.DysonPackaging.addRecipeX(F, 512, 400,
                ST.array(IL.Electric_Pump_EV.get(1), OP.plate.mat(MT.Titanium, 8), OP.foil.mat(MT.TungstenSteel, 8), ItemList.DysonGuidance.get(1)),
                FL.array(FL.make("rocketfuel", 4000)), ZL_FS, ItemList.DysonMaintenance.get(1));

        recipeMaps.DysonPackaging.addRecipeX(F, 512, 200,
                ST.array(OP.plate.mat(MT.Titanium, 4), OP.foil.mat(MT.TungstenSteel, 4), IL.Sensor_EV.get(1), IL.Emitter_EV.get(1)),
                ZL_FS, ZL_FS, ItemList.DysonProbe.get(1));
        recipeMaps.DysonPackaging.addRecipeX(F, 256, 100, ST.array(OP.plate.mat(MT.Titanium, 1)),
                FL.array(FL.make("rocketfuel", 4000)), ZL_FS, ItemList.DysonPropellant.get(4));
        recipeMaps.DysonPackaging.addRecipeX(F, 512, 160,
                ST.array(IL.Circuit_Elite.get(1), IL.Sensor_EV.get(1), OP.foil.mat(MT.Gold, 4)),
                ZL_FS, ZL_FS, ItemList.DysonGuidance.get(4));
        recipeMaps.DysonPackaging.addRecipeX(F, 512, 200,
                ST.array(OP.foil.mat(MT.Al, 32), OP.foil.mat(MT.TungstenSteel, 8), ItemList.DysonGuidance.get(1)),
                ZL_FS, ZL_FS, ItemList.DysonSails.get(1));
        recipeMaps.DysonPackaging.addRecipeX(F, 512, 240,
                ST.array(OP.plate.mat(MT.Titanium, 16), OP.stickLong.mat(MT.Titanium, 16), IL.Electric_Piston_EV.get(1)),
                ZL_FS, ZL_FS, ItemList.DysonStructureCrate.get(1));
        recipeMaps.DysonPackaging.addRecipeX(F, 512, 400,
                ST.array(IL.Robot_Arm_EV.get(2), IL.Circuit_Elite.get(2), OP.lens.mat(MT.Glass, 8), OP.plate.mat(MT.TungstenSteel, 16)),
                ZL_FS, ZL_FS, ItemList.DysonConstructionKit.get(1));
    }

    private static void machine(int id, OreDictMaterial material, int ticks, ItemStack... parts) {
        ItemStack[] input = new ItemStack[parts.length + 1];
        input[0] = OP.casingMachine.mat(material, 1);
        System.arraycopy(parts, 0, input, 1, parts.length);
        recipeMaps.ResearchAssembler.addRecipeX(F, 512, ticks, input,
                FL.array(MT.SolderingAlloy.liquid(U2, F)), ZL_FS, GTTileEntityRegistry.ktfruaddon.getItem(id));
    }
}
