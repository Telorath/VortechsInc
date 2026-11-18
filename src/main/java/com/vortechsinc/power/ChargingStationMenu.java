package com.vortechsinc.power;

import com.vortechsinc.VortechsInc;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class ChargingStationMenu extends AbstractContainerMenu {
    public final ChargingStationEntity entity;
    public final ContainerData data;
    public ChargingStationMenu(int id, Inventory inv, BlockPos pos) {
        this(id, inv, (ChargingStationEntity) inv.player.level().getBlockEntity(pos), new SimpleContainerData(2));
    }
    public ChargingStationMenu(int id, Inventory inv, ChargingStationEntity entity, ContainerData data) {
        super(VortechsInc.CHARGER_MENU.get(), id); this.entity = entity; this.data = data;
        addSlot(new Slot(entity.items, 0, 80, 30) {
            @Override public int getMaxStackSize() { return entity.items.getSlotLimit(0); }
            @Override public boolean mayPlace(ItemStack stack) { return entity.items.canPlaceItem(0, stack); }
        });
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(inv, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, 8 + col * 18, 142));
        addDataSlots(data);
    }
    @Override public boolean stillValid(Player player) {
        return !entity.isRemoved() && player.level().getBlockEntity(entity.getBlockPos()) == entity
                && player.distanceToSqr(entity.getBlockPos().getX() + .5, entity.getBlockPos().getY() + .5, entity.getBlockPos().getZ() + .5) <= 64;
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (index < 1) { if (!moveItemStackTo(stack, 1, 37, true)) return ItemStack.EMPTY; }
        else if (com.vortechsinc.equipment.PowerCells.compatible(stack)) { if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY; }
        else if (index < 28) { if (!moveItemStackTo(stack, 28, 37, false)) return ItemStack.EMPTY; }
        else if (!moveItemStackTo(stack, 1, 28, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack); return original;
    }
}
