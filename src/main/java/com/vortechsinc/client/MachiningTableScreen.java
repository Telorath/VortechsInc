package com.vortechsinc.client;

import com.vortechsinc.machine.MachiningTableEntity;
import com.vortechsinc.machine.MachiningTableMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class MachiningTableScreen extends AbstractContainerScreen<MachiningTableMenu> {
    private static final String TEXT = "screen.vortechsinc.machining_table.";
    private static final int PAGE_Y = 55;
    private static final int PREVIOUS_X = 53;
    private static final int NEXT_X = 107;

    public MachiningTableScreen(MachiningTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 193);
        inventoryLabelY = 100;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = leftPos;
        int y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xff363c42);
        g.fill(x + 3, y + 3, x + imageWidth - 3, y + imageHeight - 3, 0xffc4c5c2);
        for (var slot : menu.slots) {
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xff34393e);
            g.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xff8b8b8b);
        }

        g.fill(x + 8, y + 70, x + 168, y + 75, 0xff555b60);
        int progressWidth = menu.duration() == 0 ? 0 : 160 * menu.progress() / menu.duration();
        g.fill(x + 8, y + 70, x + 8 + progressWidth, y + 75, 0xffb8503d);
        g.fill(x + 158, y + 28, x + 168, y + 61, 0xff34393e);
        int energyHeight = 31 * menu.energy() / MachiningTableEntity.CAPACITY;
        g.fill(x + 159, y + 60 - energyHeight, x + 167, y + 60, 0xffdb6247);

        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.text(font, Component.translatable(TEXT + "input"), x + 8, y + 22, 0xff3c4146, false);
        g.text(font, Component.translatable(TEXT + "parts"), x + 53, y + 22, 0xff3c4146, false);
        g.text(font, Component.translatable(TEXT + "output"), x + 125, y + 22, 0xff3c4146, false);

        if (menu.hasPreviousPage()) drawPageButton(g, PREVIOUS_X, "<");
        if (menu.hasNextPage()) drawPageButton(g, NEXT_X, ">");
        Component status;
        if (menu.remaining() > 0) {
            status = Component.translatable(TEXT + "status." + menu.status(), menu.remaining());
        } else if (menu.hasChoices()) {
            status = Component.translatable(TEXT + "select");
        } else {
            status = Component.translatable(TEXT + "insert");
        }
        g.text(font, status, x + 8, y + 81, 0xff3c4146, false);
        if (over(mouseX, mouseY, 158, 28, 10, 33)) {
            g.setTooltipForNextFrame(font, Component.translatable(TEXT + "energy",
                    menu.energy(), MachiningTableEntity.CAPACITY), mouseX, mouseY);
        }
    }

    private void drawPageButton(GuiGraphicsExtractor graphics, int x, String arrow) {
        graphics.fill(leftPos + x, topPos + PAGE_Y, leftPos + x + 16, topPos + PAGE_Y + 12, 0xff34393e);
        graphics.text(font, Component.literal(arrow), leftPos + x + 5, topPos + PAGE_Y + 2, 0xffeeeeee, false);
    }

    private boolean over(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= leftPos + x && mouseX < leftPos + x + width
                && mouseY >= topPos + y && mouseY < topPos + y + height;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if ((event.button() == 0 || event.button() == 1) && clickControl(event)) return true;
        return super.mouseClicked(event, doubleClick);
    }

    private boolean clickControl(MouseButtonEvent event) {
        for (int i = 0; i < MachiningTableMenu.CHOICES_PER_PAGE; i++) {
            var slot = menu.choiceSlot(i);
            if (over(event.x(), event.y(), slot.x, slot.y, 16, 16)) {
                if (slot.hasItem() && menu.getCarried().isEmpty()) {
                    int action = event.hasShiftDown() ? i + MachiningTableMenu.CHOICES_PER_PAGE : i;
                    send(action);
                }
                return true;
            }
        }
        if (menu.hasPreviousPage() && over(event.x(), event.y(), PREVIOUS_X, PAGE_Y, 16, 12)) {
            send(MachiningTableMenu.PREVIOUS_PAGE);
            return true;
        }
        if (menu.hasNextPage() && over(event.x(), event.y(), NEXT_X, PAGE_Y, 16, 12)) {
            send(MachiningTableMenu.NEXT_PAGE);
            return true;
        }
        return false;
    }

    private void send(int action) {
        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.buttonId(action));
        }
    }
}
