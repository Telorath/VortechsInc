package com.vortechsinc.equipment;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

abstract class HeldCellMenu extends AbstractContainerMenu {
    private final Inventory inventory;
    private final int toolSlot;
    private final boolean clientSide;
    protected final ItemStack tool;
    public final Container cell;
    private final Item item;

    HeldCellMenu(MenuType<?> type, int id, Inventory inv, int toolSlot, Item item) {
        super(type, id);
        this.item = item;
        this.inventory = inv;
        this.toolSlot = toolSlot;
        this.clientSide = inv.player.level().isClientSide();
        this.tool = toolSlot >= 0 && toolSlot < inv.getContainerSize() ? inv.getItem(toolSlot) : ItemStack.EMPTY;
        // Menu packets replace the client's inventory stacks. Mirror the cell separately
        // so neither sync nor click prediction depends on the current tool object's identity.
        cell = clientSide ? new SimpleContainer(1) : new SimpleContainer(1) {
            @Override public ItemStack getItem(int slot) { return PowerCells.installed(tool); }
            @Override public void setItem(int slot, ItemStack stack) {
                if (!stillValid(inv.player)) return;
                if (!stack.isEmpty() && !PowerCells.CELL_INPUT_RULE.accepts(stack)) return;
                saveCell(stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
                inv.setChanged();
            }
            @Override public void setChanged() { if (stillValid(inv.player)) super.setChanged(); }
            @Override public boolean canPlaceItem(int slot, ItemStack stack) { return PowerCells.CELL_INPUT_RULE.accepts(stack); }
            @Override public ItemStack removeItem(int slot, int amount) {
                if (!stillValid(inv.player) || amount <= 0) return ItemStack.EMPTY;
                ItemStack result = getItem(slot); setItem(slot, ItemStack.EMPTY); return result;
            }
        };
        addSlot(PowerCells.CELL_INPUT_RULE.createSlot(cell, 0, 80, 30, 1));
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) addPlayerSlot(inv, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18);
        for (int col = 0; col < 9; col++) addPlayerSlot(inv, col, 8 + col * 18, 142);
    }
    protected void saveCell(ItemStack stack) {
        PowerCells.install(tool, stack);
    }

    private void addPlayerSlot(Inventory inv, int inventoryIndex, int x, int y) {
        addSlot(new Slot(inv, inventoryIndex, x, y) {
            @Override public boolean mayPickup(Player player) { return inventoryIndex != toolSlot; }
            @Override public boolean mayPlace(ItemStack stack) { return inventoryIndex != toolSlot; }
        });
    }
    @Override public void clicked(int slotId, int button, ContainerInput type, Player player) {
        if (!stillValid(player)) return;
        if (type == ContainerInput.SWAP) {
            if (button == toolSlot) return;
            if (slotId > 0 && slotId < slots.size() && slots.get(slotId).getContainerSlot() == toolSlot) return;
        }
        super.clicked(slotId, button, type, player);
    }
    @Override public boolean stillValid(Player player) {
        return player.isAlive() && (clientSide || tool.is(item) && inventory.getItem(toolSlot) == tool);
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (index == 0) { if (!moveItemStackTo(stack, 1, 37, true)) return ItemStack.EMPTY; }
        else if (PowerCells.CELL_INPUT_RULE.accepts(stack)) { if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY; }
        else if (index < 28) { if (!moveItemStackTo(stack, 28, 37, false)) return ItemStack.EMPTY; }
        else if (!moveItemStackTo(stack, 1, 28, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.set(stack);
        slot.onTake(player, stack); return original;
    }
}
