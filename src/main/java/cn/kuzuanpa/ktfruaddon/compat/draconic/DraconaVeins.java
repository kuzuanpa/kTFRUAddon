/* Part of kTFRUAddon. Distributed under the AGPLv3. */
package cn.kuzuanpa.ktfruaddon.compat.draconic;

import cpw.mods.fml.common.IWorldGenerator;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;

import java.util.Random;

/** One local lens per 8×8 chunks in Dracona's end-stone filler. No neighbouring chunk loads or retrogen. */
final class DraconaVeins implements IWorldGenerator {
    private final Block ore;

    DraconaVeins(Block ore) {
        if (ore == null) throw new IllegalStateException("Missing DraconicEvolution:draconiumOre block");
        this.ore = ore;
    }

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world, IChunkProvider generator, IChunkProvider provider) {
        if (world.provider.dimensionId != -12 || world.isRemote) return;
        // Recreate the same choice in every chunk of the region, including negative coordinates.
        Random vein = new Random(world.getSeed() ^ (chunkX >> 3) * 341873128712L ^ (chunkZ >> 3) * 132897987541L);
        if ((chunkX & 7) != vein.nextInt(8) || (chunkZ & 7) != vein.nextInt(8)) return;
        int y = 16 + vein.nextInt(15);
        for (int dx = -7; dx <= 7; dx++) for (int dz = -6; dz <= 6; dz++) {
            int x = chunkX * 16 + 8 + dx, z = chunkZ * 16 + 8 + dz;
            double depth = 0.82 + vein.nextDouble() * 0.36 - dx * dx / 49.0 - dz * dz / 36.0;
            for (int dy = -3; dy <= 3; dy++) {
                if (dy * dy <= depth * 12.25 && world.getBlock(x, y + dy, z) == Blocks.end_stone)
                    world.setBlock(x, y + dy, z, ore, 0, 2);
            }
        }
    }
}
