package cn.kuzuanpa.ktfruaddon.space.dyson;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ExplosionEvent;

public final class DysonProtection {
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void breakBlock(BlockEvent.BreakEvent event) {
        if (event.block == DysonNodeBlock.INSTANCE || !DysonProjects.permitsStellarEdit(event.world, event.x, event.y, event.z)) {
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
        return snapshot.getReplacedBlock() != DysonNodeBlock.INSTANCE
                && DysonProjects.permitsStellarEdit(snapshot.getWorld(), snapshot.x, snapshot.y, snapshot.z);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void interact(PlayerInteractEvent event) {
        if (event.world.isRemote || event.action == PlayerInteractEvent.Action.RIGHT_CLICK_AIR
                || !DysonLayout.isStellar(event.world)) return;
        if (DysonProjects.permitsStellarEdit(event.world, event.x, event.y, event.z)) return;
        // The protected floor may be clicked to place equipment inside an open core.
        if (event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK
                && event.world.getBlock(event.x, event.y, event.z) == DysonNodeBlock.INSTANCE) {
            if (event.world.getBlockMetadata(event.x, event.y, event.z) == DysonLayout.DOCK) {
                event.useItem = Event.Result.DENY;
                return;
            }
            if (event.face == 1 && DysonProjects.permitsStellarEdit(event.world, event.x, event.y + 1, event.z)) return;
        }
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void explosion(ExplosionEvent.Detonate event) {
        if (event.world.isRemote) return;
        event.getAffectedBlocks().removeIf(pos -> event.world.getBlock(pos.chunkPosX, pos.chunkPosY, pos.chunkPosZ) == DysonNodeBlock.INSTANCE);
    }
}
