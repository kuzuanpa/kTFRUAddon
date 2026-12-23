/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.compat.draconic;

import cn.kuzuanpa.ktfruaddon.api.item.ItemList;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.io.File;

/** The pack opts in as a unit. Installing DE alone must not change a standalone research tree. */
public final class DraconicIntegration {
    private static final String DE = "DraconicEvolution";
    private static final String EVENT = "com.brandon3055.draconicevolution.common.event.EnderResurrectionEvent";
    private static Class<? extends PlayerEvent> resurrection;

    private DraconicIntegration() {}

    public static boolean enabled() {return resurrection != null;}

    public static void configure(Configuration config, File gameDir) {
        if (!config.getBoolean("DraconicIntegration", "main", false,
                "Enable the TFRU pack's dragon research, Dracona veins and fusion scripts together.")) return;
        for (String mod : new String[]{DE, "draconicplus", "MineTweaker3"}) {
            if (!Loader.isModLoaded(mod)) throw new IllegalStateException("DraconicIntegration requires mod " + mod);
        }
        for (String script : new String[]{"DraconicEvolution", "NormalDEFusion", "DEFusion", "FusionRecipes", "CommonMinecraft"}) {
            File file = new File(gameDir, "scripts/" + script + ".zs");
            if (!file.isFile() || file.length() == 0) throw new IllegalStateException("DraconicIntegration requires " + file);
        }
        // The event is new to the TFRU fork. Keep even the listener loadable with older or absent DE jars.
        try {
            resurrection = Class.forName(EVENT).asSubclass(PlayerEvent.class);
        } catch (ClassNotFoundException | ClassCastException e) {
            throw new IllegalStateException("DraconicIntegration requires the TFRU DE event " + EVENT, e);
        }
        try {
            EquipmentInfusions.checkApi();
        } catch (LinkageError e) {
            throw new IllegalStateException("Equipment infusion needs DE-TFRU 1.0.6 and DraconicMinus-TFRU 1.5", e);
        }
        ItemInfusionKey key = new ItemInfusionKey();
        GameRegistry.registerItem(key, "infusionKey");
        ItemList.InfusionKey.set(key);
    }

    public static void init() {
        for (String id : new String[]{"draconiumOre", "draconiumDust", "draconiumIngot", "draconium", "draconicIngot",
                "draconicBlock", "dragonHeart", "draconicCore", "wyvernCore", "awakenedCore", "chaoticCore",
                "draconiumEnergyCore", "energyInfuser", "particleGenerator", "chaosShard", "chaosFragment", "nugget",
                "draconicHelm", "draconicChest", "draconicLeggs", "draconicBoots", "draconicBow", "draconicSword",
                "reactorCraftingPart", "reactorStabilizer", "reactorCore", "reactorEnergyInjector"}) requireItem(DE, id);
        requireItem("draconicplus", "fusionCraftingCore");
        requireItem("draconicplus", "craftingInjector");
        for (ItemList item : new ItemList[]{ItemList.BlankResurrectionPlate, ItemList.ResurrectionImprint,
                ItemList.DragonConfinementData, ItemList.DragonCoherenceData, ItemList.ChaosPerturbationData,
                ItemList.ChaosPhaseSplitter, ItemList.CPUGT3660v3, ItemList.QuantumControlElement,
                ItemList.VacuumSample, ItemList.ZeroPointMatter, ItemList.ZeroPointLattice,
                ItemList.InfusionKey, ItemList.ChaosContact, ItemList.ExchangeModule, ItemList.PackingModule}) {
            if (!item.exists()) throw new IllegalStateException("DraconicIntegration requires addon item " + item.name());
        }
        MinecraftForge.EVENT_BUS.register(new DraconicIntegration());
        GameRegistry.registerWorldGenerator(new DraconaVeins(GameRegistry.findBlock(DE, "draconiumOre")), 1);
    }

    private static Item requireItem(String mod, String name) {
        Item item = GameRegistry.findItem(mod, name);
        if (item == null) throw new IllegalStateException("DraconicIntegration requires " + mod + ":" + name);
        return item;
    }

    public static ItemStack de(String name, int count, int meta) {
        return new ItemStack(requireItem(DE, name), count, meta);
    }

    @SubscribeEvent
    public void onResurrection(PlayerEvent event) {
        if (event.getClass() != resurrection) return;
        EntityPlayer player = event.entityPlayer;
        if (player.worldObj.isRemote || !player.isEntityAlive() || !player.worldObj.playerEntities.contains(player)) return;
        ItemStack blank = ItemList.BlankResurrectionPlate.get(1);
        for (int i = 0; i < player.inventory.mainInventory.length; i++) {
            ItemStack stack = player.inventory.mainInventory[i];
            if (stack == null || stack.stackSize != 1 || !blank.isItemEqual(stack)) continue;
            player.inventory.setInventorySlotContents(i, ItemList.ResurrectionImprint.get(1));
            player.inventory.markDirty();
            player.openContainer.detectAndSendChanges();
            return;
        }
    }
}
