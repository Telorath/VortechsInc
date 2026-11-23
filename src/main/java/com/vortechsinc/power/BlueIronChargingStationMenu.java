package com.vortechsinc.power;

import com.vortechsinc.VortechsInc;
import com.vortechsinc.equipment.PowerCells;
import com.vortechsinc.transfer.MenuSlotTransfers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class BlueIronChargingStationMenu extends AbstractContainerMenu {
    public final BlueIronChargingStationEntity entity;
    public final ContainerData data;

    public BlueIronChargingStationMenu(int id, Inventory inventory, BlockPos pos) {
        this(id, inventory, (BlueIronChargingStationEntity) inventory.player.level().getBlockEntity(pos), new SimpleContainerData(3));
    }

    public BlueIronChargingStationMenu(int id, Inventory inventory, BlueIronChargingStationEntity entity, ContainerData data) {
        super(VortechsInc.BLUE_IRON_CHARGER_MENU.get(), id);
        this.entity = entity;
        this.data = data;
        addSlot(new Slot(entity.items, 0, 44, 25) {
            @Override public boolean mayPlace(ItemStack stack) { return entity.canAcceptInput(stack); }
            @Override public int getMaxStackSize() { return entity.items.getSlotLimit(0); }
        });
        addSlot(new Slot(entity.items, 1, 80, 25) {
            @Override public boolean mayPlace(ItemStack stack) { return PowerCells.CELL_INPUT_RULE.accepts(stack) && entity.items.getStackInSlot(1).isEmpty(); }
            @Override public int getMaxStackSize() { return 1; }
        });
        addSlot(PowerCells.CELL_INPUT_RULE.createSlot(entity.items, 2, 116, 25, 64));
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(inventory, 9 + row * 9 + col, 8 + col * 18, 108 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 166));
        addDataSlots(data);
    }

    public int storedEnergy() { return (data.get(1) << 16) | (data.get(0) & 0xffff); }
    public int status() { return data.get(2); }

    @Override public boolean stillValid(Player player) {
        return !entity.isRemoved() && player.level().getBlockEntity(entity.getBlockPos()) == entity
                && player.distanceToSqr(entity.getBlockPos().getX() + .5, entity.getBlockPos().getY() + .5, entity.getBlockPos().getZ() + .5) <= 64;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (index < 3) {
            if (!moveItemStackTo(stack, 3, 39, true)) return ItemStack.EMPTY;
        } else if (PowerCells.CELL_INPUT_RULE.accepts(stack)) {
            if (!MenuSlotTransfers.insert(this, stack, 0, 1)) return ItemStack.EMPTY;
        } else if (index < 30) {
            if (!moveItemStackTo(stack, 30, 39, false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 3, 30, false)) return ItemStack.EMPTY;
        MenuSlotTransfers.writeRemainder(slot, stack);
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return original;
    }
}
