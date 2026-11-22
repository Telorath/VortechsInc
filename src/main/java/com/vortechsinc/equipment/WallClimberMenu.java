package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class WallClimberMenu extends AbstractContainerMenu {
    private final WallClimberEntity climber;
    private final ItemStack packedItem;
    private final int packedSlot;
    public final Container cell;
    public int currentPowerCost() { return climber == null ? WallClimberEntity.BASE_MOVE_POWER_COST : climber.currentMovePowerCost(); }

    public WallClimberMenu(int id, Inventory inventory, byte source, int sourceId) {
        this(id, inventory,
                source == 0 && inventory.player.level().getEntity(sourceId) instanceof WallClimberEntity entity ? entity : null,
                source == 1 ? inventory.getItem(sourceId) : source == 2 ? inventory.player.getOffhandItem() : ItemStack.EMPTY,
                source == 1 ? sourceId : source == 2 ? 40 : -1);
    }

    public WallClimberMenu(int id, Inventory inventory, WallClimberEntity climber) {
        this(id, inventory, climber, ItemStack.EMPTY, -1);
    }

    public WallClimberMenu(int id, Inventory inventory, net.minecraft.world.InteractionHand hand) {
        this(id, inventory, null, inventory.player.getItemInHand(hand), hand == net.minecraft.world.InteractionHand.MAIN_HAND
                ? inventory.player.getInventory().getSelectedSlot() : 40);
    }

    private WallClimberMenu(int id, Inventory inventory, WallClimberEntity climber, ItemStack packedItem, int packedSlot) {
        super(VortechsInc.WALL_CLIMBER_MENU.get(), id);
        this.climber = climber;
        this.packedItem = packedItem;
        this.packedSlot = packedSlot;
        this.cell = new SimpleContainer(1) {
            @Override public ItemStack getItem(int slot) {
                if (climber != null) return climber.installedCell();
                return packedItem != null && packedItem.is(VortechsInc.WALL_CLIMBER.get())
                        ? PowerCells.installed(packedItem) : ItemStack.EMPTY;
            }
            @Override public void setChanged() {
                if (stillValid(inventory.player)) super.setChanged();
            }
            @Override public ItemStack removeItem(int slot, int amount) {
                ItemStack result = getItem(slot);
                if (amount <= 0 || result.isEmpty() || !stillValid(inventory.player)) return ItemStack.EMPTY;
                saveCell(ItemStack.EMPTY);
                super.setChanged();
                return result;
            }
            @Override public ItemStack removeItemNoUpdate(int slot) { return removeItem(slot, 1); }
            @Override public void setItem(int slot, ItemStack stack) {
                if (!stillValid(inventory.player) || !stack.isEmpty() && !PowerCells.CELL_INPUT_RULE.accepts(stack)) return;
                saveCell(stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
                super.setChanged();
            }
            @Override public boolean canPlaceItem(int slot, ItemStack stack) { return PowerCells.CELL_INPUT_RULE.accepts(stack); }
        };
        addSlot(PowerCells.CELL_INPUT_RULE.createSlot(cell, 0, 80, 30, 1));
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(inventory, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 142));
    }

    @Override public boolean stillValid(Player player) {
        if (!player.isAlive()) return false;
        if (climber != null) return !climber.isRemoved() && player.level().getEntity(climber.getId()) == climber
                && climber.ownedBy(player) && player.distanceToSqr(climber) <= 64;
        if (packedItem == null || packedSlot < 0 || !packedItem.is(VortechsInc.WALL_CLIMBER.get())) return false;
        return (packedSlot == 40 ? player.getOffhandItem() : player.getInventory().getItem(packedSlot)) == packedItem;
    }

    private void saveCell(ItemStack value) {
        if (climber != null) climber.setInstalledCell(value);
        else if (packedItem != null && packedItem.is(VortechsInc.WALL_CLIMBER.get())) PowerCells.install(packedItem, value);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (index == 0) { if (!moveItemStackTo(stack, 1, 37, true)) return ItemStack.EMPTY; }
        else if (PowerCells.CELL_INPUT_RULE.accepts(stack)) { if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY; }
        else if (index < 28) { if (!moveItemStackTo(stack, 28, 37, false)) return ItemStack.EMPTY; }
        else if (!moveItemStackTo(stack, 1, 28, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
