/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * kTFRUAddon is Open Source and distributed under the
 * AGPLv3 License: https://www.gnu.org/licenses/agpl-3.0.txt
 */

/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.

 * kTFRUAddon is Open Source and distributed under the
 * AGPLv3 License: https://www.gnu.org/licenses/agpl-3.0.txt
 *
 */

package cn.kuzuanpa.ktfruaddon.api.client.fx;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.opengl.GL11;
import vazkii.botania.common.Botania;

import java.awt.*;
import java.util.*;
import java.util.List;

public final class FxRenderBlockOutline {
    private static World managedPreviewWorld;
    private static ChunkCoordinates managedPreviewPos;
    private static long managedPreviewExpires;

    /** Local GUI marker with an independent lifetime and no equipment requirement. */
    public static void previewManagedPart(World world, ChunkCoordinates pos, int durationMillis) {
        managedPreviewWorld = world;
        managedPreviewPos = pos;
        managedPreviewExpires = System.currentTimeMillis() + durationMillis;
    }

    private int lines;
    public FxRenderBlockOutline(){
    }

    private static class blockOutlineToRender{
        protected blockOutlineToRender(int color, float thickness, long removeAtSystemTimeMillis){
            this.color=color;
            this.thickness=thickness;
            this.removeAtSystemTimeMillis = removeAtSystemTimeMillis;
        }
        protected blockOutlineToRender(int color, float thickness, long removeAtSystemTimeMillis, boolean needManacle) {
            this(color, thickness, removeAtSystemTimeMillis);
            this.needManacle=needManacle;
        }
        protected int color;
        protected float thickness;
        protected long removeAtSystemTimeMillis;
        protected boolean needManacle = true;
    }
    public static Map<ChunkCoordinates, blockOutlineToRender> blockOutlineToRender = new HashMap<>();

    public static void addBlockOutlineToRender(@NotNull ChunkCoordinates pos, int color, float thickness){
        blockOutlineToRender.put(pos,new blockOutlineToRender(color,thickness,-1));
    }
    public static void addBlockOutlineToRender(@NotNull ChunkCoordinates pos, int color, float thickness, long removeAtSystemTimeMillis){
        blockOutlineToRender.put(pos,new blockOutlineToRender(color,thickness,removeAtSystemTimeMillis));
    }
    public static void addBlockOutlineToRender(@NotNull ChunkCoordinates pos, int color, float thickness, long removeAtSystemTimeMillis, boolean needManacle){
        blockOutlineToRender.put(pos,new blockOutlineToRender(color,thickness,removeAtSystemTimeMillis,needManacle));
    }

    public static void removeBlockOutlineToRender(@NotNull ChunkCoordinates pos){
        blockOutlineToRender.remove(pos);
    }

    @SubscribeEvent
    public void onWorldRenderLast(RenderWorldLastEvent event) {
        renderManagedPreview();
        if(blockOutlineToRender.isEmpty())return;
        try {
            List<ChunkCoordinates> remove = new ArrayList<>();
            blockOutlineToRender.forEach((pos, blockOutline) -> {
                if(!blockOutline.needManacle || Botania.proxy.isClientPlayerWearingMonocle()) renderBlockOutlineAt(pos, blockOutline.color, blockOutline.thickness);
                if (blockOutline.removeAtSystemTimeMillis > 0 && blockOutline.removeAtSystemTimeMillis < System.currentTimeMillis())remove.add(pos);
            });
            remove.forEach(pos-> blockOutlineToRender.remove(pos));
        }catch (Throwable ignored){}
    }
    private void renderManagedPreview() {
        if (managedPreviewPos == null) return;
        if (managedPreviewWorld != Minecraft.getMinecraft().theWorld || System.currentTimeMillis() >= managedPreviewExpires) {
            previewManagedPart(null, null, 0);
            return;
        }
        double x = managedPreviewPos.posX - RenderManager.renderPosX;
        double y = managedPreviewPos.posY - RenderManager.renderPosY;
        double z = managedPreviewPos.posZ - RenderManager.renderPosZ;
        AxisAlignedBB box = AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + 1, z + 1).expand(0.004, 0.004, 0.004);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LINE_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glLineWidth(3);
            RenderGlobal.drawOutlinedBoundingBox(box, 0xffbd61);
        } finally {
            GL11.glPopAttrib();
        }
    }

    /**Copied from Botania**/
    public void renderBlockOutlineAt(ChunkCoordinates pos, int color, float thickness) {
        GL11.glPushMatrix();
        GL11.glPushAttrib(2896);
        GL11.glDisable(2929);
        GL11.glDisable(3553);
        GL11.glDisable(2896);
        GL11.glEnable(3042);
        GL11.glPushMatrix();
        GL11.glTranslated((double)pos.posX - RenderManager.renderPosX, (double)pos.posY - RenderManager.renderPosY, (double)pos.posZ - RenderManager.renderPosZ + 1.0);
        Color colorRGB = new Color(color);
        GL11.glColor4ub((byte)colorRGB.getRed(), (byte)colorRGB.getGreen(), (byte)colorRGB.getBlue(), (byte)-1);
        World world = Minecraft.getMinecraft().theWorld;
        Block block = world.getBlock(pos.posX, pos.posY, pos.posZ);
        if (block != null) {
            AxisAlignedBB axis= block.getSelectedBoundingBoxFromPool(world, pos.posX, pos.posY, pos.posZ);

            if (axis != null) {
                axis.minX -= (double)pos.posX;
                axis.maxX -= (double)pos.posX;
                axis.minY -= (double)pos.posY;
                axis.maxY -= (double)pos.posY;
                axis.minZ -= (double)(pos.posZ + 1);
                axis.maxZ -= (double)(pos.posZ + 1);
                GL11.glLineWidth(thickness);
                GL11.glColor4ub((byte)colorRGB.getRed(), (byte)colorRGB.getGreen(), (byte)colorRGB.getBlue(), (byte)64);
                this.renderBlockOutline(axis);
            }
        }

        GL11.glPopMatrix();
        GL11.glEnable(2929);
        GL11.glEnable(3553);
        GL11.glDisable(3042);
        GL11.glPopAttrib();
        GL11.glPopMatrix();
    }
    int glListID = -1;
    /**Copied from Botania**/
    private void renderBlockOutline(AxisAlignedBB aabb) {
        if(glListID == -1) {
            glListID = GL11.glGenLists(1);
            GL11.glNewList(glListID, GL11.GL_COMPILE);
            Tessellator tessellator = Tessellator.instance;
            double ix = aabb.minX;
            double iy = aabb.minY;
            double iz = aabb.minZ;
            double ax = aabb.maxX;
            double ay = aabb.maxY;
            double az = aabb.maxZ;
            tessellator.startDrawing(1);
            tessellator.addVertex(ix, iy, iz);
            tessellator.addVertex(ix, ay, iz);
            tessellator.addVertex(ix, ay, iz);
            tessellator.addVertex(ax, ay, iz);
            tessellator.addVertex(ax, ay, iz);
            tessellator.addVertex(ax, iy, iz);
            tessellator.addVertex(ax, iy, iz);
            tessellator.addVertex(ix, iy, iz);
            tessellator.addVertex(ix, iy, az);
            tessellator.addVertex(ix, ay, az);
            tessellator.addVertex(ix, iy, az);
            tessellator.addVertex(ax, iy, az);
            tessellator.addVertex(ax, iy, az);
            tessellator.addVertex(ax, ay, az);
            tessellator.addVertex(ix, ay, az);
            tessellator.addVertex(ax, ay, az);
            tessellator.addVertex(ix, iy, iz);
            tessellator.addVertex(ix, iy, az);
            tessellator.addVertex(ix, ay, iz);
            tessellator.addVertex(ix, ay, az);
            tessellator.addVertex(ax, iy, iz);
            tessellator.addVertex(ax, iy, az);
            tessellator.addVertex(ax, ay, iz);
            tessellator.addVertex(ax, ay, az);
            tessellator.draw();
            GL11.glEndList();
        }
        if(glListID!=-1)GL11.glCallList(glListID);
    }
}
