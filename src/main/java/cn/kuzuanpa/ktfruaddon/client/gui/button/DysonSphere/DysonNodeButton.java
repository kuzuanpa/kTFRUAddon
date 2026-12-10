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



package cn.kuzuanpa.ktfruaddon.client.gui.button.DysonSphere;

import cn.kuzuanpa.ktfruaddon.client.gui.button.CommonGuiButton;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import static cn.kuzuanpa.ktfruaddon.ktfruaddon.MOD_ID;

public class DysonNodeButton extends CommonGuiButton {
    private static final ResourceLocation TEXTURES = new ResourceLocation(MOD_ID, "textures/gui/DysonSphere/nodes.png");
    public final int nodeX, nodeY, nodeLevel, nodeType;
    private final boolean selected;

    public DysonNodeButton(int id, int x, int y, int nodeX, int nodeY, int level, int type, boolean selected) {
        super(id, x, y, 8, 8, "");
        this.nodeX = nodeX;
        this.nodeY = nodeY;
        this.nodeLevel = level;
        this.nodeType = type;
        this.selected = selected;
    }

    @Override public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!visible) return;
        if (selected) drawRect(xPosition, yPosition, xPosition + width, yPosition + height, 0x80A0A0A0);
        drawIcon(mc, xPosition, yPosition, width, nodeLevel, nodeType, 1.0F, selected ? 1.0F : 0.8F);
    }

    public static void drawIcon(Minecraft mc, int x, int y, int size, int level, int type, float shade, float alpha) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        mc.getTextureManager().bindTexture(TEXTURES);
        GL11.glColor4f(shade, shade, shade, alpha);
        func_152125_a(x, y, level * 32, type * 32, 32, 32, size, size, 256, 256);
        GL11.glPopAttrib();
    }
}
