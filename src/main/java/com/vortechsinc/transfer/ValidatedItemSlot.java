package com.vortechsinc.transfer;

import java.util.function.Predicate;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A menu slot whose acceptance rule is explicit and shared by every insertion path. */
public class ValidatedItemSlot extends Slot {
    private final Predicate<ItemStack> accepts;

    public ValidatedItemSlot(Container container, int slot, int x, int y, Predicate<ItemStack> accepts) {
        super(container, slot, x, y);
        this.accepts = accepts;
    }

    public ValidatedItemSlot(Container container, int slot, int x, int y) {
        this(container, slot, x, y, stack -> container.canPlaceItem(slot, stack));
    }

    public static ValidatedItemSlot output(Container container, int slot, int x, int y) {
        return new ValidatedItemSlot(container, slot, x, y, stack -> false);
    }

    @Override public boolean mayPlace(ItemStack stack) { return accepts.test(stack); }

    /**
     * Slot setters have no player context, so reject before vanilla removes anything
     * from the cursor. This guard also protects direct and shift-click insertion.
     */
    @Override public void setByPlayer(ItemStack stack) {
        if (stack.isEmpty() || mayPlace(stack)) super.setByPlayer(stack);
    }
}
