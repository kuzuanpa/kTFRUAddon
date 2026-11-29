package cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere;

import cpw.mods.fml.common.FMLLog;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.chunk.storage.IChunkLoader;
import net.minecraft.world.chunk.storage.RegionFileCache;
import net.minecraft.world.storage.ThreadedFileIOBase;
import net.minecraftforge.common.util.Constants.NBT;

import java.io.DataInputStream;
import java.util.function.Predicate;

final class DysonChunkSave {
    private DysonChunkSave() {}

    /** Anvil can report write errors in its own thread. Verify the persisted tile marker before acknowledging it. */
    static boolean verify(DysonMachine machine, Predicate<NBTTagCompound> marker) {
        if (!(machine.getWorldObj() instanceof WorldServer)) return false;
        WorldServer world = (WorldServer) machine.getWorldObj();
        IChunkLoader loader = world.theChunkProviderServer.currentChunkLoader;
        if (!(loader instanceof AnvilChunkLoader)) return false;
        int cx = machine.xCoord >> 4, cz = machine.zCoord >> 4;
        try {
            loader.saveChunk(world, world.getChunkFromChunkCoords(cx, cz));
            ThreadedFileIOBase.threadedIOInstance.waitForFinish();
            try (DataInputStream in = RegionFileCache.getChunkInputStream(((AnvilChunkLoader) loader).chunkSaveLocation, cx, cz)) {
                if (in == null) return false;
                NBTTagList tiles = CompressedStreamTools.read(in).getCompoundTag("Level").getTagList("TileEntities", NBT.TAG_COMPOUND);
                for (int i = 0; i < tiles.tagCount(); i++) {
                    NBTTagCompound tile = tiles.getCompoundTagAt(i);
                    if (tile.getInteger("x") == machine.xCoord && tile.getInteger("y") == machine.yCoord && tile.getInteger("z") == machine.zCoord) {
                        return marker.test(tile);
                    }
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            FMLLog.warning("Cannot save Dyson station at %s,%s,%s: %s", machine.xCoord, machine.yCoord, machine.zCoord, e.toString());
        }
        return false;
    }
}
