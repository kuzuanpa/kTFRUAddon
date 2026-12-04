package cn.kuzuanpa.ktfruaddon.space.dyson;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.util.Facing;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ExplosionEvent;

public final class DysonProtection {
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void breakBlock(BlockEvent.BreakEvent event) {
        if (DysonNodeBlock.isStructure(event.block) || !DysonProjects.permitsStellarEdit(event.world, event.x, event.y, event.z)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void place(BlockEvent.PlaceEvent event) {
        if (event instanceof BlockEvent.MultiPlaceEvent) {
            for (BlockSnapshot snapshot : ((BlockEvent.MultiPlaceEvent) event).getReplacedBlockSnapshots()) {
                if (!allowed(snapshot)) {
                    event.setCanceled(true);
                    return;
                }
            }
        } else if (!allowed(event.blockSnapshot)) event.setCanceled(true);
    }

    private static boolean allowed(BlockSnapshot snapshot) {
        return !DysonNodeBlock.isStructure(snapshot.getReplacedBlock())
                && DysonProjects.permitsStellarEdit(snapshot.getWorld(), snapshot.x, snapshot.y, snapshot.z);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void interact(PlayerInteractEvent event) {
        if (event.world.isRemote || event.action == PlayerInteractEvent.Action.RIGHT_CLICK_AIR
                || !DysonLayout.isStellar(event.world)) return;
        if (DysonProjects.permitsStellarEdit(event.world, event.x, event.y, event.z)) return;
        // Cabin walls and floor support fittings on the editable side.
        if (event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK
                && DysonNodeBlock.isStructure(event.world.getBlock(event.x, event.y, event.z))) {
            int kind = event.world.getBlockMetadata(event.x, event.y, event.z);
            if (kind == DysonLayout.DOCK || kind == DysonLayout.HATCH_CONTROL
                    || event.world.getBlock(event.x, event.y, event.z) == DysonNodeBlock.TRANSIT) {
                event.useItem = Event.Result.DENY;
                return;
            }
            if (event.face >= 0 && event.face < 6 && DysonProjects.permitsStellarEdit(event.world,
                    event.x + Facing.offsetsXForSide[event.face], event.y + Facing.offsetsYForSide[event.face],
                    event.z + Facing.offsetsZForSide[event.face])) return;
        }
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void explosion(ExplosionEvent.Detonate event) {
        if (event.world.isRemote) return;
        event.getAffectedBlocks().removeIf(pos -> DysonNodeBlock.isStructure(event.world.getBlock(pos.chunkPosX, pos.chunkPosY, pos.chunkPosZ)));
    }
}
