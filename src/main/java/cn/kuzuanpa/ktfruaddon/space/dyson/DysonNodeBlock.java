package cn.kuzuanpa.ktfruaddon.space.dyson;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Facing;
import net.minecraft.util.IIcon;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import java.util.Random;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonLayout.*;

/** Permanent structural panels. Metadata also carries the two pressure hatch states. */
final class DysonNodeBlock extends Block {
    static final DysonNodeBlock INSTANCE = new DysonNodeBlock(false);
    static final DysonNodeBlock TRANSIT = new DysonNodeBlock(true);
    private static final String[] TEXTURES = {"deck", "beam", "pad", "dock", "hull", "rib", "window", "light",
            "collector", "hatch", "hatch", "hatch", "hatch", "control", "amber", "green"};
    private final boolean transit;
    @SideOnly(Side.CLIENT) private IIcon[] icons;

    static void register() {
        GameRegistry.registerBlock(INSTANCE, null, "dysonNodeStructure");
        GameRegistry.registerBlock(TRANSIT, null, "dysonTransitTerminal");
    }

    static boolean isStructure(Block block) {return block == INSTANCE || block == TRANSIT;}
    private static boolean isHatchOpen(int kind) {return kind == HATCH_OPEN || kind == HATCH_TOP_OPEN;}

    private DysonNodeBlock(boolean transit) {
        super(Material.iron);
        this.transit = transit;
        setBlockName(transit ? "ktfru.dyson.transit" : "ktfru.dyson.structure");
        setBlockUnbreakable();
        setResistance(6000000);
        setStepSound(soundTypeMetal);
        setLightOpacity(255);
    }

    @Override public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean willHarvest) {return false;}
    @Override public int getMobilityFlag() {return 2;}
    @Override public boolean canEntityDestroy(IBlockAccess world, int x, int y, int z, Entity entity) {return false;}
    @Override public int quantityDropped(Random random) {return 0;}
    @Override public boolean canDropFromExplosion(net.minecraft.world.Explosion explosion) {return false;}
    @Override public boolean isOpaqueCube() {return false;}
    @Override public boolean isNormalCube(IBlockAccess world, int x, int y, int z) {
        int kind = world.getBlockMetadata(x, y, z);
        return kind != WINDOW && !isHatchOpen(kind);
    }
    @Override public boolean isSideSolid(IBlockAccess world, int x, int y, int z, ForgeDirection side) {
        return !isHatchOpen(world.getBlockMetadata(x, y, z));
    }
    @Override public int getLightOpacity(IBlockAccess world, int x, int y, int z) {return isNormalCube(world, x, y, z) ? 255 : 0;}
    @Override public int getLightValue(IBlockAccess world, int x, int y, int z) {
        int kind = world.getBlockMetadata(x, y, z);
        return kind == LIGHT && !transit ? 14 : transit || kind == DOCK || kind == HATCH_CONTROL ? 8 : 0;
    }
    @Override public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        return isHatchOpen(world.getBlockMetadata(x, y, z)) ? null : super.getCollisionBoundingBoxFromPool(world, x, y, z);
    }
    @Override public MovingObjectPosition collisionRayTrace(World world, int x, int y, int z, Vec3 from, Vec3 to) {
        return isHatchOpen(world.getBlockMetadata(x, y, z)) ? null : super.collisionRayTrace(world, x, y, z, from, to);
    }

    @Override @SideOnly(Side.CLIENT) public void registerBlockIcons(IIconRegister registry) {
        String[] textures = transit ? new String[] {"transit", "lift"} : TEXTURES;
        icons = new IIcon[textures.length];
        for (int i = 0; i < icons.length; i++) icons[i] = registry.registerIcon("ktfruaddon:dyson/" + textures[i]);
    }

    @Override @SideOnly(Side.CLIENT) public IIcon getIcon(int side, int kind) {
        return icons[transit ? (kind == DECK_LIFT - LINK_TERMINAL ? 1 : 0) : kind & 15];
    }

    @Override @SideOnly(Side.CLIENT) public boolean shouldSideBeRendered(IBlockAccess world, int x, int y, int z, int side) {
        int kind = world.getBlockMetadata(x - Facing.offsetsXForSide[side], y - Facing.offsetsYForSide[side], z - Facing.offsetsZForSide[side]);
        if (isHatchOpen(kind)) return false;
        Block neighbor = world.getBlock(x, y, z);
        if (!isStructure(neighbor)) return super.shouldSideBeRendered(world, x, y, z, side);
        if (neighbor == TRANSIT) return false;
        int adjacent = world.getBlockMetadata(x, y, z);
        return isHatchOpen(adjacent) || adjacent == WINDOW && kind != WINDOW;
    }

    @Override public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side,
                                              float hitX, float hitY, float hitZ) {
        int kind = world.getBlockMetadata(x, y, z);
        if (transit || kind == DOCK) {
            if (player instanceof EntityPlayerMP) {
                EntityPlayerMP visitor = (EntityPlayerMP) player;
                if (transit && kind == DECK_LIFT - LINK_TERMINAL) DysonDocking.requestLift(visitor, x, y, z);
                else if (transit || player.isSneaking()) DysonDocking.requestLink(visitor, x, y, z, side);
                else DysonDocking.requestReturn(visitor, x, y, z);
            }
            return true;
        }
        if (kind == HATCH_CONTROL) {
            if (player instanceof EntityPlayerMP) DysonProjects.useHatch((EntityPlayerMP) player, x, y, z);
            return true;
        }
        return false;
    }
}
