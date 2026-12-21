package cn.kuzuanpa.ktfruaddon.client.render;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.obj.WavefrontObject;
import net.minecraftforge.common.MinecraftForge;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;

/** Client registration and lifetime of all machine models. Workers only read the published generation. */
public final class MachineModels {
    private static final boolean USE_VBO = Boolean.parseBoolean(System.getProperty("ktfru.render.useVBO", "true"));
    private static final boolean BAKE_STATIC = Boolean.parseBoolean(System.getProperty("ktfru.render.bakeStatic", "true"));
    private static final Set<ResourceLocation> files = new LinkedHashSet<>();
    private static final List<BlockPart> blocks = new ArrayList<>();
    private static final List<ItemModel> items = new ArrayList<>();
    private static volatile MachineModels current = new MachineModels();

    private final Map<ResourceLocation, ModelMesh> meshes = new HashMap<>();
    private final Map<BlockPart, IIcon> baked = new HashMap<>();
    private final Map<ItemModel, ItemModel.Fit> fits = new HashMap<>();
    private final ModelVbo vbo = USE_VBO ? new ModelVbo() : null;
    private static ModelVbo activeVbo; // render thread only

    private MachineModels() {}

    static void register(ResourceLocation file) {files.add(file);}
    static void register(BlockPart block) {blocks.add(block);}
    static void register(ItemModel item) {items.add(item);}
    static MachineModels current() {return current;}

    List<ModelMesh.Group> groups(ResourceLocation file, String name) {
        ModelMesh mesh = meshes.get(file);
        return mesh == null ? Collections.emptyList() : mesh.groups(name);
    }

    IIcon sprite(BlockPart part) {return baked.get(part);}
    ItemModel.Fit fit(ItemModel item) {return fits.get(item);}

    boolean drawVbo(ModelMesh.Group group, VertexLighting light) {
        if (vbo == null) return false;
        selectBuffers();
        return vbo.draw(group, light);
    }

    // Neither the reload callback nor the chunk builder needs a current GL context. Check at
    // both boundaries: reloads can occur between frame start and the first draw, or with no TESRs.
    private void selectBuffers() {
        if (activeVbo == vbo) return;
        if (activeVbo != null) activeVbo.clear();
        activeVbo = vbo;
    }

    /** Called after the TESRs and vanilla TextureManager are registered. Registration itself reloads once. */
    public static void install() {
        Events events = new Events();
        MinecraftForge.EVENT_BUS.register(events);
        if (USE_VBO || ModelStats.ENABLED) FMLCommonHandler.instance().bus().register(events);
        ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager())
                .registerReloadListener(events::reload);
    }

    static synchronized void reload(IResourceManager manager, Map<ResourceLocation, ? extends IIcon> sprites) {
        MachineModels next = new MachineModels();
        // Forge's OBJ reader uses static Matchers. Never parse on demand in a chunk rebuild.
        for (ResourceLocation file : files) {
            try (InputStream in = manager.getResource(file).getInputStream()) {
                String path = file.toString();
                next.meshes.put(file, new ModelMesh(path, new WavefrontObject(path, in)));
            } catch (IOException | RuntimeException e) {
                ModelStats.LOG.warn("Skipping invalid machine model " + file, e);
            }
        }
        for (BlockPart block : blocks) {
            IIcon sprite = sprites.get(block.texture);
            if (sprite == null) continue;
            if (block.canBake(next)) next.baked.put(block, sprite);
            else ModelStats.LOG.warn("Missing, ambiguous, out-of-cell or repeating-UV group; cannot bake: {}", block.texture);
        }
        for (ItemModel item : items) next.fits.put(item, item.fit(next));
        current = next; // Publish OBJ, item framing and terrain sprites together.
        if (ModelStats.ENABLED)
            ModelStats.LOG.info("Loaded {} models, VBO requested={}, terrain parts={}/{}",
                    next.meshes.size(), USE_VBO, next.baked.size(), blocks.size());
    }

    public static final class Events {
        private final Map<ResourceLocation, ModelSprite> pending = new HashMap<>();
        private long lastReport;

        @SubscribeEvent
        public void stitch(TextureStitchEvent.Pre event) {
            if (event.map != Minecraft.getMinecraft().getTextureMapBlocks()) return;
            pending.clear();
            for (BlockPart block : blocks) {
                if (!BAKE_STATIC && !block.terrainOnly()) continue;
                pending.computeIfAbsent(block.texture, source -> ModelSprite.register(event.map, source));
            }
        }

        private void reload(IResourceManager manager) {
            // The block atlas has finished stitching by now. The immediate callback has no sprites.
            pending.values().removeIf(sprite -> !sprite.ready());
            MachineModels.reload(manager, pending);
            pending.clear();
        }

        @SubscribeEvent
        public void renderTick(TickEvent.RenderTickEvent event) {
            if (event.phase != TickEvent.Phase.START) return;
            MachineModels models = current;
            models.selectBuffers();
            if (ModelStats.ENABLED && System.nanoTime() - lastReport >= 10_000_000_000L) {
                lastReport = System.nanoTime();
                for (ModelMesh mesh : models.meshes.values())
                    for (ModelMesh.Group group : mesh.groups(null)) group.stats.report();
            }
        }
    }
}
