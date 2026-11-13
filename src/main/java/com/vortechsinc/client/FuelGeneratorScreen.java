package com.vortechsinc.client;

import com.vortechsinc.power.FuelGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class FuelGeneratorScreen extends AbstractContainerScreen<FuelGeneratorMenu> {
    public FuelGeneratorScreen(FuelGeneratorMenu menu, Inventory inv, Component title) { super(menu, inv, title); }
    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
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
        g.fill(x + 151, y + 24, x + 163, y + 62, 0xff34393e);
        int energy = 36 * menu.data.get(2) / 20000;
        g.fill(x + 152, y + 61 - energy, x + 162, y + 61, 0xffdb6247);
    }
    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        g.drawString(font, Component.translatable("screen.vortechsinc.fuel"), 48, 23, 0xff3c4146, false);
        g.drawString(font, Component.translatable("screen.vortechsinc.remainder"), 105, 23, 0xff3c4146, false);
        g.drawString(font, Component.translatable("screen.vortechsinc.generator." + menu.data.get(3)), 8, 60, 0xff3c4146, false);
    }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick); renderTooltip(g, mouseX, mouseY);
        if (isHovering(151, 24, 12, 38, mouseX, mouseY))
            g.renderTooltip(font, Component.literal(menu.data.get(2) + " / 20,000 FE"), mouseX, mouseY);
        if (isHovering(78, 40, 24, 7, mouseX, mouseY))
            g.renderTooltip(font, Component.translatable("screen.vortechsinc.burn_remaining", menu.data.get(0)), mouseX, mouseY);
    }
}
