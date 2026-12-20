package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

/** A static, opaque atlas entry sourced from the same resource-pack PNG as the TESR. */
final class ModelSprite extends TextureAtlasSprite {
    private final TextureMap atlas;
    private final ResourceLocation source;

    private ModelSprite(TextureMap atlas, ResourceLocation source) {
        super(source.toString());
        this.atlas = atlas;
        this.source = source;
    }

    static ModelSprite register(TextureMap atlas, ResourceLocation source) {
        ModelSprite sprite = new ModelSprite(atlas, source);
        if (atlas.setTextureEntry(sprite.getIconName(), sprite)) return sprite;
        ModelStats.LOG.warn("Sprite name already registered; using TESR for {}", source);
        return null;
    }

    // Failed and skipped entries also have valid-looking UVs copied from missingno.
    boolean ready() {return atlas.getAtlasSprite(getIconName()) == this;}

    @Override public boolean hasCustomLoader(IResourceManager manager, ResourceLocation name) {return true;}

    @Override
    public boolean load(IResourceManager manager, ResourceLocation name) {
        try {
            IResource resource = manager.getResource(source);
            try (InputStream in = resource.getInputStream()) {
                if (resource.getMetadata("texture") != null || resource.getMetadata("animation") != null)
                    throw new IOException("custom texture metadata");
                BufferedImage image = ImageIO.read(in);
                // The vanilla atlas can request four mip levels. Reject incompatible pack replacements.
                if (image == null || image.getHeight() != image.getWidth() || image.getWidth() % 16 != 0)
                    throw new IOException("expected a square PNG with side divisible by 16");
                // Use vanilla's 8px wrapped border even with AF off; OBJ UVs reach both edges.
                // generateMipmapData indexes the input array for every level requested by the atlas.
                BufferedImage[] levels = new BufferedImage[1 + MathHelper.calculateLogBaseTwo(image.getWidth() + 16)];
                levels[0] = image;
                loadSprite(levels, null, true);
                for (int pixel : getFrameTextureData(0)[0])
                    if ((pixel >>> 24) != 255) throw new IOException("non-opaque pixels");
                return false; // Forge 1614 stitches on false, contrary to TextureAtlasSprite's Javadoc.
            }
        } catch (IOException | RuntimeException e) {
            clearFramesTextureData();
            ModelStats.LOG.warn("Skipping model sprite {}: {}", source, e.toString());
            return true;
        }
    }
}
