package com.vortechsinc.client;

import com.vortechsinc.equipment.DrillMenu;
import com.vortechsinc.equipment.PowerCells;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class DrillScreen extends AbstractContainerScreen<DrillMenu> {
    private static final String LABEL = "screen.vortechsinc.drill.";
    private static final int BAR_X = 8;
    private static final int BAR_Y = 53;
    private static final int BAR_HEIGHT = 6;

    public DrillScreen(DrillMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.fill(0, 0, imageWidth, imageHeight, 0xff363c42);
        graphics.fill(3, 3, imageWidth - 3, imageHeight - 3, 0xffc4c5c2);
        for (var slot : menu.slots) {
            graphics.fill(slot.x - 1, slot.y - 1, slot.x + 17, slot.y + 17, 0xff34393e);
            graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0xff8b8b8b);
        }
        super.extractLabels(graphics, mouseX, mouseY);

        moduleLabel(graphics, "battery", 28);
        moduleLabel(graphics, "motor", 68);
        moduleLabel(graphics, "head", 108);
        moduleLabel(graphics, "arcana", 148);

        ItemStack cell = menu.cell.getItem(0);
        int charge = PowerCells.charge(cell);
        int capacity = Math.max(1, PowerCells.capacity(cell));
        int barWidth = imageWidth - 2 * BAR_X;
        int fill = (barWidth - 2) * charge / capacity;
        graphics.fill(BAR_X, BAR_Y, BAR_X + barWidth, BAR_Y + BAR_HEIGHT, 0xff34393e);
        if (fill > 0) {
            graphics.fill(BAR_X + 1, BAR_Y + 1, BAR_X + 1 + fill, BAR_Y + BAR_HEIGHT - 1, 0xffdb6247);
        }
        int cost = menu.miningCost();
        int status = cell.isEmpty() ? 0 : charge >= cost ? 1 : 2;
        graphics.text(font, Component.translatable(LABEL + status, cost),
                BAR_X, 62, 0xff3c4146, false);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        if (mouseX >= leftPos + BAR_X && mouseX < leftPos + imageWidth - BAR_X
                && mouseY >= topPos + BAR_Y && mouseY < topPos + BAR_Y + BAR_HEIGHT) {
            int charge = PowerCells.charge(menu.cell.getItem(0));
            graphics.setTooltipForNextFrame(font,
                    Component.translatable("tooltip.vortechsinc.charge", charge,
                            Math.max(1, PowerCells.capacity(menu.cell.getItem(0)))), mouseX, mouseY);
        }
    }

    private void moduleLabel(GuiGraphicsExtractor graphics, String key, int centerX) {
        Component label = Component.translatable(LABEL + key);
        graphics.text(font, label, centerX - font.width(label) / 2, 20, 0xff3c4146, false);
    }
}
