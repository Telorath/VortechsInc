package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class DrillMenu extends AbstractContainerMenu {
    private final Inventory inventory;
    private final int toolSlot;
    private final ItemStack tool;
    public final Container cell;
    public DrillMenu(int id, Inventory inv, int toolSlot) {
        super(VortechsInc.DRILL_MENU.get(), id);
        this.inventory = inv; this.toolSlot = toolSlot;
        this.tool = toolSlot >= 0 && toolSlot < inv.getContainerSize() ? inv.getItem(toolSlot) : ItemStack.EMPTY;
        cell = new SimpleContainer(1) {
            @Override public ItemStack getItem(int slot) { return PowerCells.installed(tool); }
            @Override public void setItem(int slot, ItemStack stack) {
                if (!stillValid(inv.player)) return;
                if (!stack.isEmpty() && !PowerCells.compatible(stack)) return;
                PowerCells.install(tool, stack.copyWithCount(stack.isEmpty() ? 0 : 1)); inv.setChanged();
            }
            @Override public boolean canPlaceItem(int slot, ItemStack stack) { return PowerCells.compatible(stack); }
            @Override public ItemStack removeItem(int slot, int amount) {
                if (!stillValid(inv.player) || amount <= 0) return ItemStack.EMPTY;
                ItemStack result = getItem(slot);
                setItem(slot, ItemStack.EMPTY);
                return result;
            }
        };
        addSlot(new Slot(cell, 0, 80, 30));
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) addPlayerSlot(inv, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18);
        for (int col = 0; col < 9; col++) addPlayerSlot(inv, col, 8 + col * 18, 142);
    }
    private void addPlayerSlot(Inventory inv, int inventoryIndex, int x, int y) {
        addSlot(new Slot(inv, inventoryIndex, x, y) {
            @Override public boolean mayPickup(Player player) { return inventoryIndex != toolSlot; }
            @Override public boolean mayPlace(ItemStack stack) { return inventoryIndex != toolSlot; }
        });
    }
    @Override public boolean stillValid(Player player) {
        return player.isAlive() && tool.is(VortechsInc.DRILL.get()) && inventory.getItem(toolSlot) == tool;
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (index == 0) { if (!moveItemStackTo(stack, 1, 37, true)) return ItemStack.EMPTY; }
        else if (PowerCells.compatible(stack)) { if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY; }
        else if (index < 28) { if (!moveItemStackTo(stack, 28, 37, false)) return ItemStack.EMPTY; }
        else if (!moveItemStackTo(stack, 1, 28, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.set(stack);
        slot.onTake(player, stack); return original;
    }
}
