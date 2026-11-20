package com.vortechsinc.client;

import com.vortechsinc.machine.CrucibleControllerEntity;
import com.vortechsinc.machine.CrucibleMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class CrucibleScreen extends AbstractContainerScreen<CrucibleMenu> {
    private static final String TEXT = "screen.vortechsinc.crucible.";

    public CrucibleScreen(CrucibleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 176);
        inventoryLabelY = 82;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xff363c42);
        graphics.fill(x + 3, y + 3, x + imageWidth - 3, y + imageHeight - 3, 0xffc4c5c2);
        for (var slot : menu.slots) {
            graphics.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xff34393e);
            graphics.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xff8b8b8b);
        }

        graphics.fill(x + 78, y + 43, x + 102, y + 50, 0xff555b60);
        int progress = menu.duration() == 0 ? 0 : Math.clamp(24 * menu.progress() / menu.duration(), 0, 24);
        graphics.fill(x + 78, y + 43, x + 78 + progress, y + 50, 0xffb8503d);
        graphics.fill(x + 152, y + 27, x + 164, y + 62, 0xff34393e);
        int charge = 33 * menu.energy() / CrucibleControllerEntity.CAPACITY;
        graphics.fill(x + 153, y + 61 - charge, x + 163, y + 61, 0xffdb6247);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.text(font, Component.translatable(TEXT + "inputs"), x + 32, y + 25, 0xff3c4146, false);
        graphics.text(font, Component.translatable(TEXT + "output"), x + 108, y + 25, 0xff3c4146, false);
        graphics.text(font, Component.translatable(TEXT + "status." + menu.status()), x + 8, y + 66, 0xff3c4146, false);
        if (mouseX >= x + 152 && mouseX < x + 164 && mouseY >= y + 27 && mouseY < y + 62) {
            graphics.setTooltipForNextFrame(font, Component.translatable(TEXT + "energy",
                    menu.energy(), CrucibleControllerEntity.CAPACITY), mouseX, mouseY);
        }
    }
}
