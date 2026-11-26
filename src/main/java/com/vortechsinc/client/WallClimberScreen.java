package com.vortechsinc.client;

import com.vortechsinc.equipment.PowerCells;
import com.vortechsinc.equipment.WallClimberMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Client view for the wall climber menu, following the drill menu/screen split. */
public final class WallClimberScreen extends AbstractContainerScreen<WallClimberMenu> {
    private static final String LABEL = "screen.vortechsinc.wall_climber.";
    private static final int BAR_X = 116;
    private static final int BAR_Y = 52;
    private static final int BAR_HEIGHT = 6;
    private static final int BAR_WIDTH = 52;

    public WallClimberScreen(WallClimberMenu menu, Inventory inventory, Component title) {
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

        label(graphics, "upgrade", 52);
        label(graphics, "power_cell", 142);
        int charge = PowerCells.charge(menu.cell.getItem(0));
        int capacity = Math.max(1, PowerCells.capacity(menu.cell.getItem(0)));
        int fill = (BAR_WIDTH - 2) * charge / capacity;
        graphics.fill(BAR_X, BAR_Y, BAR_X + BAR_WIDTH, BAR_Y + BAR_HEIGHT, 0xff34393e);
        if (fill > 0) graphics.fill(BAR_X + 1, BAR_Y + 1, BAR_X + 1 + fill, BAR_Y + BAR_HEIGHT - 1, 0xffdb6247);

        int cost = menu.currentPowerCost();
        int status = menu.cell.getItem(0).isEmpty() ? 0 : charge >= cost ? 1 : 2;
        Component statusText = Component.translatable(LABEL + status);
        graphics.text(font, statusText, 142 - font.width(statusText) / 2, 61, 0xff3c4146, false);
        if (status == 1) {
            Component costText = Component.translatable(LABEL + "power_cost", cost);
            graphics.text(font, costText, 142 - font.width(costText) / 2, 70, 0xff3c4146, false);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        if (mouseX >= leftPos + BAR_X && mouseX < leftPos + BAR_X + BAR_WIDTH
                && mouseY >= topPos + BAR_Y && mouseY < topPos + BAR_Y + BAR_HEIGHT) {
            int charge = PowerCells.charge(menu.cell.getItem(0));
            graphics.setTooltipForNextFrame(font,
                    Component.translatable("tooltip.vortechsinc.charge", charge,
                            Math.max(1, PowerCells.capacity(menu.cell.getItem(0)))), mouseX, mouseY);
        }
    }

    private void label(GuiGraphicsExtractor graphics, String key, int centerX) {
        Component text = Component.translatable(LABEL + key);
        graphics.text(font, text, centerX - font.width(text) / 2, 20, 0xff3c4146, false);
    }
}
