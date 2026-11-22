package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import java.util.List;

public final class PowerCellItem extends Item {
    private final int capacity;
    private final int transferRate;

    public PowerCellItem(Properties properties) { this(properties, PowerCells.CAPACITY, PowerCells.TRANSFER); }

    public PowerCellItem(Properties properties, int capacity, int transferRate) {
        super(properties.stacksTo(64).component(VortechsInc.CELL_CHARGE.get(), 0));
        if (capacity <= 0 || transferRate <= 0) throw new IllegalArgumentException("Cell capacity and transfer rate must be positive");
        this.capacity = capacity;
        this.transferRate = transferRate;
    }

    public int capacity() { return capacity; }
    public int transferRate() { return transferRate; }
    @Override public int getMaxStackSize(ItemStack stack) {
        int charge = PowerCells.charge(stack);
        return charge == 0 || charge == capacity ? 64 : 1;
    }
    @Override public boolean isBarVisible(ItemStack stack) { return PowerCells.charge(stack) > 0; }
    @Override public int getBarWidth(ItemStack stack) { return PowerCells.barWidth(stack, 13); }
    @Override public int getBarColor(ItemStack stack) { return 0xdb6247; }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, java.util.function.Consumer<Component> lines, TooltipFlag flags) {
        lines.accept(Component.translatable("tooltip.vortechsinc.charge", PowerCells.charge(stack), capacity));
        lines.accept(Component.translatable("tooltip.vortechsinc.cell_tier"));
    }
}
