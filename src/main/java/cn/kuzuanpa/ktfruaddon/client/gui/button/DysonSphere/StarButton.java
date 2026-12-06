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

public class StarButton extends CommonGuiButton {
    public static final int HEIGHT = 44;
    private static final ResourceLocation TEXTURES = new ResourceLocation(MOD_ID, "textures/gui/DysonSphere/star.png");
    public final int starID;
    private final float[] color;

    public StarButton(int id, int x, int y, String name, float[] color, int starID) {
        super(id, x, y, 64, HEIGHT, name);
        this.color = color;
        this.starID = starID;
    }

    @Override public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!visible) return;
        drawCenteredString(mc.fontRenderer, displayString, xPosition + width / 2, yPosition + 2, 0xFFFFFF);
        GL11.glPushMatrix();
        GL11.glEnable(GL11.GL_BLEND);
        mc.getTextureManager().bindTexture(TEXTURES);
        GL11.glColor4f(color[0], color[1], color[2], 0.9F);
        GL11.glTranslatef(xPosition + (width - 30) / 2f, yPosition + 12, 0);
        GL11.glScalef(30f / 256, 30f / 256, 1);
        drawTexturedModalRect(0, 0, 0, 0, 256, 256);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glPopMatrix();
        GL11.glColor4f(1, 1, 1, 1);
    }
}
