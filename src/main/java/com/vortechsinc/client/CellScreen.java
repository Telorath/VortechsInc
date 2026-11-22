package com.vortechsinc.client;

import com.vortechsinc.equipment.PowerCells;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import java.util.function.IntSupplier;

/** Shared one-cell UI; all inventory and charge authority stays on the server. */
public final class CellScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    private final IntSupplier charge, status, cost, capacity;
    private final String statusKey;
    public CellScreen(T menu, Inventory inv, Component title, IntSupplier charge, IntSupplier status, IntSupplier cost, IntSupplier capacity, String statusKey) {
        super(menu, inv, title); this.charge = charge; this.status = status; this.cost = cost; this.capacity = capacity; this.statusKey = statusKey;
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        drawBackground(g);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.text(font, Component.translatable(statusKey + status.getAsInt(), cost.getAsInt()), leftPos + 8, topPos + 60, 0xff3c4146, false);
        if (hovering(mouseX, mouseY, 115, 25, 50, 20))
            g.setTooltipForNextFrame(font, Component.translatable("tooltip.vortechsinc.charge", charge.getAsInt(), capacity.getAsInt()), mouseX, mouseY);
    }
    private void drawBackground(GuiGraphicsExtractor g) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xff363c42);
        g.fill(x + 3, y + 3, x + imageWidth - 3, y + imageHeight - 3, 0xffc4c5c2);
        for (var slot : menu.slots) {
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xff34393e);
            g.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xff8b8b8b);
        }
        g.fill(x + 115, y + 25, x + 165, y + 45, 0xff34393e);
        int width = 48 * charge.getAsInt() / Math.max(1, capacity.getAsInt());
        g.fill(x + 116, y + 26, x + 116 + width, y + 44, 0xffdb6247);
    }
    private boolean hovering(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= leftPos + x && mouseX < leftPos + x + width && mouseY >= topPos + y && mouseY < topPos + y + height;
    }
}
