package cn.kuzuanpa.ktfruaddon.client.gui;

import cn.kuzuanpa.ktfruaddon.space.dyson.DysonMonitorNetwork;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere.DysonNodeStation;
import gregapi.gui.ContainerClient;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.Locale;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.Operation.*;

public final class ContainerClientDysonNodeStation extends ContainerClient {
    private final boolean assembly;
    private DysonMonitorNetwork.Snapshot snapshot;
    private DysonProjects.Result result = DysonProjects.Result.OK;
    private NBTTagList nodes = new NBTTagList();
    private int selection = -1;

    public ContainerClientDysonNodeStation(InventoryPlayer inventory, DysonNodeStation station, int id) {
        super(new ContainerCommonDysonNodeStation(inventory, station, id), "gregtech:textures/gui/chests/3.png");
        assembly = station.isAssembly();
        xSize = 256;
        ySize = 188;
    }

    public void receive(DysonMonitorNetwork.Snapshot message) {
        if (message.window != mContainer.windowId || snapshot != null && message.session != snapshot.session) return;
        snapshot = message;
        if (message.reply) result = message.result;
        nodes = new NBTTagList();
        NBTTagList all = message.project.getTagList("nodes", 10);
        int first = -1;
        boolean selected = false;
        for (int i = 0; i < all.tagCount(); i++) {
            NBTTagCompound node = all.getCompoundTagAt(i);
            if (assembly ? !node.getBoolean("accepted") : !node.getBoolean("open")) continue;
            nodes.appendTag(node);
            int key = key(node);
            if (first < 0) first = key;
            if (key == selection) selected = true;
        }
        if (!selected) selection = first;
        updateButtons();
    }

    @Override public void initGui() {
        super.initGui();
        button(0, 8, 112, 54, label("launch.bind"));
        button(1, 71, 34, 22, "<");
        button(2, 163, 34, 22, ">");
        button(3, 67, 112, 81, label(assembly ? "assembly.resume" : "dock.depart"));
        if (assembly) {
            button(4, 153, 112, 95, label("assembly.toggle"));
            button(5, 8, 140, 112, label("assembly.maintain"));
            button(6, 128, 140, 120, label("assembly.repair"));
        }
        updateButtons();
    }

    private void button(int id, int x, int y, int width, String caption) {
        buttonList.add(new GuiButton(id, guiLeft + x, guiTop + y, width, 20, caption));
    }

    private void updateButtons() {
        boolean allowed = snapshot != null && snapshot.canPlan;
        boolean bound = allowed && snapshot.project.getBoolean("bound");
        for (Object entry : buttonList) {
            GuiButton button = (GuiButton) entry;
            switch (button.id) {
                case 0: button.enabled = allowed; break;
                case 1:
                case 2: button.enabled = nodes.tagCount() > 1; break;
                case 3:
                    button.visible = !assembly || bound && snapshot.project.getBoolean("canResume");
                    button.enabled = bound && button.visible && (assembly || selection >= 0);
                    break;
                case 5:
                case 6: button.enabled = bound && selection >= 0 && snapshot.project.getBoolean("operations"); break;
                case 4: button.enabled = bound && selection >= 0; break;
                default: break;
            }
        }
    }

    private int selectedIndex() {
        for (int i = 0; i < nodes.tagCount(); i++) if (key(nodes.getCompoundTagAt(i)) == selection) return i;
        return -1;
    }

    private NBTTagCompound selectedNode() {
        int index = selectedIndex();
        return index < 0 ? new NBTTagCompound() : nodes.getCompoundTagAt(index);
    }
    private static int key(NBTTagCompound node) {return node.getInteger("y") * DysonProjects.nodeWidth() + node.getInteger("x");}

    @Override protected void actionPerformed(GuiButton button) {
        if (!button.enabled || snapshot == null) return;
        if (button.id == 1 || button.id == 2) {
            int next = Math.floorMod(selectedIndex() + (button.id == 1 ? -1 : 1), nodes.tagCount());
            selection = key(nodes.getCompoundTagAt(next));
            updateButtons();
            return;
        }
        DysonProjects.Operation operation = button.id == 0 ? BIND : button.id == 4 ? TOGGLE_NODE : button.id == 5 ? MAINTAIN : button.id == 6 ? REPAIR : assembly ? RESUME_ASSEMBLY : DEPART;
        NBTTagCompound node = operation == TOGGLE_NODE || operation == DEPART || operation == MAINTAIN || operation == REPAIR ? selectedNode() : new NBTTagCompound();
        DysonMonitorNetwork.request(new DysonMonitorNetwork.Request(mContainer.windowId, snapshot.session, snapshot.starId,
                snapshot.revision, operation, node.getInteger("x"), node.getInteger("y"), 0, 0, 0));
    }

    @Override protected void drawGuiContainerBackgroundLayer(float partial, int mouseX, int mouseY) {
        drawRect(guiLeft, guiTop, guiLeft + xSize, guiTop + ySize, 0xff292e38);
    }

    @Override protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        line(label(assembly ? "assembly.title" : "dock.title"), 8, 8);
        if (snapshot == null) {
            line(label("syncing"), 8, 22);
            return;
        }
        line(label("star_id", snapshot.starId), 8, 22);
        NBTTagCompound node = selectedNode();
        String state;
        if (selection < 0) state = assembly ? "" : label("dock.no_platforms");
        else {
            line(label("node", node.getInteger("x"), node.getInteger("y")), 99, 39);
            String key = node.getBoolean("running") ? "online" : node.getBoolean("open") ? "offline" : "damaged";
            state = label("assembly." + key) + " · " + label("assembly.collected", node.getDouble("sails"));
        }
        line(state, 8, 58);
        if (assembly && selection >= 0) line(label("assembly.thermal", node.getDouble("temperature"), node.getLong("maintenanceLeft") / 20), 8, 170);
        if (assembly) {
            NBTTagCompound project = snapshot.project;
            line(assemblyStatus(project), 8, 70);
            line(label("assembly.stock", project.getLong("structureParts"), project.getLong("prefabs"), project.getLong("maintenancePacks")), 8, 80);
            line(label("assembly.energy", project.getLong("energy")), 8, 90);
        }
        if (result != DysonProjects.Result.OK) {
            line(label("result." + result.name().toLowerCase(Locale.ROOT)), 8, 99);
        }
    }

    private String assemblyStatus(NBTTagCompound project) {
        if (!project.getBoolean("bound")) return label("launch.unbound");
        if (!project.hasKey("assemblyNode")) return label("assembly.no_pending");
        int index = project.getInteger("assemblyNode");
        NBTTagList blueprints = project.getTagList("nodes", 10);
        for (int i = 0; i < blueprints.tagCount(); i++) {
            NBTTagCompound node = blueprints.getCompoundTagAt(i);
            if (key(node) != index) continue;
            String position = label("node", node.getInteger("x"), node.getInteger("y"));
            if (node.hasKey("progress")) {
                return position + " · " + label("assembly.progress", node.getInteger("progress"), node.getInteger("total"));
            }
            return position + " · " + label("assembly.cost", node.getInteger("cost"));
        }
        return label("assembly.no_pending");
    }

    private void line(String value, int x, int y) {
        fontRendererObj.drawString(fontRendererObj.trimStringToWidth(value, xSize - x - 8), x, y, 0xe5eaf2);
    }

    private static String label(String key, Object... values) {return I18n.format("ktfru.dyson." + key, values);}
}
