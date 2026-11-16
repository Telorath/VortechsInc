package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import java.util.List;

public final class PowerCellItem extends Item {
    public PowerCellItem(Properties properties) { super(properties.stacksTo(64).component(VortechsInc.CELL_CHARGE.get(), 0)); }
    @Override public int getMaxStackSize(ItemStack stack) {
        int charge = PowerCells.charge(stack);
        return charge == 0 || charge == PowerCells.CAPACITY ? 64 : 1;
    }
    @Override public boolean isBarVisible(ItemStack stack) { return PowerCells.charge(stack) > 0; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13f * PowerCells.charge(stack) / PowerCells.CAPACITY); }
    @Override public int getBarColor(ItemStack stack) { return 0xdb6247; }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, java.util.function.Consumer<Component> lines, TooltipFlag flags) {
        lines.accept(Component.translatable("tooltip.vortechsinc.charge", PowerCells.charge(stack), PowerCells.CAPACITY));
        lines.accept(Component.translatable("tooltip.vortechsinc.cell_tier"));
    }
}
