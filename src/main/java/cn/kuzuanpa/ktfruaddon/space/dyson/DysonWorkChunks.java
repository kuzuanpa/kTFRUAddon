package cn.kuzuanpa.ktfruaddon.space.dyson;

import cn.kuzuanpa.ktfruaddon.ktfruaddon;
import cpw.mods.fml.common.Loader;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.ForgeChunkManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class DysonWorkChunks {
    private static final int IDLE_TICKS = 200;
    private static final String TICKET_MARKER = "dysonConstruction";
    private final WorldServer world;
    private final List<ForgeChunkManager.Ticket> tickets = new ArrayList<>();
    private final Set<ChunkCoordIntPair> touched = new HashSet<>(), loaded = new HashSet<>();
    private ForgeChunkManager.Ticket current;
    private int currentSize;
    private boolean ticketLimitReached;
    private long expires;

    static void register() {
        // The saved project resumes work on demand, so tickets left by a restart can be discarded.
        ForgeChunkManager.setForcedChunkLoadingCallback(mod(), (tickets, world) -> {
            for (ForgeChunkManager.Ticket ticket : tickets) {
                if (ticket.getModData().getBoolean(TICKET_MARKER)) ForgeChunkManager.releaseTicket(ticket);
            }
        });
    }

    private static Object mod() {return Loader.instance().getIndexedModList().get(ktfruaddon.MOD_ID).getMod();}

    DysonWorkChunks(WorldServer world) {this.world = world;}

    private void retain(ChunkCoordIntPair chunk) {
        if (ticketLimitReached) return;
        if (current == null || current.getChunkListDepth() > 0 && currentSize >= current.getChunkListDepth()) {
            current = ForgeChunkManager.requestTicket(mod(), world, ForgeChunkManager.Type.NORMAL);
            if (current == null) {
                ticketLimitReached = true;
                return;
            }
            current.getModData().setBoolean(TICKET_MARKER, true);
            tickets.add(current);
            currentSize = 0;
        }
        ForgeChunkManager.forceChunk(current, chunk);
        currentSize++;
    }

    boolean valid(World current) {return world == current;}

    void touch(long now) {expires = now + IDLE_TICKS;}
    boolean expired(long now) {return now >= expires;}

    void load(int x, int z) {
        ChunkCoordIntPair chunk = new ChunkCoordIntPair(x, z);
        if (touched.add(chunk)) retain(chunk);
        if (!world.theChunkProviderServer.chunkExists(x, z)) {
            world.theChunkProviderServer.loadChunk(x, z);
            loaded.add(chunk);
        }
    }

    void release() {
        if (DimensionManager.getWorld(world.provider.dimensionId) != world) return;
        for (ForgeChunkManager.Ticket ticket : tickets) ForgeChunkManager.releaseTicket(ticket);
        for (ChunkCoordIntPair chunk : loaded) {
            if (!world.getPlayerManager().func_152621_a(chunk.chunkXPos, chunk.chunkZPos)
                    && !world.getPersistentChunks().containsKey(chunk)) {
                world.theChunkProviderServer.unloadChunksIfNotNearSpawn(chunk.chunkXPos, chunk.chunkZPos);
            }
        }
    }
}
