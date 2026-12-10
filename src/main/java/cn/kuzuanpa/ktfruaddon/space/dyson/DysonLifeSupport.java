package cn.kuzuanpa.ktfruaddon.space.dyson;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.world.World;
import net.minecraftforge.event.world.WorldEvent;
import zmaster587.advancedRocketry.api.AreaBlob;
import zmaster587.advancedRocketry.api.util.IBlobHandler;
import zmaster587.advancedRocketry.atmosphere.AtmosphereHandler;
import zmaster587.advancedRocketry.util.AtmosphereBlob;
import zmaster587.libVulpes.util.BlockPosition;

/** Prefabricated cabin volumes provide AR pressure without a vent or gas tank. */
public final class DysonLifeSupport {
    static final int CABIN_PRESSURE = 100;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onWorldLoad(WorldEvent.Load event) {
        World world = event.world;
        if (world.isRemote || !(world.provider instanceof DysonStellarWorld)) return;
        AtmosphereHandler atmosphere = AtmosphereHandler.getOxygenHandler(world.provider.dimensionId);
        if (atmosphere == null) return;
        int star = DysonLayout.stellarId(world);
        CabinVolume cabin = new CabinVolume(world);
        atmosphere.registerBlob(cabin, 0, 0, 0, new AtmosphereBlob(cabin) {
            @Override public int getPressure() {return CABIN_PRESSURE;}

            @Override public boolean contains(BlockPosition position) {
                DysonProjects projects = DysonProjects.get();
                DysonConstruction construction = projects == null ? null : projects.construction(star);
                return construction != null && construction.pressurized(position.x, position.y, position.z);
            }
        });
    }

    private static final class CabinVolume implements IBlobHandler {
        private final World world;
        // AR's block-change flood fills must not scan this coordinate-defined volume.
        private final BlockPosition root = new BlockPosition(0, -1024, 0);

        CabinVolume(World world) {this.world = world;}
        @Override public World getWorld() {return world;}
        @Override public boolean canFormBlob() {return false;}
        @Override public boolean canBlobsOverlap(BlockPosition pos, AreaBlob other) {return false;}
        @Override public BlockPosition getRootPosition() {return root;}
        @Override public int getMaxBlobRadius() {return 0;}
        @Override public int getTraceDistance() {return 0;}
    }
}
