package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.IBlockAccess;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/** Terrain only: each load is a fixed assembly sharing the same four OBJ groups. */
public final class RenderStressRigModel {
    private static final WorldLitModel MODEL = new WorldLitModel(new ResourceLocation("ktfruaddon:models/render_stress_rig.obj"));
    private static final ResourceLocation TEXTURE = new ResourceLocation("ktfruaddon:textures/specialRend/RenderStressRig.png");
    static final ItemModel ITEM = new ItemModel(TEXTURE, MODEL.part("frame"), MODEL.part("intake"));
    private static final BlockPart FRAME = part("frame", 0, 0, false);
    private static final BlockPart INTAKE = part("intake", 0, 0, false);
    private static final BlockPart LIGHTS = part("lights", 0, 0, true);
    private static final int[] STAGES = {0, 1, 4, 16};
    private static final BlockPart[][] LOADS = new BlockPart[STAGES.length][];
    private static final Set<ChunkCoordinates> sections = new HashSet<>();
    private static int load;

    static {
        LOADS[0] = new BlockPart[]{FRAME, INTAKE};
        for (int level = 1; level < STAGES.length; level++) {
            int count = STAGES[level];
            BlockPart[] parts = LOADS[level] = new BlockPart[3 + count];
            parts[0] = FRAME;
            parts[1] = INTAKE;
            parts[2] = LIGHTS;
            for (int i = 0; i < count; i++) {
                float offset = count == 1 ? 0 : .66f * i / (count - 1) - .33f;
                parts[3 + i] = part("rotor", offset, 17 * i, false);
            }
        }
    }

    private static BlockPart part(String name, float offset, int degrees, boolean emissive) {
        Matrix4f pose = new Matrix4f();
        pose.rotate((float) Math.toRadians(degrees), new Vector3f(1, 0, 0));
        pose.m30 = .5f + offset;
        pose.m31 = .55f;
        pose.m32 = .5f;
        return new BlockPart(MODEL.part(name), TEXTURE, pose, emissive);
    }

    /** Also initializes the model handles before the first atlas stitch. */
    public static synchronized void reset() {
        load = 0;
        sections.clear();
    }

    public static synchronized int changeLoad(boolean stop, Consumer<ChunkCoordinates> markDirty) {
        int next = stop ? 0 : (load + 1) % LOADS.length;
        if (load == next) return STAGES[load];
        load = next;
        // Non-ticking GT6 tiles are not in loadedTileEntityList. Invalidate each compiled
        // section once, at its centre so vanilla's +/-1 update won't touch its neighbours.
        sections.forEach(markDirty);
        sections.clear();
        return STAGES[load];
    }

    public static boolean bake(RenderBlocks renderer, IBlockAccess world, int x, int y, int z) {
        BlockPart[] parts;
        synchronized (RenderStressRigModel.class) {
            if (renderer.overrideBlockTexture == null)
                sections.add(new ChunkCoordinates((x & ~15) + 8, (y & ~15) + 8, (z & ~15) + 8));
            parts = LOADS[load];
        }
        return BlockPart.bakeFixed(parts, renderer, world, x, y, z);
    }

    public static boolean renderItem() {
        ITEM.render((byte) 4);
        return true;
    }
}
