package com.vortechsinc.transfer;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Safe stack insertion for menu slots backed by inventories that return copies. */
public final class MenuSlotTransfers {
    private MenuSlotTransfers() {}

    /**
     * Inserts into a slot range, merging compatible stacks before using empty slots.
     * Slot.safeInsert writes the updated stack through the slot/container API instead
     * of relying on getItem() to return a mutable reference.
     */
    public static boolean insert(AbstractContainerMenu menu, ItemStack stack, int start, int end) {
        int initialCount = stack.getCount();
        for (int i = start; i < end && !stack.isEmpty(); i++) {
            Slot slot = menu.getSlot(i);
            if (slot.hasItem() && ItemStack.isSameItemSameComponents(slot.getItem(), stack)) {
                slot.safeInsert(stack);
            }
        }
        for (int i = start; i < end && !stack.isEmpty(); i++) {
            Slot slot = menu.getSlot(i);
            if (!slot.hasItem()) slot.safeInsert(stack);
        }
        return stack.getCount() < initialCount;
    }

    /** Writes a mutated source copy back, including into output-only slots. */
    public static void writeRemainder(Slot slot, ItemStack remainder) {
        if (remainder.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.set(remainder);
    }
}
