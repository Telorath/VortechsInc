package com.vortechsinc.client;

import com.vortechsinc.equipment.PowerCells;
import com.vortechsinc.power.BlueIronChargingStationEntity;
import com.vortechsinc.power.BlueIronChargingStationMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class BlueIronChargingStationScreen extends AbstractContainerScreen<BlueIronChargingStationMenu> {
    private final Inventory playerInventory;
    public BlueIronChargingStationScreen(BlueIronChargingStationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, DEFAULT_IMAGE_WIDTH, 192);
        this.playerInventory = inventory;
    }

    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xff363c42);
        graphics.fill(x + 3, y + 3, x + imageWidth - 3, y + imageHeight - 3, 0xffc4c5c2);
        for (int slotIndex = 0; slotIndex < menu.slots.size(); slotIndex++) {
            var slot = menu.getSlot(slotIndex);
            graphics.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xff34393e);
            graphics.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xff8b8b8b);
        }

        int stored = menu.storedEnergy();
        int fill = (imageWidth - 18) * stored / BlueIronChargingStationEntity.CAPACITY;
        graphics.fill(x + 8, y + 86, x + imageWidth - 8, y + 93, 0xff34393e);
        if (fill > 0) graphics.fill(x + 9, y + 87, x + 9 + fill, y + 92, 0xff3f82bd);

        var chargingSlot = menu.getSlot(1);
        ItemStack cell = chargingSlot.getItem();
        int cellBarX = x + chargingSlot.x - 8;
        int cellBarY = y + chargingSlot.y + 20;
        graphics.fill(cellBarX, cellBarY, cellBarX + 32, cellBarY + 5, 0xff34393e);
        if (!cell.isEmpty()) {
            int cellFill = 30 * PowerCells.charge(cell) / Math.max(1, PowerCells.capacity(cell));
            if (cellFill > 0) {
                graphics.fill(cellBarX + 1, cellBarY + 1, cellBarX + 1 + cellFill, cellBarY + 4, 0xff3f82bd);
            }
        }
    }

    @Override protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, title, titleLabelX, titleLabelY, 0xff3c4146, false);
        graphics.text(font, playerInventory.getDisplayName(), inventoryLabelX, inventoryLabelY, 0xff3c4146, false);
        Component status = Component.translatable("screen.vortechsinc.blue_charger." + menu.status());
        graphics.text(font, status, (imageWidth - font.width(status)) / 2, 56, 0xff3c4146, false);
        graphics.text(font, Component.translatable("screen.vortechsinc.blue_charger.energy", menu.storedEnergy(),
                BlueIronChargingStationEntity.CAPACITY), 8, 74, 0xff3c4146, false);
    }
}
