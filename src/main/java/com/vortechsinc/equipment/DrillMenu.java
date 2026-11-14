package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.*;

public final class DrillMenu extends AbstractContainerMenu {
    private final Inventory inventory;
    private final int toolSlot;
    private final ItemStack tool;
    public final IItemHandlerModifiable cell;
    public DrillMenu(int id, Inventory inv, int toolSlot) {
        super(VortechsInc.DRILL_MENU.get(), id);
        this.inventory = inv; this.toolSlot = toolSlot;
        this.tool = toolSlot >= 0 && toolSlot < inv.getContainerSize() ? inv.getItem(toolSlot) : ItemStack.EMPTY;
        cell = inv.player.level().isClientSide ? new ItemStackHandler(1) {
            @Override public int getSlotLimit(int slot) { return 1; }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return PowerCells.compatible(stack); }
        } : new ItemStackHandler(1) {
            @Override public int getSlotLimit(int slot) { return 1; }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return PowerCells.compatible(stack); }
            @Override public ItemStack getStackInSlot(int slot) { return PowerCells.installed(tool); }
            @Override public void setStackInSlot(int slot, ItemStack stack) {
                if (!stillValid(inv.player)) return;
                PowerCells.install(tool, stack); inv.setChanged();
            }
            // ItemStackHandler's default operations access its private backing list; use a fresh snapshot.
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (!stillValid(inv.player) || !isItemValid(slot, stack) || !getStackInSlot(0).isEmpty()) return stack;
                ItemStack rest = stack.copy(); ItemStack one = rest.split(1);
                if (!simulate) setStackInSlot(0, one);
                return rest;
            }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (!stillValid(inv.player) || amount <= 0) return ItemStack.EMPTY;
                ItemStack result = getStackInSlot(0);
                if (!simulate) setStackInSlot(0, ItemStack.EMPTY);
                return result;
            }
        };
        addSlot(new SlotItemHandler(cell, 0, 80, 30));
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
    @Override public void clicked(int slot, int button, ClickType type, Player player) {
        if (!stillValid(player) || (type == ClickType.SWAP && (button == toolSlot || (button == 40 && toolSlot == 40)))) return;
        super.clicked(slot, button, type, player);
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
