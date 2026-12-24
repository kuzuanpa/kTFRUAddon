/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.compat.draconic;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import java.util.List;

final class ItemInfusionKey extends Item {
    // Stable metadata: even variants use packing, odd variants use exchange.
    enum Mode {
        SHIELD(0, "shield", true), RECOVERY(1, "recovery", false),
        STRIKE(2, "strike", true), SWEEP(3, "sweep", false),
        ARROW(4, "arrow", true), DRAW(5, "draw", false),
        DIG(6, "dig", true), AREA(7, "area", false),
        TILL(8, "till", true), CROP(9, "crop", false),
        INPUT(10, "input", true), ROUTE(11, "route", false);

        final int meta;
        final String attribute;
        final boolean packing;

        Mode(int meta, String attribute, boolean packing) {
            this.meta = meta;
            this.attribute = attribute;
            this.packing = packing;
        }

        static Mode of(int meta) {
            for (Mode mode : values()) if (mode.meta == meta) return mode;
            return null;
        }
    }

    ItemInfusionKey() {
        setHasSubtypes(true);
        setMaxDamage(0);
        setMaxStackSize(1);
        setCreativeTab(CreativeTabs.tabTools);
        setUnlocalizedName("ktfru.infusionKey");
        setTextureName("ktfruaddon:infusionKey");
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        Mode mode = Mode.of(stack.getItemDamage());
        return getUnlocalizedName() + "." + (mode == null ? "invalid" : mode.attribute);
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (world.isRemote || player.getHeldItem() != stack || stack.stackSize != 1) return stack;
        MovingObjectPosition hit = getMovingObjectPositionFromPlayer(world, player, false);
        if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) return stack;
        Mode[] modes = Mode.values();
        Mode current = Mode.of(stack.getItemDamage());
        int next = current == null ? 0 : (current.ordinal() + (player.isSneaking() ? -1 : 1) + modes.length) % modes.length;
        stack.setItemDamage(modes[next].meta);
        player.inventory.markDirty();
        player.addChatComponentMessage(new ChatComponentTranslation(getUnlocalizedName(stack) + ".name"));
        return stack;
    }

    @SideOnly(Side.CLIENT)
    @Override
    @SuppressWarnings("unchecked")
    public void getSubItems(Item item, CreativeTabs tab, List items) {
        for (Mode mode : Mode.values()) items.add(new ItemStack(item, 1, mode.meta));
    }

    @SideOnly(Side.CLIENT)
    @Override
    @SuppressWarnings("unchecked")
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean debug) {
        lines.add(StatCollector.translateToLocal("ktfru.infusion.key.switch"));
        lines.add(StatCollector.translateToLocal("ktfru.infusion.key.reuse"));
    }
}
