/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.compat.draconic;

import cn.kuzuanpa.ktfruaddon.compat.draconic.ItemInfusionKey.Mode;
import com.brandon3055.draconicevolution.common.utills.FusionStats;
import gregapi.data.MT;
import gregapi.data.OP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import ru.nanolive.draconicplus.common.fusioncrafting.FusionRecipeAPI;
import ru.nanolive.draconicplus.common.fusioncrafting.IFusionRecipe;
import ru.nanolive.draconicplus.common.fusioncrafting.ITransactionalFusionRecipe;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static cn.kuzuanpa.ktfruaddon.api.item.ItemList.*;
import static cn.kuzuanpa.ktfruaddon.compat.draconic.DraconicIntegration.de;

/** Only reached after the pack integration has checked both optional mods. */
public final class EquipmentInfusions {
    static final String[] EQUIPMENT = {
            "draconicChest", "draconicHelm", "draconicLeggs", "draconicBoots", "draconicBow", "draconiumFluxCapacitor",
            "draconicSword", "draconicPickaxe", "draconicShovel", "draconicAxe", "draconicHoe", "draconicDistructionStaff"
    };

    private EquipmentInfusions() {}

    static void checkApi() {
        if (FusionStats.apiVersion() != 2 || ITransactionalFusionRecipe.apiVersion() != 1)
            throw new IllegalStateException("Equipment infusion requires DE-TFRU 1.0.8 (API 2) and DraconicMinus-TFRU 1.5 (API 1)");
    }

    public static void register() {
        if (FusionRecipeAPI.registry == null) throw new IllegalStateException("DM fusion registry is not initialized");
        ItemStack infinity = OP.ingot.mat(MT.Infinity, 1);
        if (infinity == null || infinity.getItem() == null || infinity.getItemDamage() != 8801
                || !"gregtech:gt.meta.ingot".equals(Item.itemRegistry.getNameForObject(infinity.getItem())))
            throw new IllegalStateException("Infinite equipment infusion requires 30125 output gregtech:gt.meta.ingot:8801");

        List<EquipmentInfusionRecipe> recipes = new ArrayList<>();
        for (String id : EQUIPMENT) {
            ItemStack center = de(id, 1, id.equals("draconiumFluxCapacitor") ? 1 : 0);
            int before = recipes.size();
            for (Mode mode : Mode.values()) {
                if (!FusionStats.attributes(center).contains(mode.attribute)) continue;
                addStages(recipes, center, mode, InfusionKey.getWithMeta(1, mode.meta),
                        de("awakenedCore", 1, 0), de("draconicIngot", 1, 0), de("draconiumIngot", 1, 0),
                        ChaosContact.get(1), ZeroPointLattice.get(1), infinity,
                        (mode.packing ? PackingModule : ExchangeModule).get(1), de("draconiumEnergyCore", 1, 1));
            }
            if (recipes.size() - before != (id.equals("draconicDistructionStaff") ? 12 : 6))
                throw new IllegalStateException("Incomplete DE infusion support for " + center);
        }
        registerOnce(recipes);
    }

    static void addStages(List<EquipmentInfusionRecipe> recipes, ItemStack center, Mode mode, ItemStack key,
                          ItemStack core, ItemStack awakened, ItemStack ingot, ItemStack contact, ItemStack lattice,
                          ItemStack infinity, ItemStack module, ItemStack energyCore) {
        recipes.add(new EquipmentInfusionRecipe(center, mode, 1, 2, 25_600_000L,
                key, core, awakened, awakened, ingot, ingot));
        recipes.add(new EquipmentInfusionRecipe(center, mode, 2, 3, 102_400_000L,
                key, contact, core, awakened, awakened, lattice, ingot, ingot));
        recipes.add(new EquipmentInfusionRecipe(center, mode, 3, 3, 409_600_000L,
                key, infinity, module, energyCore, lattice, awakened, awakened, ingot));
    }

    static void registerOnce(List<EquipmentInfusionRecipe> recipes) {
        Set<String> registered = new HashSet<>();
        for (IFusionRecipe existing : FusionRecipeAPI.getRecipes()) {
            if (existing instanceof EquipmentInfusionRecipe) registered.add(((EquipmentInfusionRecipe) existing).id);
        }
        for (EquipmentInfusionRecipe recipe : recipes) {
            if (registered.add(recipe.id)) FusionRecipeAPI.addRecipe(recipe);
        }
    }
}
