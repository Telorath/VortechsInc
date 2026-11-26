package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.component.ItemContainerContents;

public final class WallClimberMenu extends AbstractContainerMenu {
    private final WallClimberEntity climber;
    private final ItemStack packedItem;
    private final int packedSlot;
    public final Container cell;
    public final Container upgrade;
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
        this.upgrade = new SimpleContainer(WallClimberEntity.UPGRADE_SLOT_COUNT) {
            @Override public ItemStack getItem(int slot) {
                if (climber != null) return climber.installedUpgrade(slot);
                if (packedItem == null || !packedItem.is(VortechsInc.WALL_CLIMBER.get())) return ItemStack.EMPTY;
                var contents = packedItem.getOrDefault(VortechsInc.WALL_CLIMBER_UPGRADES.get(), ItemContainerContents.EMPTY);
                return slot < contents.getSlots() ? contents.getTemplateInSlot(slot).map(net.minecraft.world.item.ItemStackTemplate::create).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
            }
            @Override public void setChanged() { if (stillValid(inventory.player)) super.setChanged(); }
            @Override public ItemStack removeItem(int slot, int amount) {
                ItemStack result = getItem(slot);
                if (amount <= 0 || result.isEmpty() || !stillValid(inventory.player)) return ItemStack.EMPTY;
                saveUpgrade(slot, ItemStack.EMPTY);
                super.setChanged();
                return result;
            }
            @Override public ItemStack removeItemNoUpdate(int slot) { return removeItem(slot, 1); }
            @Override public void setItem(int slot, ItemStack stack) {
                if (!stillValid(inventory.player) || !stack.isEmpty() && !isClimberUpgrade(stack)) return;
                saveUpgrade(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
                super.setChanged();
            }
            @Override public boolean canPlaceItem(int slot, ItemStack stack) { return isClimberUpgrade(stack); }
        };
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
        addSlot(PowerCells.CELL_INPUT_RULE.createSlot(cell, 0, 134, 30, 1));
        int[] upgradeX = {34, 52, 34, 52};
        int[] upgradeY = {30, 30, 48, 48};
        for (int i = 0; i < upgradeX.length; i++) {
            final int slot = i;
            addSlot(new Slot(upgrade, i, upgradeX[i], upgradeY[i]) {
                @Override public int getMaxStackSize() { return 1; }
                @Override public boolean mayPlace(ItemStack stack) { return upgrade.canPlaceItem(slot, stack); }
            });
        }
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(inventory, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 142));
    }

    private static boolean isClimberUpgrade(ItemStack stack) {
        return stack.is(VortechsInc.GRAVITY_ASSISTED_DESCENT.get())
                || stack.is(VortechsInc.MULTI_WALL_ACCELERATION_MODULE.get());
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

    private void saveUpgrade(int slot, ItemStack value) {
        if (climber != null) climber.setInstalledUpgrade(slot, value);
        else if (packedItem != null && packedItem.is(VortechsInc.WALL_CLIMBER.get())) {
            var upgrades = NonNullList.withSize(WallClimberEntity.UPGRADE_SLOT_COUNT, ItemStack.EMPTY);
            packedItem.getOrDefault(VortechsInc.WALL_CLIMBER_UPGRADES.get(), ItemContainerContents.EMPTY).copyInto(upgrades);
            upgrades.set(slot, value);
            var contents = ItemContainerContents.fromItems(upgrades);
            if (contents.getSlots() == 0) packedItem.remove(VortechsInc.WALL_CLIMBER_UPGRADES.get());
            else packedItem.set(VortechsInc.WALL_CLIMBER_UPGRADES.get(), contents);
        }
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (index < 5) { if (!moveItemStackTo(stack, 5, 41, true)) return ItemStack.EMPTY; }
        else if (PowerCells.CELL_INPUT_RULE.accepts(stack)) { if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY; }
        else if (isClimberUpgrade(stack)) { if (!moveItemStackTo(stack, 1, 5, false)) return ItemStack.EMPTY; }
        else if (index < 32) { if (!moveItemStackTo(stack, 32, 41, false)) return ItemStack.EMPTY; }
        else if (!moveItemStackTo(stack, 1, 32, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }

}
