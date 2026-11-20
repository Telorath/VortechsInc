package com.vortechsinc.transfer;

import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** One acceptance rule shared by a machine's inventory and its menu input slot. */
public final class ItemInputRule {
    private final BiPredicate<Level, ItemStack> accepts;

    public ItemInputRule(Predicate<ItemStack> accepts) {
        Objects.requireNonNull(accepts);
        this.accepts = (level, stack) -> accepts.test(stack);
    }

    public ItemInputRule(BiPredicate<Level, ItemStack> accepts) {
        this.accepts = Objects.requireNonNull(accepts);
    }

    public boolean accepts(ItemStack stack) {
        return accepts(null, stack);
    }

    public boolean accepts(Level level, ItemStack stack) {
        return !stack.isEmpty() && accepts.test(level, stack);
    }

    /** Client inventories mirror validated menu actions; the server remains authoritative. */
    public boolean acceptsForStorage(ItemStack stack, Level level) {
        return (level != null && level.isClientSide()) || accepts(level, stack);
    }

    public ValidatedItemSlot createSlot(Container container, int slot, int x, int y) {
        return new ValidatedItemSlot(container, slot, x, y, this::accepts);
    }

    public ValidatedItemSlot createSlot(Container container, int slot, int x, int y, int maxStackSize) {
        return new ValidatedItemSlot(container, slot, x, y, this::accepts) {
            @Override public int getMaxStackSize() { return maxStackSize; }
        };
    }

    public ValidatedItemSlot createSlot(Container container, int slot, int x, int y, Level level) {
        return new ValidatedItemSlot(container, slot, x, y, stack -> accepts(level, stack));
    }

    public ValidatedItemSlot createSlot(Container container, int slot, int x, int y, Level level, int maxStackSize) {
        return new ValidatedItemSlot(container, slot, x, y, stack -> accepts(level, stack)) {
            @Override public int getMaxStackSize() { return maxStackSize; }
        };
    }
}
