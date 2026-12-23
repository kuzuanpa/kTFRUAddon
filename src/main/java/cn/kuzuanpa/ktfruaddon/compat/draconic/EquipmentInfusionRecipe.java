/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.compat.draconic;

import cn.kuzuanpa.ktfruaddon.compat.draconic.ItemInfusionKey.Mode;
import com.brandon3055.draconicevolution.common.utills.FusionStats;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import ru.nanolive.draconicplus.common.fusioncrafting.BlockPos;
import ru.nanolive.draconicplus.common.fusioncrafting.ICraftingInjector;
import ru.nanolive.draconicplus.common.fusioncrafting.IFusionCraftingInventory;
import ru.nanolive.draconicplus.common.fusioncrafting.ITransactionalFusionRecipe;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

/** One immutable transition. No player stack, allocation or charge survives a call. */
final class EquipmentInfusionRecipe implements ITransactionalFusionRecipe {
    private static final String[] RANK = {"0", "D", "C", "I"};
    final String id;
    private final Mode mode;
    private final int target, tier;
    private final long cost;
    private final ItemStack sample;
    private final List<ItemStack> parts = new ArrayList<>();

    EquipmentInfusionRecipe(ItemStack center, Mode mode, int target, int tier, long cost, ItemStack... ingredients) {
        this.mode = mode;
        this.target = target;
        this.tier = tier;
        this.cost = cost;
        id = Item.itemRegistry.getNameForObject(center.getItem()) + ":" + center.getItemDamage() + "/" + mode.attribute + "/" + target;
        if (target < 1 || target > 3 || !FusionStats.canUpgrade(center, mode.attribute, 1)
                || tier != (target == 1 ? 2 : 3) || cost < 300 || cost > Integer.MAX_VALUE
                || ingredients.length != (target == 1 ? 6 : 8)) throw new IllegalArgumentException("Invalid infusion " + id);
        ItemStack before = center.copy();
        for (int rank = 1; rank < target; rank++) before = FusionStats.upgradeCopy(before, mode.attribute, rank);
        sample = before;
        for (ItemStack part : ingredients) {
            if (part == null || part.getItem() == null || part.stackSize != 1)
                throw new IllegalArgumentException("Missing ingredient " + parts.size() + " for " + id);
            parts.add(part.copy());
        }
        if (!(parts.get(0).getItem() instanceof ItemInfusionKey) || parts.get(0).getItemDamage() != mode.meta)
            throw new IllegalArgumentException("Wrong key for " + id);
    }

    @Override public ItemStack getRecipeCatalyst() { return sample.copy(); }
    @Override public int getRecipeTier() { return tier; }
    @Override public long getIngredientEnergyCost() { return cost; }
    @Override public void onCraftingTick(IFusionCraftingInventory inventory, World world, BlockPos pos) {}

    @Override
    public List<ItemStack> getRecipeIngredients() {
        List<ItemStack> result = new ArrayList<>(parts.size());
        for (ItemStack part : parts) result.add(part.copy());
        return result;
    }

    @Override
    public boolean isRecipeCatalyst(ItemStack input) {
        return input != null && sample.isItemEqual(input) && FusionStats.canUpgrade(input, mode.attribute, target);
    }

    @Override
    public ItemStack getRecipeOutput(ItemStack input) {
        if (input == null) input = sample;
        return sample.isItemEqual(input) ? FusionStats.upgradeCopy(input, mode.attribute, target) : null;
    }

    @Override
    public boolean matches(IFusionCraftingInventory inventory, World world, BlockPos pos) {
        return isRecipeCatalyst(inventory.getStackInCore(0)) && matchesParts(inventory);
    }

    private boolean matchesParts(IFusionCraftingInventory inventory) {
        // Exact item/meta only. Each occupied injector can satisfy exactly one occurrence.
        IdentityHashMap<ICraftingInjector, Boolean> occupied = new IdentityHashMap<>();
        int used = 0;
        for (ICraftingInjector injector : inventory.getInjectors()) {
            ItemStack stack = injector.getStackInPedestal();
            if (stack == null) continue;
            if (stack.stackSize <= 0 || occupied.put(injector, Boolean.TRUE) != null) return false;
            int slot = 0;
            while (slot < parts.size() && ((used & (1 << slot)) != 0 || !parts.get(slot).isItemEqual(stack))) slot++;
            if (slot == parts.size() || (slot == 0 && stack.stackSize != 1)) return false;
            used |= 1 << slot;
        }
        return used == (1 << parts.size()) - 1;
    }

    @Override
    public String canCraft(IFusionCraftingInventory inventory, World world, BlockPos pos) {
        if (inventory.getStackInCore(1) != null) return "outputObstructed";
        if (!matches(inventory, world, pos)) return "ktfru.infusion.materials";
        for (ICraftingInjector injector : inventory.getInjectors()) {
            ItemStack stack = injector.getStackInPedestal();
            if (stack == null) continue;
            int level = injector.getPedestalTier();
            if (level < tier || level > 3) return "tierLow";
            if (stack.stackSize > 1 && stack.getItem().hasContainerItem(stack.copy())) return "ktfru.infusion.container";
        }
        return "true";
    }

    @Override
    public Result prepareCraft(IFusionCraftingInventory inventory) {
        if (!inventory.craftingInProgress() || inventory.getCraftingStage() != 2000 || inventory.getEnergyCost() != cost
                || !"true".equals(canCraft(inventory, null, null))) return null;
        ItemStack output = getRecipeOutput(inventory.getStackInCore(0));
        if (output == null) return null;
        ItemStack[] remainders = new ItemStack[parts.size()];
        int index = 0;
        for (ICraftingInjector injector : inventory.getInjectors()) {
            ItemStack stack = injector.getStackInPedestal();
            if (stack == null) continue;
            if (injector.getInjectorCharge() != cost) return null;
            ItemStack left = stack.copy();
            if (!parts.get(0).isItemEqual(stack)) {
                if (left.getItem().hasContainerItem(left)) {
                    left = left.getItem().getContainerItem(left);
                    if (left == null) return null;
                } else if (--left.stackSize == 0) left = null;
            }
            remainders[index++] = left;
        }
        return new Result(output, remainders);
    }

    @Override
    public String description() {
        return StatCollector.translateToLocal("fusion.de." + mode.attribute) + " " + RANK[target - 1] + "→" + RANK[target]
                + " " + StatCollector.translateToLocal("ktfru.infusion.reuse");
    }

    @Override
    public String mismatch(IFusionCraftingInventory inventory) {
        ItemStack input = inventory.getStackInCore(0);
        if (input == null || !sample.isItemEqual(input)) return null;
        if (!FusionStats.valid(input)) return "fusion.de.invalid";
        for (ICraftingInjector injector : inventory.getInjectors()) {
            ItemStack stack = injector.getStackInPedestal();
            if (stack == null || stack.getItem() != parts.get(0).getItem()) continue;
            Mode selected = Mode.of(stack.getItemDamage());
            if (selected == null || !FusionStats.attributes(input).contains(selected.attribute)) return "ktfru.infusion.wrongKey";
            if (selected != mode) return null;
            int current = FusionStats.rank(input, mode.attribute);
            if (current == 3) return "ktfru.infusion.max";
            if (matchesParts(inventory)) return target > current + 1 ? "ktfru.infusion.previous" : "ktfru.infusion.done";
            return target == 3 ? "ktfru.infusion.materials" : null;
        }
        return "ktfru.infusion.needKey";
    }
}
