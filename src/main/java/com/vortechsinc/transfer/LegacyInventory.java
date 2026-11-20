package com.vortechsinc.transfer;

import java.util.function.BiPredicate;
import java.util.function.IntUnaryOperator;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import java.util.ArrayList;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

/** Inventory storage backed by NeoForge's transaction-aware item resource handler. */
public class LegacyInventory extends ItemStacksResourceHandler implements Container {
    private final BiPredicate<Integer, ItemStack> validator;
    private final IntUnaryOperator slotLimit;
    private final Runnable changed;

    public LegacyInventory(int size, BiPredicate<Integer, ItemStack> validator, IntUnaryOperator slotLimit, Runnable changed) {
        super(size);
        this.validator = validator;
        this.slotLimit = slotLimit;
        this.changed = changed;
    }

    public ItemStack getStackInSlot(int slot) { return getResource(slot).toStack(getAmountAsInt(slot)); }
    public int getSlotLimit(int slot) { return slotLimit.applyAsInt(slot); }
    @Override protected int getCapacity(int slot, ItemResource resource) {
        return Math.min(getSlotLimit(slot), resource.isEmpty() ? 64 : resource.getMaxStackSize());
    }
    @Override public boolean isValid(int slot, ItemResource resource) {
        return !resource.isEmpty() && validator.test(slot, resource.toStack());
    }
    @Override protected void onContentsChanged(int slot, ItemStack previousContents) { changed.run(); }

    public void setStackInSlot(int slot, ItemStack stack) {
        ItemStack copy = stack.copy();
        // Never silently truncate an offered stack: callers must retain or return the remainder.
        if (copy.getCount() > getCapacity(slot, ItemResource.of(copy))) return;
        // Menu slots and automation share this acceptance rule; rejected assignments do not mutate storage.
        if (!copy.isEmpty() && !validator.test(slot, copy)) return;
        set(slot, ItemResource.of(copy), copy.getCount());
    }
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !validator.test(slot, stack)) return stack;
        int inserted;
        if (simulate) {
            var current = getResource(slot);
            if (!current.isEmpty() && !current.matches(stack)) return stack;
            inserted = Math.min(stack.getCount(), Math.max(0,
                    Math.min(getSlotLimit(slot), stack.getMaxStackSize()) - getAmountAsInt(slot)));
        } else {
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                inserted = insert(slot, ItemResource.of(stack), stack.getCount(), tx);
                tx.commit();
            }
        }
        if (inserted == 0) return stack;
        ItemStack remainder = stack.copy(); remainder.shrink(inserted); return remainder;
    }
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount <= 0 || getAmountAsInt(slot) == 0) return ItemStack.EMPTY;
        ItemStack current = getStackInSlot(slot);
        int extracted;
        if (simulate) extracted = Math.min(amount, current.getCount());
        else try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            extracted = extract(slot, ItemResource.of(current), amount, tx); tx.commit();
        }
        return current.copyWithCount(extracted);
    }

    @Override public int getContainerSize() { return size(); }
    @Override public boolean isEmpty() { for (int i = 0; i < size(); i++) if (getAmountAsInt(i) > 0) return false; return true; }
    @Override public ItemStack getItem(int slot) { return getStackInSlot(slot); }
    @Override public ItemStack removeItem(int slot, int amount) { return extractItem(slot, amount, false); }
    @Override public ItemStack removeItemNoUpdate(int slot) { return extractItem(slot, getAmountAsInt(slot), false); }
    @Override public void setItem(int slot, ItemStack stack) { setStackInSlot(slot, stack); }
    @Override public int getMaxStackSize() { return 64; }
    @Override public void setChanged() { changed.run(); }
    @Override public boolean stillValid(Player player) { return true; }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return validator.test(slot, stack); }
    @Override public void clearContent() { for (int i = 0; i < size(); i++) set(i, ItemResource.EMPTY, 0); }

    public void save(ValueOutput output) {
        var stacks = new ArrayList<ItemStack>(size());
        for (int slot = 0; slot < size(); slot++) stacks.add(getStackInSlot(slot));
        output.store("items", ItemStack.OPTIONAL_CODEC.listOf(), stacks);
    }

    public void load(ValueInput input) {
        input.read("items", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(stacks -> {
            clearContent();
            for (int slot = 0; slot < Math.min(size(), stacks.size()); slot++) {
                ItemStack stack = stacks.get(slot);
                if (stack.isEmpty()) setStackInSlot(slot, stack);
                else {
                    // Preserve items saved by older versions even if a newer recipe set no longer accepts them.
                    int count = Math.min(stack.getCount(), getCapacity(slot, ItemResource.of(stack)));
                    set(slot, ItemResource.of(stack), count);
                }
            }
        });
    }
}
