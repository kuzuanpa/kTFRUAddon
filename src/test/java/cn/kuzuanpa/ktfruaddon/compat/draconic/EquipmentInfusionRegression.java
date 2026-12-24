/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.compat.draconic;

import cn.kuzuanpa.ktfruaddon.compat.draconic.ItemInfusionKey.Mode;
import cofh.api.energy.IEnergyContainerItem;
import com.brandon3055.draconicevolution.common.entity.EntityCustomArrow;
import com.brandon3055.draconicevolution.common.handler.BalanceConfigHandler;
import com.brandon3055.draconicevolution.common.handler.ConfigHandler;
import com.brandon3055.draconicevolution.common.items.armor.CustomArmorHandler;
import com.brandon3055.draconicevolution.common.items.armor.DraconicArmor;
import com.brandon3055.draconicevolution.common.items.tools.DraconicAxe;
import com.brandon3055.draconicevolution.common.items.tools.DraconicDistructionStaff;
import com.brandon3055.draconicevolution.common.items.tools.DraconicHoe;
import com.brandon3055.draconicevolution.common.items.tools.DraconicPickaxe;
import com.brandon3055.draconicevolution.common.items.tools.DraconicShovel;
import com.brandon3055.draconicevolution.common.items.tools.DraconiumFluxCapacitor;
import com.brandon3055.draconicevolution.common.items.weapons.BowHandler;
import com.brandon3055.draconicevolution.common.items.weapons.DraconicBow;
import com.brandon3055.draconicevolution.common.items.weapons.DraconicSword;
import com.brandon3055.draconicevolution.common.utills.FusionEnergy;
import com.brandon3055.draconicevolution.common.utills.FusionStats;
import com.brandon3055.draconicevolution.common.utills.IConfigurableItem.ProfileHelper;
import com.brandon3055.draconicevolution.common.utills.IUpgradableItem.EnumUpgrade;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameData;
import cpw.mods.fml.relauncher.FMLRelaunchLog;
import cpw.mods.fml.relauncher.ReflectionHelper;
import cpw.mods.fml.relauncher.Side;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.DamageSource;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import ru.nanolive.draconicplus.common.blocks.BlockDP;
import ru.nanolive.draconicplus.common.blocks.DraconicBlocks;
import ru.nanolive.draconicplus.common.fusioncrafting.BlockPos;
import ru.nanolive.draconicplus.common.fusioncrafting.FusionRecipeAPI;
import ru.nanolive.draconicplus.common.fusioncrafting.RecipeManager;
import ru.nanolive.draconicplus.common.fusioncrafting.SimpleFusionRecipe;
import ru.nanolive.draconicplus.common.fusioncrafting.container.ContainerFusionCraftingCore;
import ru.nanolive.draconicplus.common.fusioncrafting.tiles.TileCraftingInjector;
import ru.nanolive.draconicplus.common.fusioncrafting.tiles.TileFusionCraftingCore;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Real ItemStack/NBT, DE read paths and DM server ticks; no FML mod lifecycle or chunks. */
public final class EquipmentInfusionRegression {
    private static final List<EquipmentInfusionRecipe> RECIPES = new ArrayList<>();
    private static final ItemInfusionKey KEY = new ItemInfusionKey();
    private static final Item MATERIAL = new Item().setHasSubtypes(true);
    private static int nextId = 16000;

    private static void register(String name, Item item) throws Exception {
        // No active ModContainer in a JavaExec. Use the already namespaced FML registration path.
        Method main = GameData.class.getDeclaredMethod("getMain");
        Method register = GameData.class.getDeclaredMethod("registerItem", Item.class, String.class, int.class);
        main.setAccessible(true);
        register.setAccessible(true);
        register.invoke(main.invoke(null), item, name, nextId++);
    }

    public static void main(String[] args) throws Exception {
        // Constructing a real player creates a crafting grid, which needs vanilla recipes.
        // FML's ModClassLoader requires the launch wrapper as its parent.
        String[] paths = System.getProperty("java.class.path").split(File.pathSeparator);
        URL[] urls = new URL[paths.length];
        for (int i = 0; i < paths.length; i++) urls[i] = new File(paths[i]).toURI().toURL();
        try (LaunchClassLoader launch = new LaunchClassLoader(urls)) {
            launch.loadClass(EquipmentInfusionRegression.class.getName()).getMethod("run").invoke(null);
        }
    }

    public static void run() throws Exception {
        ReflectionHelper.setPrivateValue(FMLRelaunchLog.class, null, Side.SERVER, "side");
        Loader.injectData("7", "10", "99", "99", "1.7.10", "stable", new File("."), Collections.emptyList());
        Bootstrap.func_151354_b();
        EquipmentInfusions.checkApi();
        BalanceConfigHandler.draconicArmorBaseStorage = 50_000_000;
        BalanceConfigHandler.draconicArmorStoragePerUpgrade = 20_000_000;
        BalanceConfigHandler.draconicArmorMaxTransfer = 2_000_000;
        BalanceConfigHandler.draconicWeaponsBaseStorage = 100_000_000;
        BalanceConfigHandler.draconicWeaponsStoragePerUpgrade = 50_000_000;
        BalanceConfigHandler.draconicWeaponsMaxTransfer = 2_000_000;
        BalanceConfigHandler.draconicWeaponsEnergyPerAttack = 500;
        BalanceConfigHandler.draconicToolsEnergyPerAction = 200;
        BalanceConfigHandler.draconicToolsBaseStorage = 100_000_000;
        BalanceConfigHandler.draconicToolsStoragePerUpgrade = 40_000_000;
        BalanceConfigHandler.draconicToolsMaxTransfer = 2_000_000;
        BalanceConfigHandler.draconicBowEnergyPerShot = 200;
        BalanceConfigHandler.draconicCapacitorMaxReceive = 40_000_000;
        BalanceConfigHandler.draconicCapacitorMaxExtract = 400_000_000;
        BalanceConfigHandler.draconicCapacitorStoragePerUpgrade = 100_000_000;
        register("ktfruaddon:infusionKey", KEY);
        register("test:material", MATERIAL);
        DraconicBlocks.craftingInjector = new BlockDP();
        TileEntity.addMapping(Core.class, "test:core");
        TileEntity.addMapping(Injector.class, "test:injector");
        for (String name : EquipmentInfusions.EQUIPMENT) {
            ConfigHandler.disabledNamesList.add("item.draconicevolution:" + name);
            Item equipment = createGear(name);
            register("DraconicEvolution:" + name, equipment);
            ItemStack center = new ItemStack(equipment, 1, equipment instanceof DraconiumFluxCapacitor ? 1 : 0);
            for (Mode mode : Mode.values()) {
                if (!FusionStats.attributes(center).contains(mode.attribute)) continue;
                EquipmentInfusions.addStages(RECIPES, center, mode, new ItemStack(KEY, 1, mode.meta),
                        part(1), part(2), part(3), part(4), part(5), part(8801), part(mode.packing ? 6 : 7), part(8));
            }
        }
        RecipeManager.initialize();
        EquipmentInfusions.registerOnce(RECIPES);
        EquipmentInfusions.registerOnce(RECIPES);
        check(RECIPES.size() == 78 && FusionRecipeAPI.getRecipes().size() == 78, "missing or duplicate transition");
        for (int meta = 0; meta < 12; meta++)
            check(Mode.of(meta) != null && Mode.of(meta).packing == (meta % 2 == 0), "key/module " + meta);
        for (EquipmentInfusionRecipe recipe : RECIPES) transitions(recipe);
        ItemStack chest = RECIPES.get(0).getRecipeCatalyst();
        check(!chest.hasTagCompound(), "reads added tags");
        invalid(chest);
        journey(chest);
        interruption(chest);
        contention(chest);
        simpleRecipe();
        armor();
        bow(RECIPES.get(24).getRecipeCatalyst());
        capacitor(RECIPES.get(30).getRecipeCatalyst());
        ToolInfusionRegression.run();
        System.out.println("Equipment infusion: 78 transitions, DM transactions, armor, bow, capacitor, weapons and tools passed.");
    }

    private static Item createGear(String name) {
        switch (name) {
            case "draconicBow": return new DraconicBow();
            case "draconiumFluxCapacitor": return new DraconiumFluxCapacitor();
            case "draconicSword": return new DraconicSword();
            case "draconicPickaxe": return new DraconicPickaxe();
            case "draconicShovel": return new DraconicShovel();
            case "draconicAxe": return new DraconicAxe();
            case "draconicHoe": return new DraconicHoe();
            case "draconicDistructionStaff": return new DraconicDistructionStaff();
            default:
                int type = Arrays.asList("draconicHelm", "draconicChest", "draconicLeggs", "draconicBoots").indexOf(name);
                return new DraconicArmor(ItemArmor.ArmorMaterial.DIAMOND, type, name);
        }
    }

    private static ItemStack part(int meta) { return new ItemStack(MATERIAL, 1, meta); }

    private static void transitions(EquipmentInfusionRecipe recipe) {
        ItemStack sample = recipe.getRecipeCatalyst();
        Mode mode = Mode.of(recipe.getRecipeIngredients().get(0).getItemDamage());
        int from = FusionStats.rank(sample, mode.attribute);
        check(recipe.getRecipeTier() == (from == 0 ? 2 : 3), "tier");
        check(recipe.getIngredientEnergyCost() * recipe.getRecipeIngredients().size()
                == new long[]{153_600_000L, 819_200_000L, 3_276_800_000L}[from], "RF cost");
        ItemStack input = new ItemStack(sample.getItem(), 1, sample.getItemDamage());
        for (int rank = 0; rank <= 3; rank++) {
            ItemStack before = input.copy();
            check(recipe.isRecipeCatalyst(input) == (rank == from), "catalyst rank");
            check((recipe.getRecipeOutput(input) != null) == (rank == from), "preview rank");
            check(ItemStack.areItemStacksEqual(input, before), "read mutated input");
            if (rank < 3) input = FusionStats.upgradeCopy(input, mode.attribute, rank + 1);
        }
        sample.stackSize = 2;
        check(!recipe.isRecipeCatalyst(sample), "stacked center");
        sample.stackSize = 1;
        sample.setItemDamage(1 - sample.getItemDamage());
        check(!recipe.isRecipeCatalyst(sample), "wrong variant");
        recipe.getRecipeOutput(null).setStackDisplayName("poison");
        check(!recipe.getRecipeOutput(null).hasDisplayName(), "shared preview");
        Rig rig = new Rig(recipe, recipe.getRecipeCatalyst());
        check(recipe.matches(rig.core, rig, null), "shuffled ingredients");
        rig.seats[0].tier--;
        check("tierLow".equals(recipe.canCraft(rig.core, rig, null)), "low injector");
        rig.seats[0].tier++;
        rig.extra.setStackInPedestal(part(9));
        check(!recipe.matches(rig.core, rig, null), "surplus");
        rig.extra.setStackInPedestal(null);
        rig.key().getStackInPedestal().setItemDamage(mode.meta + 1);
        check(!recipe.matches(rig.core, rig, null), "wrong key");
        rig.key().getStackInPedestal().setItemDamage(mode.meta);
        rig.start();
        rig.charge();
        rig.finish();
        check(ItemStack.areItemStacksEqual(rig.core.getStackInCore(1), recipe.getRecipeOutput(null)), "route delivery");
        check(rig.key().getStackInPedestal().getItemDamage() == mode.meta, "changed key");
        for (int i = 0; i < rig.seats.length - 1; i++) check(rig.seats[i].getStackInPedestal() == null, "unspent part");
    }

    private static void invalid(ItemStack chest) {
        for (int error = 0; error < 7; error++) {
            ItemStack bad = FusionStats.upgradeCopy(chest, "shield", 1);
            NBTTagCompound tag = bad.getTagCompound().getCompoundTag(FusionStats.TAG);
            NBTTagCompound ranks = tag.getCompoundTag("ranks");
            switch (error) {
                case 0: tag.setInteger("schema", 2); break;
                case 1: ranks.setByte("shield", (byte) 1); break;
                case 2: ranks.setInteger("shield", -1); break;
                case 3: ranks.setInteger("shield", 4); break;
                case 4: ranks.setInteger("arrow", 1); break;
                case 5: tag.setString("ranks", "bad"); break;
                case 6:
                    NBTTagCompound legacy = new NBTTagCompound();
                    legacy.setIntArray("ShieldCapacity", new int[5]);
                    bad.getTagCompound().setTag("Upgrades", legacy);
            }
            ItemStack before = bad.copy();
            check(!FusionStats.valid(bad) && FusionStats.rank(bad, "shield") == 0
                    && FusionStats.upgradeCopy(bad, "recovery", 1) == null, "corrupt data accepted");
            check(ItemStack.areItemStacksEqual(bad, before), "corrupt data erased");
        }
        check(!FusionStats.valid(part(1)) && !FusionStats.canUpgrade(chest, "arrow", 1), "wrong item/attribute");
    }

    private static void journey(ItemStack chest) {
        ItemStack stack = chest.copy().setStackDisplayName("Air-tight");
        NBTTagList ench = new NBTTagList();
        NBTTagCompound airtight = new NBTTagCompound();
        airtight.setShort("id", (short) 128);
        airtight.setShort("lvl", (short) 1);
        ench.appendTag(airtight);
        stack.getTagCompound().setTag("ench", ench);
        stack.getTagCompound().setFloat("ProtectionPoints", 127.5F);
        stack.getTagCompound().setFloat("ShieldEntropy", 12F);
        stack.getTagCompound().setInteger("Energy", 17_300_000);
        stack.getTagCompound().setInteger("ConfigProfile", 2);
        ProfileHelper.setString(stack, "foreign", "preserve");
        stack.getTagCompound().setIntArray("mod:opaque", new int[]{17, 3});
        EnumUpgrade.SHIELD_CAPACITY.setCoresApplied(stack, new int[4]);
        NBTTagCompound original = (NBTTagCompound) stack.getTagCompound().copy();
        for (int i : new int[]{0, 3, 1, 4, 2, 5}) {
            EquipmentInfusionRecipe recipe = RECIPES.get(i);
            Rig rig = new Rig(recipe, stack);
            ItemStack preview = recipe.getRecipeOutput(stack);
            rig.seats[0].getStackInPedestal().stackSize = 2;
            rig.start();
            rig.core.attemptStartCrafting();
            check(!rig.extra.isInventoryLocked() && rig.key().isInventoryLocked(), "lock scope");
            check(rig.core.decrStackSize(0, 1) == null && rig.key().decrStackSize(0, 1) == null, "locked extraction");
            rig.charge();
            rig.finish();
            check(rig.core.getStackInCore(0) == null && !rig.core.craftingInProgress(), "not committed");
            check(rig.seats[0].getStackInPedestal().stackSize == 1, "stack remainder");
            check(rig.key().getStackInPedestal().getItem() == KEY && !rig.key().isInventoryLocked(), "lost key");
            for (Injector seat : rig.seats) check(seat.getInjectorCharge() == 0, "residual RF");
            NBTTagCompound disk = new NBTTagCompound();
            rig.core.writeToNBT(disk);
            Core reloaded = new Core();
            reloaded.readFromNBT(disk);
            stack = reloaded.getStackInCore(1);
            check(ItemStack.areItemStacksEqual(stack, preview), "delivery differs from preview");
            check(reloaded.decrStackSize(1, 1) != null && reloaded.decrStackSize(1, 1) == null, "duplicate output");
            NBTTagCompound after = (NBTTagCompound) stack.getTagCompound().copy();
            after.removeTag(FusionStats.TAG);
            check(original.equals(after), "foreign data changed");
            check(((DraconicArmor) stack.getItem()).getProtectionPoints(stack) == new int[]{250, 2500, 25000}[i % 3], "shield");
            check(FusionStats.completedRank(stack) == (i < 3 ? i : i - 2), "completion");
            check(FusionEnergy.capacity(stack) == new long[]{50_000_000, 130_000_000, 1_300_000_000, 13_000_000_000L}
                    [FusionStats.completedRank(stack)], "capacity must follow the lower rank");
            check(FusionEnergy.stored(stack) == 17_300_000, "legacy RF lost or multiplied");
        }
        check(((DraconicArmor) stack.getItem()).getRecoveryPoints(stack) == 700, "recovery");
        EnumUpgrade.RF_CAPACITY.setCoresApplied(stack, new int[]{50, 0, 0, 0});
        EnumUpgrade.SHIELD_CAPACITY.setCoresApplied(stack, new int[]{40, 0, 0, 0});
        check(((DraconicArmor) stack.getItem()).getProtectionPoints(stack) == 25800, "scaled old cores");
        check(FusionEnergy.capacity(stack) == 13_000_000_000L, "multiplied legacy RF cores");
    }

    private static void interruption(ItemStack chest) {
        for (int failure = 0; failure < 8; failure++) {
            Rig rig = new Rig(RECIPES.get(0), chest.copy());
            rig.start();
            rig.charge();
            Injector[] participants = rig.seats.clone();
            switch (failure) {
                case 0: rig.core.getStackInCore(0).setStackDisplayName("changed"); break;
                case 1: rig.seats[0].getStackInPedestal().stackSize++; break;
                case 2: rig.seats[1].tier++; break;
                case 3: rig.core.onChunkUnload(); break;
                case 4: rig.key().onChunkUnload(); break;
                case 5: rig.core.obstruct(); break;
                case 6: rig.seats[0] = new Injector(); break;
                case 7: rig.core.getStackInCore(0).setItemDamage(1); break;
            }
            rig.core.updateEntity();
            check(!rig.core.craftingInProgress() && rig.core.getStackInCore(0) != null, "failed to cancel");
            check(failure == 5 ? rig.core.getStackInCore(1).getItem() == MATERIAL : rig.core.getStackInCore(1) == null, "spurious delivery");
            for (Injector seat : participants) check(!seat.isInventoryLocked() && seat.getInjectorCharge() == 0
                    && seat.getStackInPedestal() != null, "lost item or leaked lock");
        }
    }

    private static void contention(ItemStack chest) {
        EquipmentInfusionRecipe recipe = RECIPES.get(0);
        Rig rig = new Rig(recipe, chest.copy());
        Player player = new Player(rig);
        ItemStack key = new ItemStack(KEY);
        player.inventory.mainInventory[0] = key;
        for (Mode mode : Mode.values()) {
            check(key.getItemDamage() == mode.meta && key.getMaxStackSize() == 1, "key cycle");
            KEY.onItemRightClick(key, rig, player);
        }
        player.setSneaking(true);
        KEY.onItemRightClick(key, rig, player);
        check(key.getItemDamage() == Mode.ROUTE.meta, "reverse key cycle");
        rig.seats[0].getStackInPedestal().stackSize = 2;
        rig.seats[1].setStackInPedestal(null);
        check(!recipe.matches(rig.core, rig, null), "one injector counted twice");
        rig.seats[1].setStackInPedestal(part(3));
        ContainerFusionCraftingCore container = new ContainerFusionCraftingCore(player, rig.core);
        rig.start();
        check(!container.getSlot(36).canTakeStack(player) && container.transferStackInSlot(player, 36) == null, "shift extraction");
        check(!rig.key().canExtractItem(0, rig.key().getStackInPedestal(), 0)
                && !rig.core.canInsertItem(0, chest, 0), "pipe access while locked");
        rig.other.setStackInCore(0, chest.copy());
        rig.other.attemptStartCrafting();
        check(!rig.other.craftingInProgress() && rig.core.craftingInProgress(), "second core stole seats");
        rig.charge();
        rig.core.onChunkUnload();
        rig.other.attemptStartCrafting();
        check(rig.other.craftingInProgress() && rig.key().getInjectorCharge() == 0, "failed to release cleanly");
        rig.other.onChunkUnload();
    }

    private static void simpleRecipe() {
        Rig rig = new Rig(RECIPES.get(0), part(50));
        List<ItemStack> ingredients = new ArrayList<>();
        for (Injector seat : rig.seats) {
            seat.setStackInPedestal(part(51));
            ingredients.add(part(51));
        }
        SimpleFusionRecipe recipe = new SimpleFusionRecipe(part(52), part(50), 3000, 1, ingredients.toArray());
        FusionRecipeAPI.addRecipe(recipe);
        rig.core.attemptStartCrafting();
        check(rig.core.craftingInProgress() && !rig.core.isInventoryLocked(), "ordinary recipe switched to transaction");
        for (Injector seat : rig.seats) rig.fill(seat);
        rig.finish();
        check(rig.core.getStackInCore(0) == null && part(52).isItemEqual(rig.core.getStackInCore(1)), "ordinary delivery");
        FusionRecipeAPI.removeRecipe(recipe);
    }

    private static class Player extends EntityPlayer {
        Player(World world) { super(world, new GameProfile(UUID.randomUUID(), "Tester")); }
        @Override public void addChatMessage(IChatComponent message) {}
        @Override public boolean canCommandSenderUseCommand(int level, String command) { return false; }
        @Override public ChunkCoordinates getPlayerCoordinates() { return new ChunkCoordinates(); }
    }

    private static void armor() {
        Player player = new Player(new Rig(RECIPES.get(0), RECIPES.get(0).getRecipeCatalyst()));
        ItemStack[] armor = player.inventory.armorInventory;
        int[] indices = {18, 12, 0, 6};
        for (int rank = 0; rank <= 3; rank++) {
            for (int i = 0; i < 4; i++) {
                armor[i] = rank == 0 ? RECIPES.get(indices[i]).getRecipeCatalyst() : FusionStats.upgradeCopy(armor[i], "shield", rank);
            }
            CustomArmorHandler.ArmorSummery summary = new CustomArmorHandler.ArmorSummery().getSummery(player);
            check(summary.maxProtectionPoints == new int[]{500, 625, 6250, 62500}[rank], "armor set");
        }
        for (int rank = 1; rank <= 3; rank++) {
            armor[2] = FusionStats.upgradeCopy(armor[2], "recovery", rank);
            check(((DraconicArmor) armor[2].getItem()).getRecoveryPoints(armor[2]) == new int[]{5, 7, 70, 700}[rank], "recovery");
        }
        check(new CustomArmorHandler.ArmorSummery().getSummery(player).meanRecoveryPoints == 178.75F, "fractional recovery");
        TickEvent.PlayerTickEvent tick = new TickEvent.PlayerTickEvent(TickEvent.Phase.START, player);
        for (int i = 0; i < 99; i++) CustomArmorHandler.onPlayerTick(tick);
        check(armor[2].getTagCompound().getFloat("ProtectionPoints") == 0, "early sustain");
        CustomArmorHandler.onPlayerTick(tick);
        check(armor[2].getTagCompound().getFloat("ProtectionPoints") == 250, "first sustain");
        CustomArmorHandler.onPlayerHurt(new LivingHurtEvent(player, DamageSource.generic, 1));
        for (int i = 0; i < 99; i++) CustomArmorHandler.onPlayerTick(tick);
        check(armor[2].getTagCompound().getFloat("ProtectionPoints") == 250, "hit did not interrupt sustain");
        armor[2] = armor[2].copy();
        for (int i = 0; i < 99; i++) CustomArmorHandler.onPlayerTick(tick);
        check(armor[2].getTagCompound().getFloat("ProtectionPoints") == 250, "changed piece inherited timer");
        for (int i = 0; i < 401; i++) CustomArmorHandler.onPlayerTick(tick);
        check(armor[2].getTagCompound().getFloat("ProtectionPoints") == 5000 && !armor[2].getTagCompound().hasKey("Energy"), "sustain cap");

        for (int i = 0; i < armor.length; i++) {
            if (i != 2) for (int rank = 1; rank <= 3; rank++) armor[i] = FusionStats.upgradeCopy(armor[i], "recovery", rank);
            FusionEnergy.setStored(armor[i], 13_000_000_000L);
            armor[i].getTagCompound().setFloat("ProtectionPoints", 0);
            armor[i].getTagCompound().setFloat("ShieldEntropy", 100);
        }
        CustomArmorHandler.onPlayerTick(tick);
        CustomArmorHandler.ArmorSummery full = new CustomArmorHandler.ArmorSummery().getSummery(player);
        check(full.entropy == 93 && full.totalEnergyStored == 52_000_000_000L && full.maxTotalEnergyStorage == full.totalEnergyStored, "real RF and entropy");
        player.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(120);
        player.setHealth(0);
        player.deathTime = 3;
        check(rescue(player, DamageSource.generic) && player.getHealth() == 120 && player.deathTime == 0, "lethal hit did not restore modded max HP");
        full = new CustomArmorHandler.ArmorSummery().getSummery(player);
        check(full.totalEnergyStored == 51_950_000_000L && full.protectionPoints == 0, "rescue RF or free shield");
        for (ItemStack stack : armor) {
            stack.getTagCompound().setFloat("ProtectionPoints", ((DraconicArmor) stack.getItem()).getProtectionPoints(stack));
            FusionEnergy.setStored(stack, 0);
        }
        // A fully infused suit still has only 500 native shield; it must not grant a free life.
        player.setHealth(0);
        FusionEnergy.setStored(armor[0], 49_999_999);
        check(!rescue(player, DamageSource.generic) && player.getHealth() == 0 && FusionEnergy.stored(armor[0]) == 49_999_999, "underpaid rescue");
        FusionEnergy.setStored(armor[1], 1);
        DamageSource admin = ReflectionHelper.getPrivateValue(CustomArmorHandler.class, null, "ADMIN_KILL");
        check(!rescue(player, admin) && player.getHealth() == 0, "admin kill");
        check(rescue(player, DamageSource.generic) && player.getHealth() == 120
                && new CustomArmorHandler.ArmorSummery().getSummery(player).totalEnergyStored == 0, "exact rescue threshold");
    }

    private static boolean rescue(Player player, DamageSource source) {
        LivingDeathEvent death = new LivingDeathEvent(player, source) {
            @Override public boolean isCancelable() { return true; }
        };
        CustomArmorHandler.onPlayerDeath(death);
        return death.isCanceled();
    }

    private static void bow(ItemStack stack) {
        // Check the values actually clamped by BowProperties, not just the stat table.
        check(FusionStats.drawTicks(stack, 2) == 2, "uninfused draw changed");
        double draconicDps = 6D * 5 / 16;
        for (int i = 1; i <= 3; i++) {
            stack = FusionStats.upgradeCopy(stack, "arrow", i);
            stack = FusionStats.upgradeCopy(stack, "draw", i);
            ProfileHelper.setFloat(stack, "BowArrowDamage", 200);
            ProfileHelper.setFloat(stack, "BowArrowSpeedModifier", 90);
            BowHandler.BowProperties props = new BowHandler.BowProperties(stack, null);
            double damage = props.arrowDamage * props.arrowSpeed;
            check(damage == new int[]{0, 30, 150, 750}[i], "full draw damage");
            check(damage / props.getDrawTicks() == draconicDps * new int[]{0, 1, 10, 100}[i], "full draw DPS");
            check(FusionEnergy.capacity(stack) == new long[]{0, 300_000_000, 3_000_000_000L, 30_000_000_000L}[i], "bow RF");
            autoFire(stack.copy(), props.getDrawTicks());
        }
        check(FusionStats.effectiveLimit(stack, EnumUpgrade.ARROW_DAMAGE) == 50
                && FusionStats.effectiveLimit(stack, EnumUpgrade.ARROW_SPEED) == 14, "arrow limits");
        check(FusionStats.drawTicks(stack, 2) == 4, "legacy cores bypassed minimum draw");
        ProfileHelper.setBoolean(stack, "BowEnergyBolt", true);
        BalanceConfigHandler.draconicFireEnergyCostMultiptier = 40;
        BowHandler.BowProperties bow = new BowHandler.BowProperties(stack, null);
        check(bow.getDrawTicks() == 4 && bow.shotCost() == 1_671_168_000L, "energy bolt");
        Rig world = new Rig(RECIPES.get(24), stack);
        Player archer = new Player(world);
        archer.inventory.mainInventory[0] = stack;
        int fullDraw = stack.getMaxItemUseDuration() - bow.getDrawTicks();
        stack.getTagCompound().setInteger("Energy", 1_700_000_000);
        BowHandler.onPlayerStoppedUsingBow(stack, world, archer, fullDraw);
        check(world.fullDraws == 1 && FusionEnergy.stored(stack) == 28_832_000, "full internal RF debit");
        BowHandler.onPlayerStoppedUsingBow(stack, world, archer, fullDraw);
        check(world.shots == 1, "unpaid shot");
        FusionEnergy.setStored(stack, 30_000_000_000L);
        ProfileHelper.setFloat(stack, "BowShockWavePower", 10);
        BowHandler.onPlayerStoppedUsingBow(stack, world, archer, fullDraw);
        check(world.shots == 1 && !bow.canFire() && FusionEnergy.stored(stack) == 30_000_000_000L, "overcapacity shot");
        ProfileHelper.setFloat(stack, "BowShockWavePower", 1);
        BowHandler.onPlayerStoppedUsingBow(stack, world, archer, fullDraw);
        check(world.shots == 2 && FusionEnergy.stored(stack) == 11_617_152_000L, "multi-GRF shot");
        ProfileHelper.setFloat(stack, "BowShockWavePower", 0);
        ProfileHelper.setBoolean(stack, "BowEnergyBolt", false);
        check(bow.shotCost() == 20_889_600L, "physical arrow discount");
        archer.inventory.mainInventory[1] = new ItemStack(Items.arrow);
        BowHandler.onPlayerStoppedUsingBow(stack, world, archer, fullDraw);
        check(archer.inventory.mainInventory[1] == null && world.shots == 3 && FusionEnergy.stored(stack) == 11_596_262_400L, "physical ammunition");
        check((Float) ((DraconicBow) stack.getItem()).getFields(stack, 0).get(0).value == 50F, "slider disagrees with shot");
    }

    private static void autoFire(ItemStack bow, int draw) {
        Rig world = new Rig(RECIPES.get(24), bow);
        Player player = new Player(world);
        player.inventory.mainInventory[0] = bow;
        player.inventory.mainInventory[1] = new ItemStack(Items.arrow, 16);
        ProfileHelper.setBoolean(bow, "BowAutoFire", true);
        long initial = FusionEnergy.capacity(bow);
        FusionEnergy.setStored(bow, initial);
        long cost = new BowHandler.BowProperties(bow, player).shotCost();
        // Vanilla repeats the held right click no sooner than four ticks after starting use.
        int start = -4;
        for (int tick = 0; tick < 16; tick++) {
            if (!player.isUsingItem() && tick - start >= 4) {
                bow.getItem().onItemRightClick(bow, world, player);
                start = tick;
            }
            if (player.isUsingItem()) bow.getItem().onUsingTick(bow, player, bow.getMaxItemUseDuration() - (tick - start));
            check(world.shots == (tick + 1) / draw, "auto-fire cadence at tick " + tick);
        }
        check(!player.isUsingItem() && world.fullDraws == world.shots, "incomplete auto-fire draw");
        check(player.inventory.mainInventory[1].stackSize == 16 - world.shots, "auto-fire ammunition");
        check(FusionEnergy.stored(bow) == initial - world.shots * cost, "auto-fire RF");
        player.stopUsingItem();
        check(world.shots == 16 / draw, "duplicate arrow on release");
        FusionEnergy.setStored(bow, cost);
        bow.getItem().onItemRightClick(bow, world, player);
        for (int tick = 0; tick < draw; tick++)
            bow.getItem().onUsingTick(bow, player, bow.getMaxItemUseDuration() - tick);
        bow.getItem().onItemRightClick(bow, world, player);
        check(!player.isUsingItem() && world.shots == 16 / draw + 1 && FusionEnergy.stored(bow) == 0, "auto-fire after depletion");
    }

    private static class Cell extends Item implements IEnergyContainerItem {
        int stored;
        @Override public int receiveEnergy(ItemStack stack, int amount, boolean simulate) {
            int accepted = Math.min(amount, getMaxEnergyStored(stack) - stored);
            if (!simulate) stored += accepted;
            return accepted;
        }
        @Override public int extractEnergy(ItemStack stack, int amount, boolean simulate) { return 0; }
        @Override public int getEnergyStored(ItemStack stack) { return stored; }
        @Override public int getMaxEnergyStored(ItemStack stack) { return 1_000_000_000; }
    }

    private static void capacitor(ItemStack stack) {
        DraconiumFluxCapacitor capacitor = (DraconiumFluxCapacitor) stack.getItem();
        check(!FusionStats.canUpgrade(new ItemStack(capacitor, 1, 0), "input", 1), "wyvern capacitor");
        for (int i = 1; i <= 3; i++) {
            stack = FusionStats.upgradeCopy(stack, "input", i);
            long scale = new long[]{0, 1, 10, 100}[i];
            check(capacitor.receiveLimitRF(stack) == 60_000_000 * scale, "reception rate");
            stack = FusionStats.upgradeCopy(stack, "route", i);
            check(FusionEnergy.capacity(stack) == 650_000_000 * scale && capacitor.extractLimitRF(stack) == 400_000_000 * scale, "capacitor rating");
            check(capacitor.getFields(stack, 0).size() == (i == 3 ? 2 : 1), "route fields");
        }
        check(FusionEnergy.receive(stack, Long.MAX_VALUE, true) == 6_000_000_000L && FusionEnergy.stored(stack) == 0, "simulated charge");
        check(capacitor.receiveEnergy(stack, -1, false) == 0 && capacitor.extractEnergy(stack, -1, false) == 0, "negative RF");
        for (int i = 0; i < 10; i++) check(FusionEnergy.receive(stack, Long.MAX_VALUE, false) == 6_000_000_000L, "long charge");
        NBTTagCompound disk = new NBTTagCompound();
        stack.writeToNBT(disk);
        stack = ItemStack.loadItemStackFromNBT(disk);
        check(FusionEnergy.stored(stack) == 60_000_000_000L, "long RF reload");
        for (int i = 0; i < 2; i++) {
            check(capacitor.getEnergyStored(stack) < capacitor.getMaxEnergyStored(stack), "false full");
            check(capacitor.receiveEnergy(stack, Integer.MAX_VALUE, false) == Integer.MAX_VALUE, "CoFH charge");
        }
        check(capacitor.receiveEnergy(stack, Integer.MAX_VALUE, false) == 705_032_706, "final charge");
        check(capacitor.getEnergyStored(stack) == capacitor.getMaxEnergyStored(stack) && capacitor.receiveEnergy(stack, 1, true) == 0, "full cell");
        check(FusionEnergy.extract(stack, Long.MAX_VALUE, false) == 40_000_000_000L && FusionEnergy.stored(stack) == 25_000_000_000L, "long extraction");
        Rig world = new Rig(RECIPES.get(30), stack);
        Player player = new Player(world);
        Cell hand = new Cell(), armor = new Cell(), hotbar = new Cell();
        player.inventory.mainInventory[0] = new ItemStack(hotbar);
        player.inventory.mainInventory[1] = new ItemStack(capacitor, 1, 1);
        player.inventory.mainInventory[2] = new ItemStack(hand);
        player.inventory.currentItem = 2;
        player.inventory.armorInventory[0] = new ItemStack(armor);
        for (int route = 1; route <= 3; route++) {
            FusionEnergy.setStored(stack, 400_000_000);
            stack.getTagCompound().setShort("Mode", (short) 3);
            ProfileHelper.setInteger(stack, "FusionRoute", route);
            hotbar.stored = 0;
            armor.stored = hand.stored = 100_000_000;
            capacitor.onUpdate(stack, world, player, 9, false);
            check(FusionEnergy.stored(stack) == 0, "per-tick budget");
            check(armor.stored == (route == 1 ? 500_000_000 : 100_000_000), "armor priority");
            check(hand.stored == (route == 2 ? 500_000_000 : 100_000_000), "held priority");
            check(hotbar.stored == (route == 3 ? 400_000_000 : 0), "low priority");
        }
        FusionEnergy.setStored(stack, 32_800_000_000L);
        stack.getTagCompound().setShort("Mode", (short) 2);
        ProfileHelper.setInteger(stack, "FusionRoute", 4);
        ProfileHelper.setInteger(stack, "FusionReserve", 50);
        hand.stored = 0;
        armor.stored = 500_000_000;
        capacitor.onUpdate(stack, world, player, 9, false);
        check(hand.stored == 200_000_000 && armor.stored == 600_000_000 && hotbar.stored == 400_000_000, "proportional mode");
        check(FusionEnergy.stored(stack) == 32_500_000_000L, "reserve");

        // Both balances exceed the CoFH meter. Pay the remaining room, not the scaled meter difference.
        ItemStack chest = RECIPES.get(0).getRecipeCatalyst();
        for (int rank = 1; rank <= 3; rank++) {
            chest = FusionStats.upgradeCopy(chest, "shield", rank);
            chest = FusionStats.upgradeCopy(chest, "recovery", rank);
        }
        player.inventory.mainInventory[player.inventory.currentItem] = chest;
        player.inventory.armorInventory[0] = null;
        ProfileHelper.setInteger(stack, "FusionReserve", 0);
        FusionEnergy.setStored(chest, 12_900_000_000L);
        capacitor.onUpdate(stack, world, player, 9, false);
        check(FusionEnergy.stored(stack) == 32_400_000_000L && FusionEnergy.stored(chest) == 13_000_000_000L, "gear RF conservation");
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    // Only replace the world/network side effects. Registry lookup, injector locks, RF and delivery are real.
    private static class Core extends TileFusionCraftingCore {
        @Override public void updateBlock() {}
        @Override public void detectAndSendChanges() {}
        @Override public void markDirty() {}
        void obstruct() { inventoryStacks[1] = part(999); }
    }

    private static class Injector extends TileCraftingInjector {
        int tier;
        @Override public void updateBlock() {}
        @Override public void markDirty() {}
    }

    private static class Rig extends World {
        int shots, fullDraws;
        final Core core = new Core(), other = new Core();
        final Injector[] seats;
        final Injector extra = new Injector();

        Rig(EquipmentInfusionRecipe recipe, ItemStack center) {
            super(null, "fusion", new WorldProviderSurface(), new WorldSettings(1, WorldSettings.GameType.SURVIVAL, false, false, WorldType.DEFAULT), null);
            other.setWorldObj(this);
            other.xCoord = 13;
            core.setWorldObj(this);
            core.setStackInCore(0, center);
            List<ItemStack> parts = recipe.getRecipeIngredients();
            Collections.reverse(parts);
            seats = new Injector[parts.size()];
            for (int i = 0; i < seats.length; i++) {
                Injector seat = seats[i] = new Injector();
                seat.setWorldObj(this);
                seat.xCoord = i + 2;
                seat.tier = recipe.getRecipeTier();
                seat.setStackInPedestal(parts.get(i));
            }
            extra.setWorldObj(this);
            extra.xCoord = 15;
            TileFusionCraftingCore.updateInjectors(this, new BlockPos(0, 0, 0));
        }

        @Override public ChunkCoordinates getSpawnPoint() { return new ChunkCoordinates(); }
        @Override public boolean spawnEntityInWorld(Entity entity) {
            if (entity instanceof EntityCustomArrow) {
                shots++;
                if (((EntityCustomArrow) entity).getIsCritical()) fullDraws++;
            }
            return true;
        }

        Injector key() { return seats[seats.length - 1]; }

        void start() {
            core.attemptStartCrafting();
            check(core.craftingInProgress() && core.isInventoryLocked(), "failed to start");
        }

        void charge() {
            for (Injector seat : seats) {
                check(seat.receiveEnergy(null, -1, false) == 0, "negative input");
                if (seat == key()) continue;
                fill(seat);
            }
            for (int i = 0; i < 10; i++) core.updateEntity();
            check(core.getCraftingStage() < 1000 && core.craftingInProgress(), "advanced without key RF");
            fill(key());
            NBTTagCompound disk = new NBTTagCompound();
            key().writeToNBT(disk);
            check(disk.getLong("Energy") == 0, "session charge persisted");
        }

        void finish() {
            for (int tick = 0; tick < 502; tick++) core.updateEntity();
        }

        void fill(Injector seat) {
            for (int i = 0; i < 302; i++) seat.receiveEnergy(null, Integer.MAX_VALUE, false);
            check(seat.getInjectorCharge() == core.getEnergyCost(), "wrong RF accepted");
        }

        @Override public boolean blockExists(int x, int y, int z) { return y == 0 && z == 0 && x >= 0 && x <= 15; }
        @Override public Block getBlock(int x, int y, int z) {
            return getTileEntity(x, y, z) instanceof Injector ? DraconicBlocks.craftingInjector : Blocks.air;
        }
        @Override public int getBlockMetadata(int x, int y, int z) {
            TileEntity tile = getTileEntity(x, y, z);
            return tile instanceof Injector ? ((Injector) tile).tier : 0;
        }
        @Override public TileEntity getTileEntity(int x, int y, int z) {
            if (!blockExists(x, y, z)) return null;
            if (x == 0) return core;
            if (x == 13) return other;
            if (x == 15) return extra;
            return x >= 2 && x < seats.length + 2 ? seats[x - 2] : null;
        }
        @Override public void markBlockForUpdate(int x, int y, int z) {}
        @Override protected IChunkProvider createChunkProvider() { return null; }
        @Override protected int func_152379_p() { return 0; }
        @Override public Entity getEntityByID(int id) { return null; }
    }
}
