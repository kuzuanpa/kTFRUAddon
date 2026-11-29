package cn.kuzuanpa.ktfruaddon.space.dyson;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import java.util.Random;

/** Structural blocks have no item form or tile entity. The installed docking terminal uses metadata. */
final class DysonNodeBlock extends Block {
    static final DysonNodeBlock INSTANCE = new DysonNodeBlock();

    static void register() {GameRegistry.registerBlock(INSTANCE, null, "dysonNodeStructure");}

    private DysonNodeBlock() {
        super(Material.iron);
        setBlockName("ktfru.dyson.structure");
        setBlockUnbreakable();
        setResistance(6000000);
        setStepSound(soundTypeMetal);
    }

    @Override public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean willHarvest) {return false;}
    @Override public int getMobilityFlag() {return 2;}
    @Override public boolean canEntityDestroy(IBlockAccess world, int x, int y, int z, Entity entity) {return false;}
    @Override public int quantityDropped(Random random) {return 0;}
    @Override public boolean canDropFromExplosion(net.minecraft.world.Explosion explosion) {return false;}

    @Override @SideOnly(Side.CLIENT) public IIcon getIcon(int side, int kind) {
        switch (kind) {
            case DysonLayout.BEAM: return Blocks.obsidian.getIcon(side, 0);
            case DysonLayout.PAD: return Blocks.gold_block.getIcon(side, 0);
            case DysonLayout.DOCK: return Blocks.lapis_block.getIcon(side, 0);
            default: return Blocks.iron_block.getIcon(side, 0);
        }
    }

    @Override public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side,
                                              float hitX, float hitY, float hitZ) {
        if (world.getBlockMetadata(x, y, z) != DysonLayout.DOCK) return false;
        if (player instanceof EntityPlayerMP) DysonDocking.requestReturn((EntityPlayerMP) player, x, y, z);
        return true;
    }
}
