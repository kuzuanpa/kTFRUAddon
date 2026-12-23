/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.compat.draconic;

import cn.kuzuanpa.ktfruaddon.compat.draconic.ItemInfusionKey.Mode;
import cofh.api.energy.IEnergyContainerItem;
import com.brandon3055.draconicevolution.common.handler.BalanceConfigHandler;
import com.brandon3055.draconicevolution.common.handler.ConfigHandler;
import com.brandon3055.draconicevolution.common.items.armor.CustomArmorHandler;
import com.brandon3055.draconicevolution.common.items.armor.DraconicArmor;
import com.brandon3055.draconicevolution.common.items.tools.DraconiumFluxCapacitor;
import com.brandon3055.draconicevolution.common.items.weapons.BowHandler;
import com.brandon3055.draconicevolution.common.items.weapons.DraconicBow;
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
        BalanceConfigHandler.draconicWeaponsBaseStorage = 100_000_000;
        BalanceConfigHandler.draconicWeaponsStoragePerUpgrade = 50_000_000;
        BalanceConfigHandler.draconicWeaponsMaxTransfer = 2_000_000;
        BalanceConfigHandler.draconicBowEnergyPerShot = 200;
        BalanceConfigHandler.draconicCapacitorMaxReceive = 40_000_000;
        BalanceConfigHandler.draconicCapacitorMaxExtract = 400_000_000;
        BalanceConfigHandler.draconicCapacitorStoragePerUpgrade = 100_000_000;
        register("ktfruaddon:infusionKey", KEY);
        register("test:material", MATERIAL);
        DraconicBlocks.craftingInjector = new BlockDP();
        TileEntity.addMapping(Core.class, "test:core");
        TileEntity.addMapping(Injector.class, "test:injector");
        for (String name : new String[]{"draconicChest", "draconicHelm", "draconicLeggs", "draconicBoots", "draconicBow", "draconiumFluxCapacitor"}) {
            ConfigHandler.disabledNamesList.add("item.draconicevolution:" + name);
            int type = Arrays.asList("draconicHelm", "draconicChest", "draconicLeggs", "draconicBoots").indexOf(name);
            Item equipment = type >= 0 ? new DraconicArmor(ItemArmor.ArmorMaterial.DIAMOND, type, name)
                    : name.equals("draconicBow") ? new DraconicBow() : new DraconiumFluxCapacitor();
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
        check(RECIPES.size() == 36 && FusionRecipeAPI.getRecipes().size() == 36, "missing or duplicate transition");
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
        System.out.println("Equipment infusion: 36 transitions, DM transactions, armor, bow and capacitor passed.");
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
            check(((DraconicArmor) stack.getItem()).getProtectionPoints(stack) == new int[]{250, 400, 800}[i % 3], "shield");
            check(FusionStats.completedRank(stack) == (i < 3 ? i : i - 2), "completion");
        }
        check(((DraconicArmor) stack.getItem()).getMaxEnergyStored(stack) == 410_000_000, "capacity");
        check(((DraconicArmor) stack.getItem()).getRecoveryPoints(stack) == 20, "recovery");
        EnumUpgrade.RF_CAPACITY.setCoresApplied(stack, new int[]{50, 0, 0, 0});
        EnumUpgrade.SHIELD_CAPACITY.setCoresApplied(stack, new int[]{40, 0, 0, 0});
        check(((DraconicArmor) stack.getItem()).getProtectionPoints(stack) == 1600, "scaled old cores");
        check(4L * ((DraconicArmor) stack.getItem()).getMaxEnergyStored(stack) == 4_200_000_000L, "old RF");
        check(FusionStats.capacity(stack, 250_000_000, 100_000_000) == 2_050_000_000, "unsafe RF");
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
            check(summary.maxProtectionPoints == new int[]{500, 625, 1000, 2000}[rank], "armor set");
        }
        for (int rank = 1; rank <= 3; rank++) armor[2] = FusionStats.upgradeCopy(armor[2], "recovery", rank);
        check(new CustomArmorHandler.ArmorSummery().getSummery(player).meanRecoveryPoints == 8.75F, "fractional recovery");
        TickEvent.PlayerTickEvent tick = new TickEvent.PlayerTickEvent(TickEvent.Phase.START, player);
        for (int i = 0; i < 99; i++) CustomArmorHandler.onPlayerTick(tick);
        check(armor[2].getTagCompound().getFloat("ProtectionPoints") == 0, "early sustain");
        CustomArmorHandler.onPlayerTick(tick);
        check(armor[2].getTagCompound().getFloat("ProtectionPoints") == 8, "first sustain");
        CustomArmorHandler.onPlayerHurt(new LivingHurtEvent(player, DamageSource.generic, 1));
        for (int i = 0; i < 99; i++) CustomArmorHandler.onPlayerTick(tick);
        check(armor[2].getTagCompound().getFloat("ProtectionPoints") == 8, "hit did not interrupt sustain");
        armor[2] = armor[2].copy();
        for (int i = 0; i < 99; i++) CustomArmorHandler.onPlayerTick(tick);
        check(armor[2].getTagCompound().getFloat("ProtectionPoints") == 8, "changed piece inherited timer");
        for (int i = 0; i < 401; i++) CustomArmorHandler.onPlayerTick(tick);
        check(armor[2].getTagCompound().getFloat("ProtectionPoints") == 160 && !armor[2].getTagCompound().hasKey("Energy"), "sustain cap");
        for (ItemStack stack : armor) {
            EnumUpgrade.RF_CAPACITY.setCoresApplied(stack, new int[]{50, 0, 0, 0});
            stack.getTagCompound().setInteger("Energy", 1_050_000_000);
            stack.getTagCompound().setFloat("ProtectionPoints", ((DraconicArmor) stack.getItem()).getProtectionPoints(stack));
        }
        LivingDeathEvent death = new LivingDeathEvent(player, DamageSource.generic) {
            @Override public boolean isCancelable() { return true; }
        };
        CustomArmorHandler.onPlayerDeath(death);
        check(death.isCanceled() && player.getHealth() == 1, "infusion bypassed native shield threshold");
        check(new CustomArmorHandler.ArmorSummery().getSummery(player).totalEnergyStored == 4_150_000_000L, "death cost");
    }

    private static void bow(ItemStack stack) {
        for (int i = 1; i <= 3; i++) {
            stack = FusionStats.upgradeCopy(stack, "arrow", i);
            stack = FusionStats.upgradeCopy(stack, "draw", i);
        }
        check(FusionStats.effectiveLimit(stack, EnumUpgrade.ARROW_DAMAGE) == 20
                && FusionStats.effectiveLimit(stack, EnumUpgrade.ARROW_SPEED) == 10, "arrow limits");
        ProfileHelper.setFloat(stack, "BowArrowDamage", 20);
        ProfileHelper.setFloat(stack, "BowArrowSpeedModifier", 10);
        ProfileHelper.setBoolean(stack, "BowEnergyBolt", true);
        BalanceConfigHandler.draconicFireEnergyCostMultiptier = 40;
        BowHandler.BowProperties bow = new BowHandler.BowProperties(stack, null);
        check(bow.getDrawTicks() == 2 && bow.shotCost() == 290_304_000L, "energy bolt");
        Rig world = new Rig(RECIPES.get(24), stack);
        Player archer = new Player(world);
        archer.inventory.mainInventory[0] = stack;
        stack.getTagCompound().setInteger("Energy", 300_000_000);
        BowHandler.onPlayerStoppedUsingBow(stack, world, archer, 71998);
        check(world.shots == 1 && stack.getTagCompound().getInteger("Energy") == 9_696_000, "full internal RF debit");
        BowHandler.onPlayerStoppedUsingBow(stack, world, archer, 71998);
        check(world.shots == 1, "unpaid shot");
        ProfileHelper.setFloat(stack, "BowShockWavePower", 10);
        check(bow.shotCost() > Integer.MAX_VALUE, "RF wrap");
        ProfileHelper.setFloat(stack, "BowShockWavePower", 0);
        ProfileHelper.setBoolean(stack, "BowEnergyBolt", false);
        check(bow.shotCost() == 3_628_800L, "physical arrow discount");
        archer.inventory.mainInventory[1] = new ItemStack(Items.arrow);
        BowHandler.onPlayerStoppedUsingBow(stack, world, archer, 71998);
        check(archer.inventory.mainInventory[1] == null && world.shots == 2, "physical ammunition");
        ProfileHelper.setFloat(stack, "BowArrowDamage", 200);
        ProfileHelper.setFloat(stack, "BowArrowSpeedModifier", 90);
        check(bow.shotCost() == 3_628_800L, "profile bypass");
        check((Float) ((DraconicBow) stack.getItem()).getFields(stack, 0).get(0).value == 20F, "slider disagrees with shot");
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
            check(capacitor.getMaxReceive(stack) == new int[]{0, 60_000_000, 100_000_000, 200_000_000}[i], "reception rate");
            stack = FusionStats.upgradeCopy(stack, "route", i);
            check(capacitor.getFields(stack, 0).size() == (i == 3 ? 2 : 1), "route fields");
        }
        check(capacitor.getMaxEnergyStored(stack) == 2_050_000_000, "capacitor limit");
        Rig world = new Rig(RECIPES.get(30), stack);
        Player player = new Player(world);
        Cell hand = new Cell(), armor = new Cell(), hotbar = new Cell();
        player.inventory.mainInventory[0] = new ItemStack(hotbar);
        player.inventory.mainInventory[1] = new ItemStack(capacitor, 1, 1);
        player.inventory.mainInventory[2] = new ItemStack(hand);
        player.inventory.currentItem = 2;
        player.inventory.armorInventory[0] = new ItemStack(armor);
        for (int route = 1; route <= 3; route++) {
            stack.getTagCompound().setInteger("Energy", 1_900_000_000);
            stack.getTagCompound().setShort("Mode", (short) 3);
            ProfileHelper.setInteger(stack, "FusionRoute", route);
            hotbar.stored = 0;
            armor.stored = hand.stored = 100_000_000;
            capacitor.onUpdate(stack, world, player, 9, false);
            check(capacitor.getEnergyStored(stack) == 1_500_000_000, "per-tick budget");
            check(armor.stored == (route == 1 ? 500_000_000 : 100_000_000), "armor priority");
            check(hand.stored == (route == 2 ? 500_000_000 : 100_000_000), "held priority");
            check(hotbar.stored == (route == 3 ? 400_000_000 : 0), "low priority");
        }
        stack.getTagCompound().setInteger("Energy", 1_325_000_000);
        stack.getTagCompound().setShort("Mode", (short) 2);
        ProfileHelper.setInteger(stack, "FusionRoute", 4);
        ProfileHelper.setInteger(stack, "FusionReserve", 50);
        hand.stored = 0;
        armor.stored = 500_000_000;
        capacitor.onUpdate(stack, world, player, 9, false);
        check(hand.stored == 200_000_000 && armor.stored == 600_000_000 && hotbar.stored == 400_000_000, "proportional mode");
        check(capacitor.getEnergyStored(stack) == 1_025_000_000, "reserve");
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
        int shots;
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
        @Override public boolean spawnEntityInWorld(Entity entity) { shots++; return true; }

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
