package cn.kuzuanpa.ktfruaddon.tile.machine;

import cn.kuzuanpa.ktfruaddon.client.render.RenderStressRigModel;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregapi.block.multitileentity.IMultiTileEntity;
import gregapi.render.ITexture;
import gregapi.tileentity.notick.TileEntityBase03MultiTileEntities;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.StatCollector;
import net.minecraft.world.IBlockAccess;

import java.util.List;

/** Creative test fixture. No machine ticks, persisted load, or animation packets. */
public final class RenderStressRig extends TileEntityBase03MultiTileEntities implements IMultiTileEntity.IMTE_AddToolTips {
    public static final short ID = 32749;

    @Override public String getTileEntityName() {return "ktfru.multitileentity.debug.render_stress";}

    // Controls
    @Override
    public void addToolTips(List<String> lines, ItemStack stack, boolean advanced) {
        lines.add(StatCollector.translateToLocal("ktfru.render.rig.cycle"));
        lines.add(StatCollector.translateToLocal("ktfru.render.rig.stop"));
    }

    @Override
    public boolean onBlockActivated2(EntityPlayer player, byte side, float x, float y, float z) {
        if (player == null || player.getCurrentEquippedItem() != null) return false;
        if (isClientSide()) changeLoad(player);
        return true;
    }

    @SideOnly(Side.CLIENT)
    private void changeLoad(EntityPlayer player) {
        int stages = RenderStressRigModel.changeLoad(player.isSneaking(),
                pos -> player.worldObj.markBlockForUpdate(pos.posX, pos.posY, pos.posZ));
        player.addChatMessage(new ChatComponentTranslation("ktfru.render.rig.load", stages));
    }

    // The complete assembly is compiled into the terrain batch.
    @Override public boolean isSurfaceOpaque(byte side) {return false;}

    @Override @SideOnly(Side.CLIENT)
    public boolean renderItem(Block block, RenderBlocks renderer) {return RenderStressRigModel.renderItem();}

    @Override @SideOnly(Side.CLIENT)
    public boolean renderBlock(Block block, RenderBlocks renderer, IBlockAccess world, int x, int y, int z) {
        return RenderStressRigModel.bake(renderer, world, x, y, z);
    }

    @Override @SideOnly(Side.CLIENT)
    public int getRenderPasses(Block block, boolean[] sides) {return 0;}
    @Override @SideOnly(Side.CLIENT)
    public boolean setBlockBounds(Block block, int pass, boolean[] sides) {return false;}
    @Override @SideOnly(Side.CLIENT)
    public ITexture getTexture(Block block, int pass, byte side, boolean[] sides) {return null;}
}
