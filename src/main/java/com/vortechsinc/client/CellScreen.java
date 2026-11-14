package com.vortechsinc.client;

import com.vortechsinc.equipment.PowerCells;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import java.util.function.IntSupplier;

/** Shared one-cell UI; all inventory and charge authority stays on the server. */
public final class CellScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    private final IntSupplier charge, status;
    private final String statusKey;
    public CellScreen(T menu, Inventory inv, Component title, IntSupplier charge, IntSupplier status, String statusKey) {
        super(menu, inv, title); this.charge = charge; this.status = status; this.statusKey = statusKey;
    }
    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xff363c42);
        g.fill(x + 3, y + 3, x + imageWidth - 3, y + imageHeight - 3, 0xffc4c5c2);
        for (var slot : menu.slots) {
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xff34393e);
            g.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xff8b8b8b);
        }
        g.fill(x + 115, y + 25, x + 165, y + 45, 0xff34393e);
        int width = 48 * charge.getAsInt() / PowerCells.CAPACITY;
        g.fill(x + 116, y + 26, x + 116 + width, y + 44, 0xffdb6247);
    }
    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        g.drawString(font, Component.translatable(statusKey + status.getAsInt()), 8, 60, 0xff3c4146, false);
    }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick); renderTooltip(g, mouseX, mouseY);
        if (isHovering(115, 25, 50, 20, mouseX, mouseY))
            g.renderTooltip(font, Component.translatable("tooltip.vortechsinc.charge", charge.getAsInt(), PowerCells.CAPACITY), mouseX, mouseY);
    }
}
