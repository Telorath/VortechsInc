package com.vortechsinc.client;

import com.vortechsinc.machine.ElectricFurnaceMenu;
import com.vortechsinc.machine.ElectricFurnaceEntity;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class ElectricFurnaceScreen extends AbstractContainerScreen<ElectricFurnaceMenu> {
    public ElectricFurnaceScreen(ElectricFurnaceMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        drawBackground(g);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        Component status = Component.translatable("screen.vortechsinc.status." + menu.data.get(3));
        if (menu.data.get(3) == 1) status = Component.translatable("screen.vortechsinc.status.1", ElectricFurnaceEntity.FE_PER_TICK);
        g.text(font, status, leftPos + 8, topPos + 60, 0xff3c4146, false);
        if (hovering(mouseX, mouseY, 151, 24, 12, 38))
            g.setTooltipForNextFrame(font, Component.literal(menu.data.get(2) + " / 20,000 FE"), mouseX, mouseY);
    }
    private void drawBackground(GuiGraphicsExtractor g) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xff363c42);
        g.fill(x + 3, y + 3, x + imageWidth - 3, y + imageHeight - 3, 0xffc4c5c2);
        for (var slot : menu.slots) {
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xff34393e);
            g.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xff8b8b8b);
        }
        g.fill(x + 78, y + 40, x + 102, y + 47, 0xff555b60);
        int progress = menu.data.get(1) == 0 ? 0 : 24 * menu.data.get(0) / menu.data.get(1);
        g.fill(x + 78, y + 40, x + 78 + progress, y + 47, 0xffc75b45);
        g.fill(x + 151, y + 24, x + 163, y + 62, 0xff34393e);
        int energy = 36 * menu.data.get(2) / 20000;
        g.fill(x + 152, y + 61 - energy, x + 162, y + 61, 0xffdb6247);
    }
    private boolean hovering(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= leftPos + x && mouseX < leftPos + x + width && mouseY >= topPos + y && mouseY < topPos + y + height;
    }
}
