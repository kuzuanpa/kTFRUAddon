package cn.kuzuanpa.ktfruaddon.client.gui;

import cn.kuzuanpa.ktfruaddon.api.client.fx.FxRenderBlockOutline;
import cn.kuzuanpa.ktfruaddon.api.network.PacketManagedStructureReplace;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ContainerManagedStructure;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ContainerManagedStructure.Action;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ContainerManagedStructure.Field;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ManagedStructureManager.Status;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.StatCollector;
import net.minecraft.util.StringUtils;

import org.lwjgl.input.Keyboard;

import java.util.Locale;

import static cn.kuzuanpa.ktfruaddon.api.tile.structure.managed.ContainerManagedStructure.*;

public final class GuiManagedStructure extends GuiContainer {
    private static final int TEXT = 0xffe3ecee;
    private static final int LABEL = 0xffa7bdc2;
    private static final int PANEL = 0xff263136;
    private final ContainerManagedStructure menu;
    private final GuiButton[] buttons = new GuiButton[Action.values().length];
    private String replacement = "", installed = "", coordinates = "", feedback = "";
    private boolean locating;

    public GuiManagedStructure(ContainerManagedStructure menu) {
        super(menu);
        this.menu = menu;
        xSize = 300;
        ySize = 191;
    }

    @Override public void initGui() {
        super.initGui();
        add(Action.BUILD, 181, 29, 108, tr("build"));
        add(Action.NEXT_LAYER, 181, 53, 62, "");
        add(Action.SHRINK, 245, 53, 21, "-");
        add(Action.EXTEND, 268, 53, 21, "+");
        add(Action.PREVIOUS_PORT, 181, 79, 21, "<");
        add(Action.NEXT_PORT, 268, 79, 21, ">");
        add(Action.NEXT_VARIANT, 181, 112, 108, "");
        add(Action.REPLACE, 181, 133, 108, tr("replace"));
        add(Action.DISMANTLE, 181, 154, 108, tr("dismantle"));
        updateButtons();
    }

    private void add(Action action, int x, int y, int width, String text) {
        GuiButton button = new GuiButton(action.ordinal(), guiLeft + x, guiTop + y, width, 18, text);
        buttons[action.ordinal()] = button;
        buttonList.add(button);
    }

    @Override public void updateScreen() {
        super.updateScreen();
        updateButtons();
        ChunkCoordinates target = selectedPart();
        if (target == null) FxRenderBlockOutline.previewManagedPart(null, null, 0);
        else FxRenderBlockOutline.previewManagedPart(mc.theWorld, target, 350);
    }

    private void updateButtons() {
        int flags = menu.get(Field.FLAGS);
        int repeatCount = menu.get(Field.REPEATS);
        boolean working = (flags & WORKING) != 0;
        boolean hasLayer = !working && menu.get(Field.LAYERS) > 0;
        boolean hasPorts = menu.get(Field.PORTS) > 0;
        replacement = itemName(Field.VARIANT_ITEM, Field.VARIANT_META);
        installed = itemName(Field.CURRENT_ITEM, Field.CURRENT_META);
        coordinates = menu.get(Field.PORT) == 0 ? "" : menu.get(Field.X) + ", " + menu.get(Field.Y) + ", " + menu.get(Field.Z);
        int outcome = menu.get(Field.RESULT);
        Status status = outcome <= 0 || outcome > Status.values().length ? null : Status.values()[outcome - 1];
        feedback = status == null ? "" : feedback(status);
        if (!feedback.isEmpty() && menu.get(Field.RESULT_POSITION) != 0) {
            feedback = tr("result_at", feedback, menu.get(Field.RESULT_X), menu.get(Field.RESULT_Y), menu.get(Field.RESULT_Z));
        }

        button(Action.BUILD).enabled = !working && (flags & LINKED) != 0;
        button(Action.BUILD).displayString = tr((flags & BUILT) == 0 ? "build" : "apply");
        button(Action.NEXT_LAYER).displayString = hasLayer ? tr("layer", String.valueOf((char) menu.get(Field.LAYER))) : tr("fixed");
        button(Action.NEXT_LAYER).enabled = hasLayer && menu.get(Field.LAYERS) > 1;
        button(Action.SHRINK).enabled = hasLayer && repeatCount > 0;
        button(Action.EXTEND).enabled = hasLayer && repeatCount < menu.get(Field.MAX_REPEATS);
        button(Action.PREVIOUS_PORT).enabled = hasPorts;
        button(Action.NEXT_PORT).enabled = hasPorts;
        button(Action.NEXT_VARIANT).enabled = menu.get(Field.VARIANTS) > 1;
        button(Action.NEXT_VARIANT).displayString = replacement.isEmpty() ? tr("variant") : fontRendererObj.trimStringToWidth(replacement, 98);
        button(Action.REPLACE).enabled = !replacement.isEmpty() && menu.get(Field.REPLACE_TOKEN) != 0;
        button(Action.DISMANTLE).enabled = (flags & BUILT) != 0;
        button(Action.DISMANTLE).displayString = tr((flags & CONFIRM_DISMANTLE) == 0 ? "dismantle" : "confirm");
    }

    private String feedback(Status status) {
        if (status == Status.INVENTORY_FULL) return tr("stock_full");
        if (status == Status.MISSING_MATERIAL) {
            String needed = itemName(Field.NEEDED_ITEM, Field.NEEDED_META);
            return needed.isEmpty() ? tr("stock_missing") : tr("stock_missing_named", needed);
        }
        if (status == Status.DISMANTLED) return tr("returned", menu.get(Field.RETURNED));
        if (status == Status.INVENTORY_CHANGED) return tr("stock_changed");
        return StatCollector.translateToLocal("ktfru.managed." + status.name().toLowerCase(Locale.ROOT));
    }

    private String itemName(Field itemField, Field metaField) {
        int id = menu.get(itemField);
        Item item = id == 0 ? null : Item.getItemById(id);
        return item == null ? "" : StringUtils.stripControlCodes(new ItemStack(item, 1, menu.get(metaField)).getDisplayName());
    }

    private ChunkCoordinates selectedPart() {
        return menu.get(Field.PORT) == 0 ? null : new ChunkCoordinates(menu.get(Field.X), menu.get(Field.Y), menu.get(Field.Z));
    }

    private boolean locatePart() {
        ChunkCoordinates pos = selectedPart();
        if (pos == null) return false;
        locating = true;
        FxRenderBlockOutline.previewManagedPart(mc.theWorld, pos, 12000);
        mc.thePlayer.closeScreen();
        return true;
    }

    @Override protected void keyTyped(char character, int key) {
        if (key != Keyboard.KEY_V || !locatePart()) super.keyTyped(character, key);
    }

    @Override protected void mouseClicked(int mouseX, int mouseY, int button) {
        int x = mouseX - guiLeft, y = mouseY - guiTop;
        if (button == 0 && x >= 181 && x < 289 && y >= 100 && y < 112 && locatePart()) return;
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override public void onGuiClosed() {
        if (!locating) FxRenderBlockOutline.previewManagedPart(null, null, 0);
        super.onGuiClosed();
    }

    private GuiButton button(Action action) {return buttons[action.ordinal()];}

    @Override protected void actionPerformed(GuiButton button) {
        if (button.id == Action.REPLACE.ordinal()) {
            PacketManagedStructureReplace.send(menu.windowId, menu.get(Field.REPLACE_TOKEN));
        } else {
            mc.playerController.sendEnchantPacket(menu.windowId, button.id);
        }
    }

    @Override protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        panel(0, 0, xSize, ySize, 0xff182023);
        panel(1, 1, xSize - 1, 3, 0xff679eaf);
        panel(7, 7, 174, 81, PANEL);
        panel(7, 83, 174, 174, PANEL);
        panel(177, 7, 293, 174, PANEL);
        panel(7, 177, 293, 187, PANEL);
        for (Object entry : menu.inventorySlots) {
            Slot slot = (Slot) entry;
            int x = slot.xDisplayPosition, y = slot.yDisplayPosition;
            panel(x - 1, y - 1, x + 17, y + 17, 0xff111719);
            panel(x, y, x + 16, y + 16, 0xff49575c);
        }
    }

    private void panel(int left, int top, int right, int bottom, int color) {
        drawRect(guiLeft + left, guiTop + top, guiLeft + right, guiTop + bottom, color);
    }

    @Override protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        fontRendererObj.drawString(tr("materials"), 12, 12, TEXT);
        fontRendererObj.drawString(StatCollector.translateToLocal("container.inventory"), 12, 86, LABEL);
        int flags = menu.get(Field.FLAGS);
        String status = (flags & WORKING) != 0 ? "working" : (flags & FORMED) != 0 ? "formed" : (flags & BUILT) != 0 ? "incomplete"
                : (flags & LINKED) != 0 ? "unbuilt" : "unlinked";
        centered(tr(status), 235, 13, 108, (flags & FORMED) != 0 ? 0xff9ed3a1 : TEXT);
        if (menu.get(Field.LAYERS) > 0) {
            centered(tr("repeats", menu.get(Field.REPEATS), menu.get(Field.MAX_REPEATS)), 235, 71, 108, LABEL);
        }
        String port = menu.get(Field.PORT) == 0 ? tr(menu.get(Field.PORTS) == 0 ? "no_ports" : "choose_port")
                : menu.get(Field.PORT) + " / " + menu.get(Field.PORTS);
        centered(port, 235, 85, 62, LABEL);
        centered(coordinates.isEmpty() ? "" : tr("locate_coordinates", coordinates), 235, 101, 108, 0xffffbd61);
        fontRendererObj.drawString(fontRendererObj.trimStringToWidth(feedback.isEmpty() ? tr("stock_hint") : feedback, 278), 11, 178, LABEL);
    }

    private void centered(String text, int x, int y, int available, int color) {
        String trimmed = fontRendererObj.trimStringToWidth(text, available);
        fontRendererObj.drawString(trimmed, x - fontRendererObj.getStringWidth(trimmed) / 2, y, color);
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);
        int x = mouseX - guiLeft, y = mouseY - guiTop;
        String tooltip = "";
        if (x >= 181 && x < 289 && y >= 79 && y < 100 && menu.get(Field.PORTS) > 0) tooltip = tr("pick_in_world");
        if (x >= 181 && x < 289 && y >= 100 && y < 112 && !coordinates.isEmpty()) tooltip = tr("locate_hint", coordinates);
        if (x >= 181 && x < 289 && y >= 112 && y < 130 && !replacement.isEmpty()) {
            tooltip = tr("port_variant_hint", installed, replacement);
        }
        if (x >= 7 && x < 293 && y >= 177 && y < 187) tooltip = feedback;
        if (!tooltip.isEmpty()) drawHoveringText(fontRendererObj.listFormattedStringToWidth(tooltip, 220), mouseX, mouseY, fontRendererObj);
    }

    private static String tr(String key, Object... arguments) {
        return StatCollector.translateToLocalFormatted("ktfru.managed.gui." + key, arguments);
    }
}
