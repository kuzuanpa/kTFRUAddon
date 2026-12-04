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
package cn.kuzuanpa.ktfruaddon.client.gui;

import cn.kuzuanpa.ktfruaddon.api.nei.IHiddenNei;
import cn.kuzuanpa.ktfruaddon.client.gui.button.DysonSphere.DysonNodeButton;
import cn.kuzuanpa.ktfruaddon.client.gui.button.DysonSphere.DysonNodeButtonDummy;
import cn.kuzuanpa.ktfruaddon.client.gui.button.DysonSphere.StarButton;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonMonitorNetwork;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonFlights;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere.dysonSphereMonitor;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.AdvancedModelLoader;
import net.minecraftforge.client.model.IModelCustom;
import org.lwjgl.input.Mouse;
import zmaster587.advancedRocketry.api.dimension.solar.StellarBody;
import zmaster587.advancedRocketry.api.stations.DysonCloud;
import zmaster587.advancedRocketry.api.stations.DysonSphere;
import zmaster587.advancedRocketry.client.render.planet.DysonSkyRenderer;
import zmaster587.advancedRocketry.dimension.DimensionManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.Operation.*;
import static org.lwjgl.opengl.GL11.*;

@SideOnly(Side.CLIENT)
public class ContainerClientDysonSphereMonitor extends ContainerClientbase implements IHiddenNei {
    private static final ResourceLocation STAR_MODEL = texture("models/DysonSphere/star.obj");
    private static final ResourceLocation STAR_TEXTURE = texture("textures/specialRend/DysonSphere/star.png");
    private static final ResourceLocation STAR_LIGHT = texture("textures/gui/DysonSphere/starLight.png");
    private static final int CREATE_BUTTON = -1, RETIRE_BUTTON = -2, COPY_BUTTON = -3, CLEAR_BUTTON = -4;
    private static final int LEVEL_BUTTON = -10, TYPE_BUTTON = -20;
    private static final float PREVIEW_RADIUS = 50f, PREVIEW_SPACING = 0.4f;
    private static IModelCustom starModel;

    private final List<Integer> starIds = new ArrayList<>();
    private DysonSphere sphere;
    private NBTTagCompound summary = new NBTTagCompound();
    private DysonCloud cloud;
    private int starId = -1;
    private long session, revision, confirmation;
    private boolean canPlan, canRetire, copyMode;
    private int pendingTicks;
    private DysonProjects.Result result = DysonProjects.Result.OK;

    private int selectedX = -1, selectedY = -1, plannedLevel;
    private int copiedLevel, copiedType;
    private int panX, panY, starScroll;
    private float rotation;

    public ContainerClientDysonSphereMonitor(InventoryPlayer inventory, dysonSphereMonitor monitor, int guiId) {
        super(new ContainerCommonDysonSphereMonitor(inventory, monitor, guiId), monitor.mGUITexture);
    }

    public static void invalidateStarModel() {starModel = null;}

    private static ResourceLocation texture(String path) {return new ResourceLocation("ktfruaddon", path);}
    private static String label(String key, Object... args) {return I18n.format("ktfru.dyson." + key, args);}
    private int panelX() {return width * 3 / 5;}
    private int panelCenter() {return (panelX() + width) / 2;}

    @Override public void initGui() {
        super.initGui();
        mBackground = texture("textures/gui/DysonSphere/space.png");
        refreshStars();
        rebuildButtons();
    }

    @Override public void updateScreen() {
        super.updateScreen();
        if (pendingTicks > 0 && --pendingTicks == 0) {
            result = DysonProjects.Result.STALE;
            rebuildButtons();
        }
        if (mc.thePlayer != null && mc.thePlayer.ticksExisted % 20 == 0 && refreshStars()) rebuildButtons();
    }

    private boolean refreshStars() {
        List<Integer> current = new ArrayList<>(DimensionManager.getInstance().getStarIds());
        current.sort(Comparator.naturalOrder());
        if (starIds.equals(current)) return false;
        starIds.clear();
        starIds.addAll(current);
        return true;
    }

    public void receive(DysonMonitorNetwork.Snapshot message) {
        if (inventorySlots.windowId != message.window || (session != 0 && message.session != session)) return;
        boolean changedStar = starId != message.starId;
        boolean changedAccess = canPlan != message.canPlan || canRetire != message.canRetire;
        boolean changedProject = changedStar || revision != message.revision || session == 0;
        session = message.session;
        starId = message.starId;
        revision = message.revision;
        canPlan = message.canPlan;
        canRetire = message.canRetire;
        if (!canPlan) copyMode = false;
        confirmation = message.confirmation;
        if (message.reply) {
            result = message.result;
            pendingTicks = 0;
        }
        if (changedProject || !message.project.getCompoundTag("sphere").equals(summary.getCompoundTag("sphere"))) {
            sphere = message.project.hasKey("sphere") ? new DysonSphere().readFromNBT(message.project.getCompoundTag("sphere")) : null;
        }
        NBTTagCompound cloudTag = message.project.getCompoundTag("cloud");
        if (changedStar || !cloudTag.equals(summary.getCompoundTag("cloud"))) {
            DysonSkyRenderer.releasePreview(cloud);
            cloud = message.project.hasKey("cloud") ? new DysonCloud().readFromNBT(cloudTag) : null;
        }
        summary = message.project;
        if (changedStar || sphere == null) {
            panX = panY = 0;
            clearSelection();
        }
        if (message.reply || changedProject || !canPlan) plannedLevel = 0;
        if (refreshStars() || changedProject || changedAccess || message.reply) rebuildButtons();
    }

    @Override public void onGuiClosed() {
        DysonSkyRenderer.releasePreview(cloud);
        super.onGuiClosed();
    }

    @Override protected void drawGuiContainerForegroundLayer2(int x, int y) {}

    @Override protected void drawGuiContainerBackgroundLayer2(float partial, int mouseX, int mouseY) {
        drawRect(panelX(), 0, width, height, 0xbb242b36);
        StellarBody star = DimensionManager.getInstance().getStar(starId);
        if (star != null) drawStar(star, width / 3, height / 3);
        if (session == 0 || star == null) {
            drawCenteredString(fontRendererObj, label(session == 0 ? "syncing" : "no_star"), panelCenter(), 10, 0xFFFFFF);
            return;
        }
        drawCenteredString(fontRendererObj, label("sails", Math.round(summary.getDouble("active"))), panelCenter(), 6, 0xF3D7A9);
        drawCenteredString(fontRendererObj, label("star_id", starId), width / 3, 6, 0xCED8E4);
        drawCloudSummary();
        if (sphere == null) drawCenteredString(fontRendererObj, label("empty"), panelCenter(), height / 3, 0xD0D9E4);
        String status = pendingTicks > 0 ? label("syncing") : result != DysonProjects.Result.OK
                ? label("result." + result.name().toLowerCase(Locale.ROOT)) : !canPlan ? label("read_only") : "";
        if (!status.isEmpty()) {
            int lineY = height - 16;
            List<String> lines = fontRendererObj.listFormattedStringToWidth(status, panelX() - 18);
            lineY -= (lines.size() - 1) * fontRendererObj.FONT_HEIGHT;
            for (String line : lines) {
                drawCenteredString(fontRendererObj, line, panelX() / 2, lineY, 0xFFFFFF);
                lineY += fontRendererObj.FONT_HEIGHT;
            }
        }
    }

    private void drawCloudSummary() {
        if (!summary.hasKey("active") && sphere == null) return;
        int x = Math.min(panelX() - 8, 68), y = height * 2 / 3 + 2;
        List<String> lines = new java.util.ArrayList<>();
        if (sphere != null) {
            lines.add(label("ops.light", summary.getDouble("localLU"), summary.getDouble("remoteLU"), summary.getDouble("linkLoss")));
            lines.add(label("ops.conversion", summary.getLong("generatedEU"), summary.getDouble("wasteHeat")));
            NBTTagList nodes = summary.getTagList("nodes", 10);
            for (int i = 0; i < nodes.tagCount(); i++) {
                NBTTagCompound node = nodes.getCompoundTagAt(i);
                if (node.getInteger("x") == selectedX && node.getInteger("y") == selectedY && node.getBoolean("accepted")) {
                    lines.add(label("ops.node", node.getDouble("productionLU"), node.getDouble("temperature"), node.getDouble("cooling")));
                    lines.add(label("ops.maintenance", node.getLong("maintenanceLeft") / 20));
                    lines.add(label("ops.residence", node.getLong("suitTicks"), node.getLong("sealedTicks"), node.getInteger("pressure"), node.getDouble("measuredHeat")));
                    break;
                }
            }
        }
        if (summary.hasKey("active")) {
            lines.add(label("cloud.loss", summary.getDouble("lost")));
            lines.add(label("cloud.rate", summary.getDouble("rate"), summary.getDouble("success") * 100));
            lines.add(label("cloud.required", summary.getDouble("required")));
            lines.add(label("cloud.orders", summary.getInteger("pending"), summary.getInteger("transit"), summary.getInteger("returns")));
        }
        for (String line : lines) {
            if (y >= height - 28) break;
            fontRendererObj.drawStringWithShadow(fontRendererObj.trimStringToWidth(line, panelX() - x - 6), x, y, 0xE5EAF2);
            y += 10;
        }
        NBTTagList orders = summary.getTagList("orders", 10);
        for (int i = 0; i < orders.tagCount() && y < height - 28; i++) {
            NBTTagCompound order = orders.getCompoundTagAt(i);
            DysonFlights.State state = DysonFlights.State.values()[order.getByte("state")];
            String line = label("cloud.order", order.getLong("id"), order.getInteger("count"),
                    label(DysonFlights.cargoLabel(order.getInteger("cargo"))),
                    label("flight." + state.name().toLowerCase(Locale.ROOT)));
            fontRendererObj.drawStringWithShadow(fontRendererObj.trimStringToWidth(line, panelX() - x - 6), x, y, 0xCED8E4);
            y += 10;
        }
    }

    private void drawStar(StellarBody star, int x, int y) {
        long renderTime = System.currentTimeMillis();
        boolean selected = sphere != null && selectedY >= 0;
        if (selected) {
            float target = DysonSphere.getNodeLongitude(sphere.size, selectedX, selectedY);
            float delta = ((target - rotation + 540f) % 360f) - 180f;
            rotation = (rotation + delta * 0.2f + 360f) % 360f;
        } else {
            rotation = DysonSkyRenderer.sphereRotation(renderTime, 0);
        }

        glPushAttrib(GL_ENABLE_BIT | GL_CURRENT_BIT | GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glDisable(GL_ALPHA_TEST);
        glEnable(GL_DEPTH_TEST);
        glDepthMask(true);
        if (starModel == null) starModel = AdvancedModelLoader.loadModel(STAR_MODEL);
        float[] color = star.getColor();
        glPushMatrix();
        mc.getTextureManager().bindTexture(STAR_TEXTURE);
        glTranslatef(x, y, 300);
        glColor4f(color[0], color[1], color[2], 1f);
        glScalef(40, 40, 32);
        glRotatef(rotation, 0, 1, 0);
        starModel.renderPart("Cube");
        glPopMatrix();

        glPushMatrix();
        glDisable(GL_DEPTH_TEST);
        mc.getTextureManager().bindTexture(STAR_LIGHT);
        glColor4f(color[0], color[1], color[2], 0.4f);
        glTranslatef(x - 64, y - 64, 330);
        glScalef(0.5f, 0.5f, 1);
        drawTexturedModalRect(0, 0, 0, 0, 256, 256);
        glPopMatrix();

        glEnable(GL_DEPTH_TEST);
        if (cloud != null) {
            glPushMatrix();
            glTranslatef(x, y, 300);
            glRotatef(-rotation, 0, 1, 0);
            DysonSkyRenderer.drawCloud(cloud, 0, 0, 0, PREVIEW_RADIUS, 0, PREVIEW_SPACING,
                    DysonSkyRenderer.cloudRotation(renderTime), true);
            glPopMatrix();
        }

        // Render the inner cloud before the outer shell's transparent surface.
        if (sphere != null) DysonSkyRenderer.drawSphere(sphere, x, y, 300, PREVIEW_RADIUS, 0, 0.18f, PREVIEW_SPACING, rotation, true);
        glDisable(GL_DEPTH_TEST);
        if (selected) drawPointer(x, y);
        glPopAttrib();
    }

    private void drawPointer(int x, int y) {
        float markerX = x + DysonSkyRenderer.nodeScreenX(sphere, PREVIEW_RADIUS, PREVIEW_SPACING, selectedX, selectedY, rotation);
        float markerY = y + DysonSkyRenderer.nodeScreenY(sphere, PREVIEW_RADIUS, PREVIEW_SPACING, selectedY);
        glDisable(GL_TEXTURE_2D);
        glColor4f(1f, 1f, 1f, 0.9f);
        glBegin(GL_LINES);
        glVertex3f(markerX - 4, markerY, 420);
        glVertex3f(markerX + 4, markerY, 420);
        glVertex3f(markerX, markerY - 4, 420);
        glVertex3f(markerX, markerY + 4, 420);
        glEnd();
        glEnable(GL_TEXTURE_2D);
        int progress = sphere.getNodeBuildingProgress(selectedX, selectedY);
        drawCenteredString(fontRendererObj, label("node", selectedX, selectedY), x, height * 2 / 3, 0xFFFFFF);
        if (progress > 0) {
            drawCenteredString(fontRendererObj, label("progress", progress), x, height * 2 / 3 + 11, 0xF3D7A9);
        }
    }

    private void rebuildButtons() {
        buttonList.clear();
        int maxScroll = Math.max(0, starIds.size() * 64 - height);
        starScroll = Math.max(0, Math.min(maxScroll, starScroll));
        for (int i = 0; i < starIds.size(); i++) {
            StellarBody star = DimensionManager.getInstance().getStar(starIds.get(i));
            int y = i * 64 - starScroll;
            if (star == null || y <= -64 || y >= height) continue;
            StarButton button = new StarButton(i, -4, y, star.getName(), star.getColor(), star.getId());
            button.enabled = session != 0 && pendingTicks == 0 && star.getId() != starId;
            buttonList.add(button);
        }
        if (session == 0 || starId == -1) return;
        int left = panelX() + 4;
        int right = width - 4;
        if (sphere == null) {
            if (canPlan) addButton(CREATE_BUTTON, left, height / 2, right - left, "create");
            return;
        }

        int columns = DysonSphere.lengthXFromSize[sphere.size];
        int rows = DysonSphere.lengthYFromSize[sphere.size];
        int gap = Math.max(8, Math.min(14, (right - left - 8) / columns));
        int baseX = panelCenter() - (columns - 1) * gap / 2 + panX - 4;
        int baseY = height * 3 / 8 - (rows - 1) * gap / 2 + panY - 4;
        for (int y = 0; y < rows; y++) for (int x = 0; x < columns; x++) {
            int buttonX = baseX + x * gap;
            int buttonY = baseY + y * gap;
            if (DysonSphere.getMinimumDysonSphereNodeLevel(sphere.size, x, y) < 1 || buttonX < left
                    || buttonX + 8 > right || buttonY < 21 || buttonY + 8 > Math.min(height * 0.74f, height - 67)) continue;
            buttonList.add(new DysonNodeButton(4096 + DysonSphere.gridIndex(sphere.size, x, y), buttonX, buttonY, x, y,
                    sphere.getNodeLevel(x, y), sphere.getNodeType(x, y), sphere.getNodeBuildingProgress(x, y), width, height));
        }

        if (canPlan) {
            int mid = left + (right - left) / 2;
            addButton(COPY_BUTTON, left, height - 23, mid - left - 2, copyMode ? copiedLevel > 0 ? "paste" : "copy_on" : "copy");
            if (canRetire) addButton(RETIRE_BUTTON, mid, height - 23, right - mid, confirmation == 0 ? "retire" : "confirm");
            if (selectedY >= 0 && !copyMode && sphere.getNodeBuildingProgress(selectedX, selectedY) == 0) {
                addChoices(left, right);
            }
        }
    }

    private void addButton(int id, int x, int y, int w, String key) {
        GuiButton button = new GuiButton(id, x, y, w, 20, label(key));
        button.enabled = pendingTicks == 0;
        buttonList.add(button);
    }

    private void addChoices(int left, int right) {
        int min = DysonSphere.getMinimumDysonSphereNodeLevel(sphere.size, selectedX, selectedY);
        int gap = (right - left) / 6;
        if (plannedLevel == 0) {
            for (int level = 1; level <= 6; level++) {
                addNodeChoice(LEVEL_BUTTON - level, left + (level - 1) * gap, height - 46, level, 0, level >= min);
            }
            if (sphere.getNodeLevel(selectedX, selectedY) > 0) addButton(CLEAR_BUTTON, left, height - 66, right - left, "clear");
        } else {
            for (int type = 0; type < DysonSphere.NODE_TYPE_COUNT; type++) {
                addNodeChoice(TYPE_BUTTON - type, left + type * gap, height - 46, plannedLevel, type, type <= summary.getInteger("maxNodeType"));
            }
        }
    }

    private void addNodeChoice(int id, int x, int y, int level, int type, boolean allowed) {
        DysonNodeButtonDummy button = new DysonNodeButtonDummy(id, x, y, level, type, allowed,
                selectedX, selectedY, width, height);
        button.enabled = pendingTicks == 0 && allowed;
        buttonList.add(button);
    }

    @Override public void handleMouseInput() {
        super.handleMouseInput();
        int mouseX = Mouse.getEventX() * width / mc.displayWidth;
        int wheel = Mouse.getEventDWheel();
        if (mouseX < 64 && wheel != 0) {
            starScroll -= wheel / 3;
            rebuildButtons();
        }
        if (mouseX >= panelX() && Mouse.isButtonDown(1) && sphere != null) {
            int dx = Mouse.getEventDX() * width / mc.displayWidth;
            int dy = Mouse.getEventDY() * height / mc.displayHeight;
            if (dx == 0 && dy == 0) return;
            panX = Math.max(-400, Math.min(400, panX + dx));
            panY = Math.max(-230, Math.min(230, panY - dy));
            rebuildButtons();
        }
    }

    @Override protected void actionPerformed(GuiButton button) {
        // ContainerClientbase dispatches the click after the vanilla callback.
    }

    @Override public boolean onButtonPressed(GuiButton button) {
        if (!button.enabled || pendingTicks != 0) return true;
        if (button instanceof StarButton) {
            send(SELECT, ((StarButton) button).starID, -1, -1, 0, 0);
        } else if (button instanceof DysonNodeButton) {
            DysonNodeButton node = (DysonNodeButton) button;
            selectedX = node.nodeX;
            selectedY = node.nodeY;
            plannedLevel = 0;
            if (copyMode && copiedLevel == 0 && node.nodeLevel > 0) {
                copiedLevel = node.nodeLevel;
                copiedType = node.nodeType;
            } else if (copyMode && copiedLevel > 0) {
                send(SET_NODE, starId, selectedX, selectedY, copiedLevel, copiedType);
            }
            rebuildButtons();
        } else if (button instanceof DysonNodeButtonDummy) {
            DysonNodeButtonDummy choice = (DysonNodeButtonDummy) button;
            if (button.id > TYPE_BUTTON) {
                plannedLevel = choice.nodeLevel;
                rebuildButtons();
            } else {
                send(SET_NODE, starId, choice.nodeX, choice.nodeY, choice.nodeLevel, choice.nodeType);
            }
        } else if (button.id == CREATE_BUTTON) {
            send(CREATE, starId, -1, -1, DysonProjects.FIRST_SIZE, 0);
        } else if (button.id == RETIRE_BUTTON) {
            send(confirmation == 0 ? ARM_RETIRE : RETIRE, starId, -1, -1, 0, 0);
        } else if (button.id == COPY_BUTTON) {
            copyMode = !copyMode;
            copiedLevel = copiedType = plannedLevel = 0;
            rebuildButtons();
        } else if (button.id == CLEAR_BUTTON) {
            send(CLEAR_NODE, starId, selectedX, selectedY, 0, 0);
        }
        return true;
    }

    @Override public boolean onNoButtonPressed() {
        clearSelection();
        rebuildButtons();
        return true;
    }

    private void clearSelection() {
        selectedX = selectedY = -1;
        plannedLevel = 0;
    }

    private void send(DysonProjects.Operation operation, int target, int x, int y, int level, int type) {
        pendingTicks = 100;
        DysonMonitorNetwork.request(new DysonMonitorNetwork.Request(inventorySlots.windowId, session, target, revision,
                operation, x, y, level, type, confirmation));
        rebuildButtons();
    }
}
