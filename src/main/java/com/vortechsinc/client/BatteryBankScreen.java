package com.vortechsinc.client;

import com.vortechsinc.power.BatteryBankEntity;
import com.vortechsinc.power.BatteryBankMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class BatteryBankScreen extends AbstractContainerScreen<BatteryBankMenu> {
    public BatteryBankScreen(BatteryBankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, DEFAULT_IMAGE_WIDTH, 64);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int energy = menu.storedEnergy();
        int fill = (imageWidth - 18) * energy / BatteryBankEntity.CAPACITY;
        graphics.fill(0, 0, imageWidth, imageHeight, 0xff363c42);
        graphics.fill(3, 3, imageWidth - 3, imageHeight - 3, 0xffc4c5c2);
        graphics.text(font, title, titleLabelX, titleLabelY, 0xff3c4146, false);
        graphics.fill(8, 23, imageWidth - 8, 40, 0xff34393e);
        if (fill > 0) graphics.fill(9, 24, 9 + fill, 39, 0xffdb6247);
        graphics.text(font, Component.translatable("tooltip.vortechsinc.charge", energy, BatteryBankEntity.CAPACITY),
                8, 46, 0xff3c4146, false);
    }
}
