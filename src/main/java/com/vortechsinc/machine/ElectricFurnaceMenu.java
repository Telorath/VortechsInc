package com.vortechsinc.machine;

import com.vortechsinc.VortechsInc;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import com.vortechsinc.transfer.ValidatedItemSlot;
import com.vortechsinc.transfer.MenuSlotTransfers;

public final class ElectricFurnaceMenu extends AbstractContainerMenu {
    public final ElectricFurnaceEntity entity;
    public final ContainerData data;
    public ElectricFurnaceMenu(int id, Inventory inventory, BlockPos pos) {
        this(id, inventory, (ElectricFurnaceEntity) inventory.player.level().getBlockEntity(pos), new SimpleContainerData(4));
    }
    public ElectricFurnaceMenu(int id, Inventory inventory, ElectricFurnaceEntity entity, ContainerData data) {
        super(VortechsInc.FURNACE_MENU.get(), id);
        this.entity = entity; this.data = data;
        addSlot(entity.smeltInput.createSlot(entity.items, 0, 52, 35, inventory.player.level()));
        addSlot(new ValidatedItemSlot(entity.items, 1, 112, 35, stack -> false) {
            @Override public void onTake(Player player, ItemStack stack) {
                if (player instanceof ServerPlayer serverPlayer) entity.awardExperience(serverPlayer);
                super.onTake(player, stack);
            }
        });
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 142));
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
        if (index < 2) {
            if (!moveItemStackTo(stack, 2, 38, true)) return ItemStack.EMPTY;
        } else if (getSlot(0).mayPlace(stack)) {
            if (!MenuSlotTransfers.insert(this, stack, 0, 1)) return ItemStack.EMPTY;
        } else if (index < 29) {
            if (!moveItemStackTo(stack, 29, 38, false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 2, 29, false)) return ItemStack.EMPTY;
        MenuSlotTransfers.writeRemainder(slot, stack);
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return original;
    }
}
