package com.vortechsinc.power;

import com.vortechsinc.VortechsInc;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

public final class FuelGeneratorMenu extends AbstractContainerMenu {
    public final FuelGeneratorEntity entity;
    public final ContainerData data;
    public FuelGeneratorMenu(int id, Inventory inv, BlockPos pos) {
        this(id, inv, (FuelGeneratorEntity) inv.player.level().getBlockEntity(pos), new SimpleContainerData(4));
    }
    public FuelGeneratorMenu(int id, Inventory inv, FuelGeneratorEntity entity, ContainerData data) {
        super(VortechsInc.GENERATOR_MENU.get(), id); this.entity = entity; this.data = data;
        addSlot(new SlotItemHandler(entity.items, 0, 52, 35));
        addSlot(new SlotItemHandler(entity.items, 1, 112, 35) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(inv, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, 8 + col * 18, 142));
        addDataSlots(data);
    }
    @Override public boolean stillValid(Player player) {
        return !entity.isRemoved() && player.level().getBlockEntity(entity.getBlockPos()) == entity
                && player.distanceToSqr(entity.getBlockPos().getCenter()) <= 64;
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (index < 2) { if (!moveItemStackTo(stack, 2, 38, true)) return ItemStack.EMPTY; }
        else if (FuelGeneratorEntity.fuelTime(stack) > 0) { if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY; }
        else if (index < 29) { if (!moveItemStackTo(stack, 29, 38, false)) return ItemStack.EMPTY; }
        else if (!moveItemStackTo(stack, 2, 29, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack); return original;
    }
}
