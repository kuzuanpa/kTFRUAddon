package cn.kuzuanpa.ktfruaddon.client.gui;

import cn.kuzuanpa.ktfruaddon.space.dyson.DysonFlights;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonMonitorNetwork;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import cn.kuzuanpa.ktfruaddon.tile.space.dysonSphere.DysonLaunchStation;
import gregapi.gui.ContainerClient;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.Locale;

import static cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects.Operation.*;

public final class ContainerClientDysonLaunch extends ContainerClient {
    private DysonMonitorNetwork.Snapshot snapshot;
    private int selectedFlight;
    private DysonProjects.Result result = DysonProjects.Result.OK;

    public ContainerClientDysonLaunch(InventoryPlayer inventory, DysonLaunchStation station, int id) {
        super(new ContainerCommonDysonLaunch(inventory, station, id), "gregtech:textures/gui/chests/3.png");
        ySize = 218;
    }

    public void receive(DysonMonitorNetwork.Snapshot message) {
        if (message.window != mContainer.windowId || snapshot != null && message.session != snapshot.session) return;
        snapshot = message;
        if (message.reply) result = message.result;
        refreshButtons();
    }

    @Override public void initGui() {
        super.initGui();
        button(0, 8, 56, 48, "launch.bind");
        button(1, 60, 56, 48, "launch.queue");
        button(2, 112, 56, 56, "launch.collect");
        button(3, 8, 80, 40, "launch.cancel");
        button(4, 52, 80, 37, "launch.auto");
        button(5, 93, 80, 35, "launch.column");
        button(6, 132, 80, 36, "launch.row");
        buttonList.add(new GuiButton(7, guiLeft + 148, guiTop + 103, 20, 16, ">"));
        refreshButtons();
    }

    private void button(int id, int x, int y, int width, String key) {
        buttonList.add(new GuiButton(id, guiLeft + x, guiTop + y, width, 20, label(key)));
    }

    private void refreshButtons() {
        for (Object item : buttonList) {
            GuiButton button = (GuiButton) item;
            NBTTagCompound tag = snapshot == null ? new NBTTagCompound() : snapshot.project;
            boolean bound = tag.getBoolean("bound");
            NBTTagCompound flight = flight(tag);
            button.enabled = snapshot != null && snapshot.canPlan && !tag.getBoolean("locked") && (button.id == 0 || bound);
            if (button.id == 3) button.enabled &= flight.hasKey("id") && flight.getByte("state") <= 1;
            if (button.id == 4) button.displayString = label(tag.getBoolean("auto") ? "launch.auto_on" : "launch.auto");
            if (button.id == 5) button.displayString = label("launch.column", tag.getInteger("column"));
            if (button.id == 6) button.displayString = label("launch.row", tag.getInteger("row"));
            if (button.id == 7) button.visible = button.enabled = tag.getTagList("activeFlights", 10).tagCount() > 1;
        }
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (!button.enabled || snapshot == null) return;
        NBTTagCompound tag = snapshot.project;
        int x = tag.getInteger("column"), y = tag.getInteger("row");
        boolean automatic = tag.getBoolean("auto");
        DysonProjects.Operation operation;
        switch (button.id) {
            case 0: operation = BIND; break;
            case 1: operation = QUEUE; break;
            case 2: operation = COLLECT; break;
            case 3: operation = CANCEL; break;
            case 4: operation = CONFIGURE; automatic = !automatic; break;
            case 5: operation = CONFIGURE; x = (x + 1) % DysonProjects.orbitWidth(); break;
            case 6: operation = CONFIGURE; y = (y + 1) % DysonProjects.orbitHeight(); break;
            case 7:
                selectedFlight = (selectedFlight + 1) % tag.getTagList("activeFlights", 10).tagCount();
                refreshButtons();
                return;
            default: return;
        }
        DysonMonitorNetwork.request(new DysonMonitorNetwork.Request(mContainer.windowId, snapshot.session, snapshot.starId,
                snapshot.revision, operation, x, y, automatic ? 1 : 0, 0, flight(tag).getLong("id")));
    }

    @Override protected void drawGuiContainerBackgroundLayer(float partial, int mouseX, int mouseY) {
        drawRect(guiLeft, guiTop, guiLeft + xSize, guiTop + ySize, 0xff292e38);
        for (int i = 0; i < inventorySlots.inventorySlots.size(); i++) {
            net.minecraft.inventory.Slot slot = (net.minecraft.inventory.Slot) inventorySlots.inventorySlots.get(i);
            int x = guiLeft + slot.xDisplayPosition, y = guiTop + slot.yDisplayPosition;
            drawRect(x - 1, y - 1, x + 17, y + 17, 0xff161a21);
            drawRect(x, y, x + 16, y + 16, 0xff505b6b);
        }
    }

    @Override protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        line(label("launch.title"), 8, 7);
        line(label("launch.payload"), 8, 22);
        line(label("launch.fuel"), 61, 22);
        line(label("launch.output"), 115, 22);
        if (snapshot == null) {
            line(label("syncing"), 8, 105);
            return;
        }
        NBTTagCompound tag = snapshot.project;
        NBTTagCompound flight = flight(tag);
        String status = label(tag.getBoolean("bound") ? "launch.idle" : "launch.unbound");
        if (flight.hasKey("id")) {
            DysonFlights.State state = DysonFlights.State.values()[flight.getByte("state")];
            status = label("launch.flight", flight.getLong("id"), label("flight." + state.name().toLowerCase(Locale.ROOT)));
            if (DysonFlights.constructionCargo(flight.getInteger("cargo"))) {
                status += " · " + label(DysonFlights.cargoLabel(flight.getInteger("cargo")));
            }
            if (state == DysonFlights.State.IN_FLIGHT || state == DysonFlights.State.RETURNING) {
                long seconds = Math.max(0, flight.getLong("due") - tag.getLong("clock") + 19) / 20;
                status += " · " + label("launch.eta", seconds);
            }
        }
        if (!snapshot.canPlan) status = label(snapshot.starId < 0 ? "no_star" : "result.no_permission");
        if (tag.getBoolean("locked")) status = label("result.handoff");
        line(status, 8, 104);
        line(label("launch.progress", tag.getInteger("progress"), DysonFlights.PREPARATION, tag.getLong("energy")), 8, 114);
        if (result != DysonProjects.Result.OK) line(label("result." + result.name().toLowerCase(Locale.ROOT)), 8, 124);
    }

    private NBTTagCompound flight(NBTTagCompound tag) {
        NBTTagList active = tag.getTagList("activeFlights", 10);
        if (active.tagCount() == 0) return tag.getCompoundTag("flight");
        selectedFlight = Math.min(selectedFlight, active.tagCount() - 1);
        return active.getCompoundTagAt(selectedFlight);
    }

    private void line(String text, int x, int y) {fontRendererObj.drawString(fontRendererObj.trimStringToWidth(text, xSize - x - 5), x, y, 0xe5eaf2);}
    private static String label(String key, Object... args) {return I18n.format("ktfru.dyson." + key, args);}
}
