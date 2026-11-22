package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import com.vortechsinc.transfer.ItemInputRule;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import java.util.List;

/** Shared power-cell operations. Cell types provide their own capacity and transfer rate. */
public final class PowerCells {
    public static final int CAPACITY = 51_200, TRANSFER = 200;
    public static final ItemInputRule CELL_INPUT_RULE = new ItemInputRule(PowerCells::compatible);
    private PowerCells() {}
    public static boolean compatible(ItemStack cell) { return !cell.isEmpty() && cell.getItem() instanceof PowerCellItem; }
    public static int capacity(ItemStack cell) {
        return compatible(cell) ? ((PowerCellItem) cell.getItem()).capacity() : 0;
    }
    public static int transferRate(ItemStack cell) {
        return compatible(cell) ? ((PowerCellItem) cell.getItem()).transferRate() : 0;
    }
    public static int barWidth(ItemStack cell, int width) {
        int capacity = capacity(cell);
        return capacity == 0 ? 0 : Math.round((float) width * charge(cell) / capacity);
    }
    public static int charge(ItemStack cell) {
        return compatible(cell) ? Mth.clamp(cell.getOrDefault(VortechsInc.CELL_CHARGE.get(), 0), 0, capacity(cell)) : 0;
    }
    public static void setCharge(ItemStack cell, int amount) {
        if (!compatible(cell) || cell.getCount() != 1) return;
        int value = Mth.clamp(amount, 0, capacity(cell));
        // Empty cells use the item's default component, matching freshly crafted cells.
        cell.set(VortechsInc.CELL_CHARGE.get(), value);
    }
    public static int receive(ItemStack cell, int amount, boolean simulate) {
        if (!compatible(cell) || cell.getCount() != 1) return 0;
        int accepted = Math.min(Math.max(0, amount), capacity(cell) - charge(cell));
        if (!simulate && accepted > 0) setCharge(cell, charge(cell) + accepted);
        return accepted;
    }
    public static ItemStack installed(ItemStack tool) {
        return tool.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyOne();
    }
    public static void install(ItemStack tool, ItemStack cell) {
        if (!cell.isEmpty() && (!compatible(cell) || cell.getCount() != 1))
            throw new IllegalArgumentException("Expected one power cell");
        if (cell.isEmpty()) tool.remove(DataComponents.CONTAINER);
        else tool.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(cell)));
    }
    public static boolean hasCharge(ItemStack cell, int cost) { return charge(cell) >= cost; }
    public static boolean consume(ItemStack cell, int cost) {
        if (!hasCharge(cell, cost)) return false;
        setCharge(cell, charge(cell) - cost);
        return true;
    }
}
