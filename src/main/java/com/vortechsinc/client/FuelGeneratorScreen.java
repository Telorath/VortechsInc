package com.vortechsinc.client;

import com.vortechsinc.power.FuelGeneratorMenu;
import com.vortechsinc.power.FuelGeneratorEntity;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class FuelGeneratorScreen extends AbstractContainerScreen<FuelGeneratorMenu> {
    public FuelGeneratorScreen(FuelGeneratorMenu menu, Inventory inv, Component title) { super(menu, inv, title); }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        drawBackground(g);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.text(font, Component.translatable("screen.vortechsinc.fuel"), leftPos + 48, topPos + 23, 0xff3c4146, false);
        g.text(font, Component.translatable("screen.vortechsinc.remainder"), leftPos + 105, topPos + 23, 0xff3c4146, false);
        Component status = Component.translatable("screen.vortechsinc.generator." + menu.data.get(3));
        if (menu.data.get(3) == 1) status = Component.translatable("screen.vortechsinc.generator.1", menu.data.get(6));
        g.text(font, status, leftPos + 8, topPos + 60, 0xff3c4146, false);
        if (menu.data.get(4) != 0 && hovering(mouseX, mouseY, 16, 24, 12, 34)) {
            g.setTooltipForNextFrame(font, Component.translatable("screen.vortechsinc.generator_water",
                    menu.data.get(5), FuelGeneratorEntity.WATER_CAPACITY), mouseX, mouseY);
        }
        if (hovering(mouseX, mouseY, 151, 24, 12, 38))
            g.setTooltipForNextFrame(font, Component.literal(menu.data.get(2) + " / 20,000 FE"), mouseX, mouseY);
        if (hovering(mouseX, mouseY, 78, 40, 24, 7))
            g.setTooltipForNextFrame(font, Component.translatable("screen.vortechsinc.burn_remaining", menu.data.get(0)), mouseX, mouseY);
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
        int fuel = menu.data.get(1) <= 0 ? 0 : (int)(24L * menu.data.get(0) / menu.data.get(1));
        g.fill(x + 78, y + 40, x + 78 + fuel, y + 47, 0xffe6994f);
        if (menu.data.get(4) != 0) {
            g.fill(x + 16, y + 24, x + 28, y + 58, 0xff34393e);
            int water = 32 * menu.data.get(5) / FuelGeneratorEntity.WATER_CAPACITY;
            g.fill(x + 17, y + 57 - water, x + 27, y + 57, 0xff479bea);
        }
        g.fill(x + 151, y + 24, x + 163, y + 62, 0xff34393e);
        int energy = 36 * menu.data.get(2) / 20000;
        g.fill(x + 152, y + 61 - energy, x + 162, y + 61, 0xffdb6247);
    }
    private boolean hovering(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= leftPos + x && mouseX < leftPos + x + width && mouseY >= topPos + y && mouseY < topPos + y + height;
    }
}
