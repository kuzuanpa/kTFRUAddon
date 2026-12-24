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
import cn.kuzuanpa.ktfruaddon.client.gui.button.DysonSphere.StarButton;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonFlights;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonMonitorNetwork;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere.DysonSphereConsole;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.AdvancedModelLoader;
import net.minecraftforge.client.model.IModelCustom;
import org.lwjgl.input.Mouse;
import zmaster587.advancedRocketry.api.dimension.solar.StellarBody;
import zmaster587.advancedRocketry.api.stations.DysonCloud;
import zmaster587.advancedRocketry.api.stations.DysonSphere;
import zmaster587.advancedRocketry.client.render.planet.DysonSkyRenderer;
import zmaster587.advancedRocketry.dimension.DimensionManager;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.Operation.*;
import static org.lwjgl.opengl.GL11.*;

@SideOnly(Side.CLIENT)
public class ContainerClientDysonSphereConsole extends ContainerClientbase implements IHiddenNei {
    private static final ResourceLocation STAR_MODEL = texture("models/DysonSphere/star.obj");
    private static final ResourceLocation STAR_TEXTURE = texture("textures/specialRend/DysonSphere/star.png");
    private static final ResourceLocation STAR_LIGHT = texture("textures/gui/DysonSphere/starLight.png");
    private static final int CREATE_BUTTON = -1, RETIRE_BUTTON = -2, COPY_BUTTON = -3, CLEAR_BUTTON = -4;
    private static final int BIND_BUTTON = -5, RESUME_BUTTON = -6, TOGGLE_BUTTON = -7, REPAIR_BUTTON = -8;
    private static final int BACK_BUTTON = -9, LEVEL_BUTTON = -10, TYPE_BUTTON = -20, SIZE_BUTTON = -30;
    private static final int PRIORITY_BUTTON = -40, CANCEL_REPAIR_BUTTON = -41, RETIRE_NODE_BUTTON = -42;
    private static final int CONFIRM_NODE_BUTTON = -43, CANCEL_RETIRE_BUTTON = -44;
    private static final int STAR_WIDTH = 64, HEADER_HEIGHT = 22, FOOTER_HEIGHT = 24;
    private static final int CHOICE_TITLE_HEIGHT = 14, CHOICE_ICON_SIZE = 16, CHOICE_GAP = 2;
    private static final int CHOICE_CLEAR_OFFSET = 3, ACTION_HEIGHT = 20;
    private static final int PANEL_INSET = 5;
    private static final int TEXT = 0xE5E5E5;
    private static final float PREVIEW_RADIUS = 50f, PREVIEW_SPACING = 0.4f;
    private static IModelCustom starModel;

    private final List<Integer> starIds = new ArrayList<>();
    private final NumberFormat integers = NumberFormat.getIntegerInstance();
    private DysonSphere sphere;
    private NBTTagCompound summary = new NBTTagCompound();
    private DysonCloud cloud;
    private int starId = -1;
    private long session, revision, confirmation;
    private boolean canPlan, canRetire, copyMode;
    private int pendingTicks;
    private DysonProjects.Result result = DysonProjects.Result.OK;

    private int selectedX = -1, selectedY = -1, plannedLevel;
    private byte plannedSize = DysonProjects.FIRST_SIZE;
    private int copiedLevel, copiedType;
    private int panX, panY, starScroll;
    private boolean gridClipped;
    private final TextScroll overviewScroll = new TextScroll(), nodeScroll = new TextScroll();
    private float rotation;

    public ContainerClientDysonSphereConsole(InventoryPlayer inventory, DysonSphereConsole console, int guiId) {
        super(new ContainerCommonDysonSphereConsole(inventory, console, guiId), DysonMachineGui.BACKGROUND);
    }

    public static void invalidateStarModel() {starModel = null;}

    private static ResourceLocation texture(String path) {return new ResourceLocation("ktfruaddon", path);}
    private static String label(String key, Object... args) {return I18n.format("ktfru.dyson." + key, args);}
    private int plannerX() {return width * 57 / 100;}
    private int bodyBottom() {return height - FOOTER_HEIGHT;}
    private int previewBottom() {return (HEADER_HEIGHT + bodyBottom()) / 2;}
    private int overviewTop() {return previewBottom() + 5;}
    private int overviewBottom() {return bodyBottom() - (assemblyAction() == 0 ? 5 : 27);}
    private int gridTop() {return HEADER_HEIGHT + 2;}
    private int sizeRowTop() {return gridTop() + PANEL_INSET + lineHeight() + 3;}
    private int sizeDetailsTop() {return sizeRowTop() + ACTION_HEIGHT + PANEL_INSET;}
    private int gridBottom() {
        return gridTop() + Math.max(64, Math.min(112, (bodyBottom() - HEADER_HEIGHT) / 3));
    }
    private int actionRowTop() {return bodyBottom() - ACTION_HEIGHT - 3;}
    private int nodeActionTop() {return actionRowTop() - ACTION_HEIGHT - 3;}
    private int choiceHeight() {return CHOICE_ICON_SIZE + CHOICE_GAP + fontRendererObj.FONT_HEIGHT;}
    private int choiceTop() {
        int typeRows = DysonSphere.NODE_TYPE_COUNT / typeColumns(width - plannerX() - 2 * PANEL_INSET);
        int typeHeight = typeRows * choiceHeight() + (typeRows - 1) * CHOICE_GAP;
        int levelHeight = choiceHeight() + CHOICE_CLEAR_OFFSET + ACTION_HEIGHT;
        return actionRowTop() - 3 - CHOICE_TITLE_HEIGHT - Math.max(typeHeight, levelHeight);
    }
    private boolean canClearBlueprint() {
        return plannedLevel == 0 && sphere.getNodeLevel(selectedX, selectedY) > 0;
    }
    private int nodeDetailsTop() {return gridBottom() + PANEL_INSET;}
    private int nodeDetailsTextTop() {return nodeDetailsTop() + lineHeight();}
    private int nodeDetailsBottom() {
        if (!canPlan) return bodyBottom() - PANEL_INSET;
        if (canChooseBlueprint()) return choiceTop() - 3;
        return (nodeAction() == 0 ? actionRowTop() : nodeActionTop()) - 3;
    }
    private int lineHeight() {return fontRendererObj.FONT_HEIGHT + 3;}
    private String number(double value) {return integers.format(Math.round(value));}
    private String sizeLabel(byte size) {
        return label("size.grid", size, DysonSphere.lengthXFromSize[size], DysonSphere.lengthYFromSize[size]);
    }

    @Override public void initGui() {
        super.initGui();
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
        boolean changedConfirmation = confirmation != message.confirmation;
        confirmation = message.confirmation;
        if (changedConfirmation) {
            nodeScroll.row = 0;
            if (confirmation == 0 && !message.reply) result = DysonProjects.Result.STALE;
        }
        if (message.reply) {
            result = message.result;
            pendingTicks = 0;
        }
        int previousSize = sphere == null ? -1 : sphere.size;
        if (changedProject || !message.project.getCompoundTag("sphere").equals(summary.getCompoundTag("sphere"))) {
            sphere = message.project.hasKey("sphere") ? new DysonSphere().readFromNBT(message.project.getCompoundTag("sphere")) : null;
        }
        NBTTagCompound cloudTag = message.project.getCompoundTag("cloud");
        if (changedStar || !cloudTag.equals(summary.getCompoundTag("cloud"))) {
            DysonSkyRenderer.releasePreview(cloud);
            cloud = message.project.hasKey("cloud") ? new DysonCloud().readFromNBT(cloudTag) : null;
        }
        NBTTagCompound oldAssembly = summary.getCompoundTag("assembly");
        NBTTagCompound newAssembly = message.project.getCompoundTag("assembly");
        boolean changedControls = oldAssembly.getBoolean("bound") != newAssembly.getBoolean("bound")
                || oldAssembly.getBoolean("local") != newAssembly.getBoolean("local")
                || oldAssembly.getBoolean("canResume") != newAssembly.getBoolean("canResume")
                || oldAssembly.getBoolean("operations") != newAssembly.getBoolean("operations")
                || !summary.getCompoundTag("retirement").equals(message.project.getCompoundTag("retirement"))
                || summary.getInteger("maxNodeType") != message.project.getInteger("maxNodeType");
        summary = message.project;
        if (changedStar) plannedSize = DysonProjects.FIRST_SIZE;
        if (changedStar || previousSize != (sphere == null ? -1 : sphere.size)) {
            overviewScroll.row = 0;
            panX = panY = 0;
            copyMode = false;
            clearSelection();
        }
        if (!canPlan) plannedLevel = 0;
        if (refreshStars() || changedProject || changedAccess || changedControls || changedConfirmation || message.reply) rebuildButtons();
    }

    @Override public void onGuiClosed() {
        DysonSkyRenderer.releasePreview(cloud);
        super.onGuiClosed();
    }

    @Override protected void drawGuiContainerForegroundLayer2(int x, int y) {}

    @Override public void drawDefaultBackground() {
        drawRect(0, 0, width, height, 0x80101010);
    }

    @Override protected void drawGuiContainerBackgroundLayer2(float partial, int mouseX, int mouseY) {
        drawRect(STAR_WIDTH, HEADER_HEIGHT, plannerX(), bodyBottom(), 0x30222222);
        drawRect(plannerX(), HEADER_HEIGHT, width, bodyBottom(), 0x40282828);
        drawRect(0, 0, width, HEADER_HEIGHT - 1, 0x40222222);
        drawRect(STAR_WIDTH, bodyBottom(), width, height, 0x40222222);
        drawString(fontRendererObj, fit(label("console.title"), plannerX() - 16), 8, 7, 0xFFFFFF);
        StellarBody star = DimensionManager.getInstance().getStar(starId);
        if (session == 0 || star == null) {
            drawCenteredString(fontRendererObj, label(session == 0 ? "syncing" : "no_star"), (width + STAR_WIDTH) / 2, height / 2, 0xFFFFFF);
            return;
        }

        String starName = fit(star.getName() + " · " + label("star_id", starId), width - plannerX() - 16);
        drawString(fontRendererObj, starName, width - 8 - fontRendererObj.getStringWidth(starName), 7, TEXT);
        drawPreview(star);
        drawRect(STAR_WIDTH + PANEL_INSET, previewBottom(), plannerX() - PANEL_INSET, previewBottom() + 1, 0x607F7F7F);
        drawTextPanel(overviewLines(), STAR_WIDTH, overviewTop(), plannerX(), overviewBottom(), overviewScroll);
        if (reviewing()) {
            drawTextPanel(retirementLines(), plannerX(), gridTop() + PANEL_INSET, width, actionRowTop() - 3, nodeScroll);
        } else if (sphere != null) {
            drawRect(plannerX() + PANEL_INSET, gridBottom() + 2, width - PANEL_INSET, gridBottom() + 3, 0x607F7F7F);
            drawNodeDetails();
        }
        if (!reviewing()) drawPlannerLabels();

        List<String> footer = wrap(status(), width - STAR_WIDTH - 16);
        int y = bodyBottom() + 3;
        for (String line : footer) {
            if (y + fontRendererObj.FONT_HEIGHT > height) break;
            drawString(fontRendererObj, line, STAR_WIDTH + 7, y, TEXT);
            y += lineHeight();
        }
    }

    private String status() {
        if (pendingTicks > 0) return label("syncing");
        if (reviewing()) {
            NBTTagCompound review = summary.getCompoundTag("retirement");
            if (review.getInteger("passages") > 0) return label("retirement.passages", review.getInteger("passages"));
            return label(review.getBoolean("handoff") ? "result.handoff" : "retirement.review");
        }
        if (result != DysonProjects.Result.OK) return label("result." + result.name().toLowerCase(Locale.ROOT));
        String access = canPlan ? "" : label("read_only");
        return sphere != null && gridClipped ? (access + " " + label("size.pan")).trim() : access;
    }

    private List<String> overviewLines() {
        long lifetimeMillis = summary.getLong("sailLifetimeMillis");
        long minutes = Math.round(lifetimeMillis / 60_000.0);
        String lifetime;
        if (lifetimeMillis < 60_000) lifetime = label("sails.seconds", Math.round(lifetimeMillis / 1000.0));
        else if (minutes < 60) lifetime = label("sails.minutes", minutes);
        else if (minutes % 60 == 0) lifetime = label("sails.hours", minutes / 60);
        else lifetime = label("sails.hours_minutes", minutes / 60, minutes % 60);
        List<String> readings = new ArrayList<>();
        if (sphere != null) readings.add(sizeLabel(sphere.size));
        readings.add(label("sails.lifetime", lifetime));
        readings.add(label("sails.integrated"));
        readings.add(label("ops.power", number(summary.getDouble("generatedEU"))));
        readings.add(label("ops.waste", number(summary.getDouble("wasteHeat"))));
        readings.add(label("ops.stored", number(summary.getDouble("storedHeat"))));
        readings.add(label("ops.total_light", number(summary.getDouble("totalLight"))));
        if (summary.hasKey("localLU")) {
            readings.add("");
            readings.add(label("ops.local_light", number(summary.getDouble("localLU"))));
            readings.add(label("ops.remote_light", number(summary.getDouble("remoteLU"))));
            readings.add(label("ops.link_loss", number(summary.getDouble("linkLoss"))));
        }
        return readings;
    }

    private NBTTagCompound selectedNode() {
        NBTTagList nodes = summary.getTagList("nodes", 10);
        for (int i = 0; i < nodes.tagCount(); i++) {
            NBTTagCompound node = nodes.getCompoundTagAt(i);
            if (node.getInteger("x") == selectedX && node.getInteger("y") == selectedY) return node;
        }
        return new NBTTagCompound();
    }

    private int assemblyAction() {
        NBTTagCompound assembly = summary.getCompoundTag("assembly");
        if (!canPlan || sphere == null || !assembly.getBoolean("local")) return 0;
        if (!assembly.getBoolean("bound")) return BIND_BUTTON;
        return assembly.getBoolean("canResume") ? RESUME_BUTTON : 0;
    }

    private int nodeAction() {
        NBTTagCompound assembly = summary.getCompoundTag("assembly");
        if (!canPlan || selectedX < 0 || copyMode || !assembly.getBoolean("bound")) return 0;
        NBTTagCompound node = selectedNode();
        if (!node.getBoolean("accepted") || node.getBoolean("repairing") || node.getBoolean("retiring")) return 0;
        if (node.getBoolean("open")) return TOGGLE_BUTTON;
        if (!assembly.getBoolean("operations")) return 0;
        return node.getBoolean("repairQueued") ? CANCEL_REPAIR_BUTTON : REPAIR_BUTTON;
    }

    private boolean reviewing() {return confirmation != 0 && summary.hasKey("retirement");}

    private List<String> retirementLines() {
        NBTTagCompound review = summary.getCompoundTag("retirement");
        List<String> lines = new ArrayList<>();
        lines.add(label("retirement.title", review.getInteger("x"), review.getInteger("y")));
        lines.add(label("retirement.build", number(review.getInteger("builtParts"))));
        lines.add(label("retirement.repairs", number(review.getLong("repairParts")), number(review.getInteger("repairs"))));
        lines.add(label("retirement.salvage", number(review.getInteger("salvage"))));
        lines.add(label("retirement.sails", number(review.getDouble("sails"))));
        lines.add(label("retirement.energy", number(review.getLong("dismantleEU"))));
        lines.add(label("retirement.warning"));
        NBTTagList flights = review.getTagList("flights", 10);
        lines.add(label("retirement.flights", flights.tagCount()));
        for (int i = 0; i < flights.tagCount(); i++) {
            NBTTagCompound flight = flights.getCompoundTagAt(i);
            DysonFlights.State state = DysonFlights.State.values()[flight.getByte("state")];
            lines.add(label("launch.flight", flight.getLong("id"), label("flight." + state.name().toLowerCase(Locale.ROOT)))
                    + " · " + label(DysonFlights.cargoLabel(flight.getInteger("cargo"))) + " × " + flight.getInteger("count"));
        }
        return lines;
    }

    private List<String> nodeDetails() {
        List<String> lines = new ArrayList<>();
        if (selectedX >= 0) describeSelectedNode(lines);
        else describeAssembly(lines);
        return lines;
    }

    private String nodeDetailsTitle() {
        return label(selectedX >= 0 ? "node.current" : "node.building");
    }

    private void drawNodeDetails() {
        int top = nodeDetailsTop(), bottom = nodeDetailsBottom();
        if (top + fontRendererObj.FONT_HEIGHT > bottom) return;
        int left = plannerX() + PANEL_INSET, right = width - PANEL_INSET;
        NBTTagCompound assembly = summary.getCompoundTag("assembly");
        if (selectedX >= 0 || assembly.hasKey("x")) {
            int x = selectedX >= 0 ? selectedX : assembly.getInteger("x");
            int y = selectedX >= 0 ? selectedY : assembly.getInteger("y");
            String coordinates = "(" + x + ", " + y + ")";
            int coordinateWidth = fontRendererObj.getStringWidth(coordinates);
            drawString(fontRendererObj, coordinates, right - coordinateWidth, top, TEXT);
            right -= coordinateWidth + PANEL_INSET;
        }
        drawString(fontRendererObj, fit(nodeDetailsTitle(), right - left), left, top, 0xFFFFFF);
        drawTextPanel(nodeDetails(), plannerX(), nodeDetailsTextTop(), width, bottom, nodeScroll);
    }

    private void drawTextPanel(List<String> lines, int left, int top, int right, int bottom, TextScroll scroll) {
        int x = left + PANEL_INSET;
        int textWidth = right - x - 9;
        int visible = Math.max(0, (bottom - top) / lineHeight());
        scroll.max = 0;
        if (visible == 0 || textWidth <= 0) return;
        List<String> wrapped = new ArrayList<>();
        for (String line : lines) wrapped.addAll(wrap(line, textWidth));
        scroll.max = Math.max(0, wrapped.size() - visible);
        scroll.row = Math.min(scroll.row, scroll.max);
        for (int row = 0; row < visible && scroll.row + row < wrapped.size(); row++) {
            drawString(fontRendererObj, wrapped.get(scroll.row + row), x, top + row * lineHeight(), TEXT);
        }
        if (scroll.max > 0) {
            int bar = Math.max(4, (bottom - top) * visible / wrapped.size());
            int start = top + (bottom - top - bar) * scroll.row / scroll.max;
            drawRect(right - 6, top, right - 3, bottom, 0x60404040);
            drawRect(right - 6, start, right - 3, start + bar, 0xA0C8C8C8);
        }
    }

    private static final class TextScroll {
        int row, max;

        void move(int wheel) {row = Math.max(0, Math.min(max, row - Integer.signum(wheel)));}
    }
    private void describeSelectedNode(List<String> lines) {
        NBTTagCompound node = selectedNode();
        if (!node.hasKey("level")) {
            lines.add(label("node.vacant", DysonSphere.getMinimumDysonSphereNodeLevel(sphere.size, selectedX, selectedY)));
            return;
        }

        int level = node.getInteger("level"), type = node.getInteger("type");
        lines.add(label("node.type_level", label("node.type." + type), level));
        if (node.getBoolean("retiring")) {
            lines.add(label("retirement.progress", number(node.getInteger("progress")), number(node.getInteger("total"))));
            return;
        }
        lines.add(label("node.role." + type));
        if (node.getBoolean("repairing") || (node.hasKey("progress") && !node.getBoolean("accepted"))) {
            lines.add(label("assembly.progress", number(node.getInteger("progress")), number(node.getInteger("total"))));
        } else if (!node.getBoolean("accepted")) {
            lines.add(label("assembly.cost", number(node.getInteger("cost"))));
        }
        if (!node.getBoolean("accepted")) return;
        String state = node.getBoolean("repairing") ? "repairing" : node.getBoolean("repairQueued") ? "queued" : node.getBoolean("running") ? "online"
                : node.getBoolean("open") ? "offline" : "damaged";
        lines.add(label("assembly." + state));
        lines.add(label("assembly.priority." + node.getInteger("priority")));
        if (node.getBoolean("overheated")) lines.add(label("node.overheated"));
        lines.add(label("node.sails", number(node.getDouble("sails")), number(level * DysonProjects.SAILS_PER_LEVEL)));
        lines.add(label("node.light", number(node.getDouble("productionLU"))));
        lines.add(label("node.temperature", number(node.getDouble("temperature"))));
        lines.add(label("node.cooling", number(node.getDouble("cooling"))));
        if (type == 2) {
            lines.add(label("ops.residence", node.getLong("suitTicks"), node.getLong("sealedTicks"), node.getInteger("pressure"), node.getDouble("measuredHeat")));
        }
    }

    private void describeAssembly(List<String> lines) {
        NBTTagCompound assembly = summary.getCompoundTag("assembly");
        if (assembly.hasKey("progress")) {
            lines.add(label(assembly.getBoolean("retiring") ? "retirement.progress" : "assembly.progress",
                    number(assembly.getInteger("progress")), number(assembly.getInteger("total"))));
        } else if (assembly.hasKey("repairCost")) {
            lines.add(label("assembly.next_repair", assembly.getInteger("repairCost")));
        } else if (assembly.hasKey("nextCost")) {
            lines.add(label("assembly.next_cost", number(assembly.getInteger("nextCost"))));
        } else {
            lines.add(label("assembly.no_pending"));
        }
        lines.add(label("assembly.stock", number(summary.getLong("structureParts")), number(summary.getLong("prefabs")), number(summary.getLong("maintenancePacks"))));
        if (assembly.getBoolean("local")) lines.add(label("assembly.energy", number(assembly.getLong("energy"))));
        String state = assembly.getString("state");
        switch (state) {
            case "no_cargo":
            case "no_energy": lines.add(label("result." + state)); break;
            case "blocked":
            case "no_world":
            case "unauthorized":
            case "save_pending": lines.add(label("assembly." + state)); break;
            default: break;
        }
    }

    private void drawPlannerLabels() {
        int left = plannerX() + PANEL_INSET, panelWidth = width - left - PANEL_INSET;
        if (sphere == null) {
            drawCenteredString(fontRendererObj, fit(label(canPlan ? "size.choose" : "empty"), panelWidth),
                    left + panelWidth / 2, gridTop() + PANEL_INSET, TEXT);
            if (canPlan) drawTextPanel(Arrays.asList(sizeLabel(plannedSize), label("size.nodes", DysonProjects.nodeCount(plannedSize)),
                    label("size.light", number(DysonProjects.lightPerLevel(plannedSize))), label("size.help")),
                    plannerX(), sizeDetailsTop(), width, actionRowTop() - 3, nodeScroll);
        } else if (canChooseBlueprint()) {
            String title = plannedLevel == 0 ? label("node.choose_level") : label("node.choose_type", plannedLevel);
            int available = panelWidth - (plannedLevel == 0 ? 0 : 18);
            drawString(fontRendererObj, fit(title, available), left, choiceTop() + 3, TEXT);
        }
    }

    private void drawPreview(StellarBody star) {
        int left = STAR_WIDTH + PANEL_INSET, top = HEADER_HEIGHT + 2;
        int previewHeight = previewBottom() - top - 2;
        int previewWidth = plannerX() - PANEL_INSET - left;
        if (previewHeight <= 0 || previewWidth <= 0) return;
        int scaleFactor = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
        glPushAttrib(GL_SCISSOR_BIT | GL_ENABLE_BIT);
        glEnable(GL_SCISSOR_TEST);
        glScissor(left * scaleFactor, Math.max(0, mc.displayHeight - (top + previewHeight) * scaleFactor),
                previewWidth * scaleFactor, previewHeight * scaleFactor);
        glPushMatrix();
        glTranslatef(left + previewWidth / 2f, top + previewHeight / 2f, 0);
        float extent = sphere == null ? 64f : Math.abs(DysonSkyRenderer.nodeScreenY(sphere, PREVIEW_RADIUS, PREVIEW_SPACING, 0)) + 10f;
        float scale = Math.min(previewWidth, previewHeight) / (2 * extent);
        glScalef(scale, scale, 1);
        drawStar(star, 0, 0);
        glPopMatrix();
        glPopAttrib();
    }

    @SuppressWarnings("unchecked")
    private List<String> wrap(String text, int textWidth) {
        return fontRendererObj.listFormattedStringToWidth(text, Math.max(1, textWidth));
    }

    private String fit(String text, int textWidth) {
        if (textWidth <= 0) return "";
        if (fontRendererObj.getStringWidth(text) <= textWidth) return text;
        int ellipsis = fontRendererObj.getStringWidth("...");
        if (textWidth < ellipsis) return fontRendererObj.trimStringToWidth(text, textWidth);
        return fontRendererObj.trimStringToWidth(text, textWidth - ellipsis) + "...";
    }

    private void drawStar(StellarBody star, int x, int y) {
        long renderTime = System.currentTimeMillis();
        boolean selected = sphere != null && selectedY >= 0;
        if (selected) {
            float target = DysonSphere.getNodeLongitude(sphere.size, selectedX, selectedY);
            float delta = ((target - rotation + 540f) % 360f) - 180f;
            rotation = (rotation + delta * 0.2f + 360f) % 360f;
        } else {
            rotation = DysonSkyRenderer.sphereRotation(renderTime, sphere == null ? 0 : sphere.size);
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
    }

    private boolean canChooseBlueprint() {
        return canPlan && selectedX >= 0 && !copyMode && !selectedNode().hasKey("progress");
    }

    private void rebuildButtons() {
        buttonList.clear();
        int visible = Math.max(0, (bodyBottom() - HEADER_HEIGHT - 4) / StarButton.HEIGHT);
        starScroll = Math.max(0, Math.min(starIds.size() - visible, starScroll));
        for (int i = starScroll; i < Math.min(starIds.size(), starScroll + visible); i++) {
            StellarBody star = DimensionManager.getInstance().getStar(starIds.get(i));
            if (star == null) continue;
            int y = HEADER_HEIGHT + 2 + (i - starScroll) * StarButton.HEIGHT;
            StarButton button = new StarButton(i, 0, y, fit(star.getName(), STAR_WIDTH - 8), star.getColor(), star.getId());
            button.enabled = session != 0 && pendingTicks == 0 && star.getId() != starId;
            buttonList.add(button);
        }
        if (session == 0 || starId == -1) return;

        int left = plannerX() + PANEL_INSET, right = width - PANEL_INSET;
        if (sphere == null) {
            if (!canPlan) return;
            int count = DysonSphere.lengthXFromSize.length;
            for (int size = 0; size < count; size++) {
                int x = left + (right - left) * size / count;
                int nextX = left + (right - left) * (size + 1) / count;
                GuiButton choice = new GuiButton(SIZE_BUTTON - size, x, sizeRowTop(), nextX - x - 1, ACTION_HEIGHT, Integer.toString(size));
                choice.enabled = pendingTicks == 0 && size != plannedSize;
                buttonList.add(choice);
            }
            addButton(CREATE_BUTTON, left, actionRowTop(), right - left, "create", plannedSize);
            return;
        }
        int mid = left + (right - left) / 2;
        if (reviewing()) {
            NBTTagCompound review = summary.getCompoundTag("retirement");
            if (review.getInteger("passages") == 0 && !review.getBoolean("handoff")) {
                addButton(CONFIRM_NODE_BUTTON, left, actionRowTop(), mid - left - 1, "confirm");
            }
            addButton(CANCEL_RETIRE_BUTTON, mid + 1, actionRowTop(), right - mid - 1, "retirement.cancel");
            return;
        }
        int assembly = assemblyAction();
        if (assembly != 0) {
            addButton(assembly, STAR_WIDTH + 4, actionRowTop(), plannerX() - STAR_WIDTH - 8,
                    assembly == BIND_BUTTON ? "assembly.bind" : "assembly.resume");
        }

        addGrid(left, right);
        if (!canPlan) return;
        int action = nodeAction();
        boolean operations = action != 0 && summary.getCompoundTag("assembly").getBoolean("operations");
        boolean retireNode = canRetire && operations && action != CANCEL_REPAIR_BUTTON;
        boolean retireBlueprint = canRetire && !summary.getBoolean("hasConstruction");
        addButton(COPY_BUTTON, left, actionRowTop(), retireNode || retireBlueprint ? mid - left - 1 : right - left,
                copyMode ? copiedLevel > 0 ? "paste" : "copy_on" : "copy");
        if (retireNode) addButton(RETIRE_NODE_BUTTON, mid + 1, actionRowTop(), right - mid - 1, "retirement.node");
        if (retireBlueprint) addButton(RETIRE_BUTTON, mid + 1, actionRowTop(), right - mid - 1,
                confirmation == 0 ? "retire" : "confirm");
        if (canChooseBlueprint()) {
            addChoices(left, right);
        } else if (action != 0) {
            NBTTagCompound node = selectedNode();
            String key = action == TOGGLE_BUTTON ? node.getBoolean("running") ? "assembly.stop" : "assembly.start"
                    : action == REPAIR_BUTTON ? "assembly.repair" : "assembly.cancel_repair";
            addButton(action, left, nodeActionTop(), operations ? mid - left - 1 : right - left, key);
            if (operations) addButton(PRIORITY_BUTTON, mid + 1, nodeActionTop(), right - mid - 1,
                    "assembly.priority." + node.getInteger("priority"));
        }
    }

    private void addGrid(int left, int right) {
        int top = gridTop(), bottom = gridBottom();
        int columns = DysonSphere.lengthXFromSize[sphere.size], rows = DysonSphere.lengthYFromSize[sphere.size];
        int gap = Math.max(8, Math.min(14, Math.min((right - left) / columns, (bottom - top) / rows)));
        int maxX = Math.max(0, (columns * gap - (right - left) + 1) / 2);
        int maxY = Math.max(0, (rows * gap - (bottom - top) + 1) / 2);
        gridClipped = maxX > 0 || maxY > 0;
        panX = Math.max(-maxX, Math.min(maxX, panX));
        panY = Math.max(-maxY, Math.min(maxY, panY));
        int baseX = (left + right - (columns - 1) * gap) / 2 + panX - 4;
        int baseY = (top + bottom - (rows - 1) * gap) / 2 + panY - 4;
        for (int y = 0; y < rows; y++) for (int x = 0; x < columns; x++) {
            int buttonX = baseX + x * gap, buttonY = baseY + y * gap;
            if (DysonSphere.getMinimumDysonSphereNodeLevel(sphere.size, x, y) < 1
                    || buttonX < left || buttonX + 8 > right || buttonY < top || buttonY + 8 > bottom) continue;
            buttonList.add(new DysonNodeButton(4096 + DysonSphere.gridIndex(sphere.size, x, y), buttonX, buttonY, x, y,
                    sphere.getNodeLevel(x, y), sphere.getNodeType(x, y), x == selectedX && y == selectedY));
        }
    }

    private void addButton(int id, int x, int y, int w, String key, Object... args) {
        GuiButton button = new GuiButton(id, x, y, w, ACTION_HEIGHT, fit(label(key, args), w - 8));
        button.enabled = pendingTicks == 0;
        buttonList.add(button);
    }

    private int typeColumns(int availableWidth) {
        int slotWidth = availableWidth / DysonSphere.NODE_TYPE_COUNT;
        for (int type = 0; type < DysonSphere.NODE_TYPE_COUNT; type++) {
            if (fontRendererObj.getStringWidth(label("node.type." + type)) + 2 > slotWidth) return 3;
        }
        return DysonSphere.NODE_TYPE_COUNT;
    }

    private void addChoices(int left, int right) {
        int y = choiceTop() + CHOICE_TITLE_HEIGHT;
        if (plannedLevel == 0) {
            int min = DysonSphere.getMinimumDysonSphereNodeLevel(sphere.size, selectedX, selectedY);
            for (int level = 1; level <= 6; level++) {
                int x = left + (right - left) * (level - 1) / 6;
                int nextX = left + (right - left) * level / 6;
                buttonList.add(new NodeChoice(LEVEL_BUTTON - level, x, y, nextX - x, label("node.level_short", level), level, -1, level >= min));
            }
            if (canClearBlueprint()) {
                addButton(CLEAR_BUTTON, left, y + choiceHeight() + CHOICE_CLEAR_OFFSET, right - left, "clear");
            }
        } else {
            GuiButton back = new GuiButton(BACK_BUTTON, right - 16, choiceTop(), 16, 14, "<");
            back.enabled = pendingTicks == 0;
            buttonList.add(back);
            int columns = typeColumns(right - left);
            for (int type = 0; type < DysonSphere.NODE_TYPE_COUNT; type++) {
                int col = type % columns;
                int x = left + (right - left) * col / columns;
                int nextX = left + (right - left) * (col + 1) / columns;
                int rowY = y + (type / columns) * (choiceHeight() + CHOICE_GAP);
                buttonList.add(new NodeChoice(TYPE_BUTTON - type, x, rowY, nextX - x,
                        label("node.type." + type), plannedLevel, type, type <= summary.getInteger("maxNodeType")));
            }
        }
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partial) {
        super.drawScreen(mouseX, mouseY, partial);
        List<String> tooltip = new ArrayList<>();
        for (Object item : buttonList) {
            if (item instanceof NodeChoice && ((NodeChoice) item).contains(mouseX, mouseY)) {
                describeChoice((NodeChoice) item, tooltip);
                break;
            }
        }
        if (tooltip.isEmpty() && mouseX > STAR_WIDTH && mouseY >= bodyBottom()) {
            String message = status();
            if (wrap(message, width - STAR_WIDTH - 16).size() > FOOTER_HEIGHT / lineHeight()) tooltip.add(message);
        }
        if (!tooltip.isEmpty()) {
            List<String> wrapped = new ArrayList<>();
            for (String line : tooltip) wrapped.addAll(wrap(line, Math.min(220, width - 30)));
            drawHoveringText(wrapped, mouseX, mouseY, fontRendererObj);
        }
    }

    private void describeChoice(NodeChoice choice, List<String> tooltip) {
        int level = choice.level, type = choice.type;
        NBTTagList specs = summary.getTagList("nodeTypes", 10);
        if (type < 0) {
            tooltip.add(label("node.level", level));
            NBTTagCompound collector = specs.getCompoundTagAt(0);
            if (collector.hasKey("lightPerLevel")) {
                tooltip.add(label("node.base_light", number(level * collector.getDouble("lightPerLevel"))));
            }
            tooltip.add(label("node.level_help"));
            if (!choice.available) tooltip.add(label("node.minimum", DysonSphere.getMinimumDysonSphereNodeLevel(sphere.size, selectedX, selectedY)));
            return;
        }

        tooltip.add(label("node.type_level", label("node.type." + type), level));
        tooltip.add(label("node.role." + type));
        NBTTagCompound spec = specs.getCompoundTagAt(type);
        int[] cost = spec.getIntArray("structureCosts");
        if (level <= cost.length) {
            tooltip.add(label("assembly.cost", number(cost[level - 1])));
            tooltip.add(label("node.build_cost", number(spec.getLong("buildEU")), number(spec.getInteger("blocks"))));
            double base = level * spec.getDouble("lightPerLevel");
            tooltip.add(label("node.base_light", number(base)));
            int sails = level * DysonProjects.SAILS_PER_LEVEL;
            tooltip.add(label("node.full_light", number(sails), number(base + sails * spec.getDouble("lightPerSail"))));
            tooltip.add(label("node.cooling", number(level * spec.getDouble("coolingPerLevel"))));
            if (spec.hasKey("relayPerLevel")) tooltip.add(label("node.relay", number(level * spec.getDouble("relayPerLevel"))));
        }
        if (!choice.available) tooltip.add(label(type >= 4 ? "node.locked_residence" : "node.locked_operations"));
    }

    private final class NodeChoice extends GuiButton {
        final int level, type;
        final boolean available;

        NodeChoice(int id, int x, int y, int width, String title, int level, int type, boolean available) {
            super(id, x, y, width, choiceHeight(), title);
            this.level = level;
            this.type = type;
            this.available = available;
            enabled = available && pendingTicks == 0;
        }

        @Override public void drawButton(Minecraft mc, int mouseX, int mouseY) {
            if (!visible) return;
            boolean hovered = enabled && contains(mouseX, mouseY);
            float shade = enabled ? 1.0F : 0.6F;
            int center = xPosition + width / 2;
            DysonNodeButton.drawIcon(mc, center - CHOICE_ICON_SIZE / 2, yPosition, CHOICE_ICON_SIZE,
                    level, Math.max(0, type), shade, hovered ? 1.0F : enabled ? 0.9F : 0.5F);
            float scale = Math.min(1.0F, Math.max(1, width - 2) / (float) Math.max(1, mc.fontRenderer.getStringWidth(displayString)));
            glPushMatrix();
            glTranslatef(center, yPosition + CHOICE_ICON_SIZE + CHOICE_GAP, 0);
            glScalef(scale, scale, 1);
            drawCenteredString(mc.fontRenderer, displayString, 0, 0, enabled ? 0xFFFFFF : 0xAAAAAA);
            glPopMatrix();
        }

        boolean contains(int x, int y) {
            return visible && x >= xPosition && x < xPosition + width && y >= yPosition && y < yPosition + height;
        }
    }

    private int guiX(int x) {return x * width / mc.displayWidth;}
    private int guiY(int y) {return height - y * height / mc.displayHeight - 1;}

    @Override public void handleMouseInput() {
        super.handleMouseInput();
        int mouseX = guiX(Mouse.getEventX()), mouseY = guiY(Mouse.getEventY());
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            if (mouseX < STAR_WIDTH && mouseY >= HEADER_HEIGHT && mouseY < bodyBottom()) {
                starScroll -= Integer.signum(wheel);
                rebuildButtons();
            } else if (mouseX >= STAR_WIDTH && mouseX < plannerX() && mouseY >= overviewTop() && mouseY < overviewBottom()) {
                overviewScroll.move(wheel);
            } else if (reviewing() && mouseX >= plannerX() && mouseY >= gridTop() && mouseY < actionRowTop()) {
                nodeScroll.move(wheel);
            } else if (sphere == null && canPlan && mouseX >= plannerX() && mouseY >= sizeDetailsTop() && mouseY < actionRowTop()) {
                nodeScroll.move(wheel);
            } else if (sphere != null && mouseX >= plannerX() && mouseY >= nodeDetailsTextTop() && mouseY < nodeDetailsBottom()) {
                nodeScroll.move(wheel);
            }
        }
        if (!reviewing() && sphere != null && gridClipped && mouseX >= plannerX() && mouseY >= gridTop() && mouseY < gridBottom() && Mouse.isButtonDown(1)) {
            int dx = mouseX - guiX(Mouse.getEventX() - Mouse.getEventDX());
            int dy = mouseY - guiY(Mouse.getEventY() - Mouse.getEventDY());
            if (dx == 0 && dy == 0) return;
            panX += dx;
            panY += dy;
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
            plannedLevel = nodeScroll.row = 0;
            if (copyMode && copiedLevel == 0 && node.nodeLevel > 0) {
                copiedLevel = node.nodeLevel;
                copiedType = node.nodeType;
            } else if (copyMode && copiedLevel > 0) {
                send(SET_NODE, starId, selectedX, selectedY, copiedLevel, copiedType);
            }
            rebuildButtons();
        } else if (button instanceof NodeChoice) {
            NodeChoice choice = (NodeChoice) button;
            if (choice.type < 0) {
                plannedLevel = choice.level;
                rebuildButtons();
            } else {
                plannedLevel = 0;
                send(SET_NODE, starId, selectedX, selectedY, choice.level, choice.type);
            }
        } else if (button.id == BACK_BUTTON) {
            plannedLevel = 0;
            rebuildButtons();
        } else if (sphere == null && DysonSphere.isValidSize(SIZE_BUTTON - button.id)) {
            plannedSize = (byte) (SIZE_BUTTON - button.id);
            nodeScroll.row = 0;
            rebuildButtons();
        } else if (button.id == CREATE_BUTTON) {
            send(CREATE, starId, -1, -1, plannedSize, 0);
        } else if (button.id == RETIRE_BUTTON) {
            send(confirmation == 0 ? ARM_RETIRE : RETIRE, starId, -1, -1, 0, 0);
        } else if (button.id == RETIRE_NODE_BUTTON) {
            send(ARM_RETIRE_NODE, starId, selectedX, selectedY, 0, 0);
        } else if (button.id == CONFIRM_NODE_BUTTON) {
            NBTTagCompound review = summary.getCompoundTag("retirement");
            send(RETIRE_NODE, starId, review.getInteger("x"), review.getInteger("y"), 0, 0);
        } else if (button.id == CANCEL_RETIRE_BUTTON) {
            send(SELECT, starId, -1, -1, 0, 0);
        } else if (button.id == COPY_BUTTON) {
            copyMode = !copyMode;
            copiedLevel = copiedType = plannedLevel = 0;
            rebuildButtons();
        } else if (button.id == CLEAR_BUTTON) {
            send(CLEAR_NODE, starId, selectedX, selectedY, 0, 0);
        } else if (button.id == BIND_BUTTON) {
            send(BIND, starId, -1, -1, 0, 0);
        } else if (button.id == RESUME_BUTTON) {
            send(RESUME_ASSEMBLY, starId, -1, -1, 0, 0);
        } else if (button.id == TOGGLE_BUTTON) {
            send(TOGGLE_NODE, starId, selectedX, selectedY, 0, 0);
        } else if (button.id == REPAIR_BUTTON || button.id == CANCEL_REPAIR_BUTTON) {
            send(button.id == REPAIR_BUTTON ? REPAIR : CANCEL_REPAIR, starId, selectedX, selectedY, 0, 0);
        } else if (button.id == PRIORITY_BUTTON) {
            int priority = selectedNode().getInteger("priority");
            send(SET_PRIORITY, starId, selectedX, selectedY, priority == 1 ? -1 : priority + 1, 0);
        }
        return true;
    }

    @Override public boolean onNoButtonPressed() {
        if (!reviewing() && selectedX >= 0) {
            clearSelection();
            rebuildButtons();
        }
        return true;
    }

    private void clearSelection() {
        selectedX = selectedY = -1;
        plannedLevel = nodeScroll.row = 0;
    }

    private void send(DysonProjects.Operation operation, int target, int x, int y, int level, int type) {
        pendingTicks = 100;
        DysonMonitorNetwork.request(new DysonMonitorNetwork.Request(inventorySlots.windowId, session, target, revision,
                operation, x, y, level, type, confirmation));
        rebuildButtons();
    }
}
