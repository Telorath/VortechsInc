package com.vortechsinc.machine;

import com.vortechsinc.VortechsInc;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import com.vortechsinc.transfer.ItemInputRule;
import com.vortechsinc.transfer.ValidatedItemSlot;

public final class CrucibleMenu extends AbstractContainerMenu {
    private static final int FIRST_PLAYER_SLOT = CrucibleControllerEntity.SLOT_COUNT;
    private static final int FIRST_HOTBAR_SLOT = FIRST_PLAYER_SLOT + 27;
    private static final int END_PLAYER_SLOTS = FIRST_HOTBAR_SLOT + 9;

    private final CrucibleControllerEntity controller;
    private final ContainerData data;

    public CrucibleMenu(int id, Inventory inventory) {
        this(id, inventory, null, new SimpleContainerData(CrucibleControllerEntity.DATA_COUNT));
    }

    CrucibleMenu(int id, Inventory inventory, CrucibleControllerEntity controller, ContainerData data) {
        super(VortechsInc.CRUCIBLE_MENU.get(), id);
        this.controller = controller;
        this.data = data;
        Container items = controller == null ? new SimpleContainer(CrucibleControllerEntity.SLOT_COUNT) : controller.items;
        ItemInputRule inputRule = controller == null
                ? new ItemInputRule((world, stack) -> CrucibleControllerEntity.acceptsInput(world, stack))
                : controller.inputRule;
        addSlot(inputRule.createSlot(items, CrucibleControllerEntity.FIRST_INPUT, 32, 38, inventory.player.level()));
        addSlot(inputRule.createSlot(items, CrucibleControllerEntity.SECOND_INPUT, 54, 38, inventory.player.level()));
        addSlot(ValidatedItemSlot.output(items, CrucibleControllerEntity.OUTPUT, 113, 38));
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, 94 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 152));
        }
        addDataSlots(data);
    }

    public int progress() { return data.get(0); }
    public int duration() { return data.get(1); }
    public int energy() { return data.get(2); }
    public int status() { return data.get(3); }

    @Override
    public boolean stillValid(Player player) {
        if (controller == null) return true;
        var pos = controller.getBlockPos();
        return !controller.isRemoved() && player.level().getBlockEntity(pos) == controller
                && player.isWithinBlockInteractionRange(pos, 4.0);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = getSlot(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if (index < FIRST_PLAYER_SLOT) {
            if (!moveItemStackTo(stack, FIRST_PLAYER_SLOT, END_PLAYER_SLOTS, true)) return ItemStack.EMPTY;
        } else {
            moveToInputs(stack);
            if (stack.getCount() == original.getCount()) {
                boolean moved = index < FIRST_HOTBAR_SLOT
                        ? moveItemStackTo(stack, FIRST_HOTBAR_SLOT, END_PLAYER_SLOTS, false)
                        : moveItemStackTo(stack, FIRST_PLAYER_SLOT, FIRST_HOTBAR_SLOT, false);
                if (!moved) return ItemStack.EMPTY;
            }
        }

        slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        slot.onTake(player, stack);
        return original;
    }

    private void moveToInputs(ItemStack stack) {
        // LegacyInventory returns copies, so merge via Slot.safeInsert to write the new count back.
        for (int index = 0; index < CrucibleControllerEntity.OUTPUT && !stack.isEmpty(); index++) {
            Slot input = getSlot(index);
            if (ItemStack.isSameItemSameComponents(input.getItem(), stack)) input.safeInsert(stack);
        }
        for (int index = 0; index < CrucibleControllerEntity.OUTPUT && !stack.isEmpty(); index++) {
            Slot input = getSlot(index);
            if (!input.hasItem()) input.safeInsert(stack);
        }
    }
}
