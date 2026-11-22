package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import com.vortechsinc.transfer.ItemInputRule;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import java.util.List;

/** Shared Red Copper tier contract. All charge mutation goes through this service. */
public final class PowerCells {
    public static final int CAPACITY = 51_200, TRANSFER = 200, DRILL_COST = 200, MOTORIZED_DRILL_COST = 1_000;
    public static final ItemInputRule CELL_INPUT_RULE = new ItemInputRule(PowerCells::compatible);
    private PowerCells() {}
    public static boolean compatible(ItemStack cell) { return cell.is(VortechsInc.POWER_CELL.get()); }
    public static int charge(ItemStack cell) {
        return compatible(cell) ? Mth.clamp(cell.getOrDefault(VortechsInc.CELL_CHARGE.get(), 0), 0, CAPACITY) : 0;
    }
    public static void setCharge(ItemStack cell, int amount) {
        if (!compatible(cell) || cell.getCount() != 1) return;
        int value = Mth.clamp(amount, 0, CAPACITY);
        // Empty cells use the item's default component, matching freshly crafted cells.
        cell.set(VortechsInc.CELL_CHARGE.get(), value);
    }
    public static int receive(ItemStack cell, int amount, boolean simulate) {
        if (!compatible(cell) || cell.getCount() != 1) return 0;
        int accepted = Math.min(Math.max(0, amount), CAPACITY - charge(cell));
        if (!simulate && accepted > 0) setCharge(cell, charge(cell) + accepted);
        return accepted;
    }
    public static ItemStack installed(ItemStack tool) {
        MiningCharges.settle(tool);
        return tool.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyOne();
    }
    public static void install(ItemStack tool, ItemStack cell) {
        MiningCharges.settle(tool);
        if (!cell.isEmpty() && (!compatible(cell) || cell.getCount() != 1))
            throw new IllegalArgumentException("Expected one Red Copper cell");
        if (cell.isEmpty()) tool.remove(DataComponents.CONTAINER);
        else tool.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(cell)));
    }
    public static int miningCost(ItemStack tool) {
        return tool.is(VortechsInc.DRILL.get()) && DrillModule.MOTOR.isInstalled(tool)
                ? MOTORIZED_DRILL_COST : DRILL_COST;
    }
    public static boolean powered(ItemStack tool) { return charge(installed(tool)) >= miningCost(tool); }
    public static void consume(ItemStack tool, int cost) {
        ItemStack cell = installed(tool);
        if (charge(cell) >= cost) { setCharge(cell, charge(cell) - cost); install(tool, cell); }
    }
}
