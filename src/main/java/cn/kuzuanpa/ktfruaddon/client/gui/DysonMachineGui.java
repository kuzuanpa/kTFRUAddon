package cn.kuzuanpa.ktfruaddon.client.gui;

import gregapi.gui.ContainerClient;
import gregapi.gui.ContainerCommon;
import net.minecraft.inventory.Slot;

abstract class DysonMachineGui extends ContainerClient {
    static final String BACKGROUND = "ktfruaddon:textures/gui/maingui.png";

    DysonMachineGui(ContainerCommon container) {
        super(container, BACKGROUND);
    }

    @Override protected void drawGuiContainerBackgroundLayer2(float partial, int mouseX, int mouseY) {
        // Tile the blank area above the inventory, preserving the 176x171 panel's beveled edges.
        drawStrip(0, 0, 6);
        for (int y = 6; y < ySize - 6; y += 80) {
            drawStrip(y, 6, Math.min(80, ySize - 6 - y));
        }
        drawStrip(ySize - 6, 165, 6);
        for (Object entry : inventorySlots.inventorySlots) {
            Slot slot = (Slot) entry;
            drawTexturedModalRect(guiLeft + slot.xDisplayPosition - 1, guiTop + slot.yDisplayPosition - 1, 7, 88, 18, 18);
        }
    }

    private void drawStrip(int y, int v, int height) {
        int left = xSize / 2, right = xSize - left;
        drawTexturedModalRect(guiLeft, guiTop + y, 0, v, left, height);
        drawTexturedModalRect(guiLeft + left, guiTop + y, 176 - right, v, right, height);
    }
}
