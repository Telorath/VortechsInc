package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import com.vortechsinc.transfer.ItemInputRule;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class DrillMenu extends AbstractContainerMenu {
    private static final int BATTERY_SLOT = 0;
    private static final int MAIN_INVENTORY_START = 1;
    private static final int HOTBAR_START = MAIN_INVENTORY_START + 27;
    private static final int PLAYER_INVENTORY_END = HOTBAR_START + 9;
    private static final int MOTOR_SLOT = PLAYER_INVENTORY_END;

    private final Inventory inventory;
    private final int toolSlot;
    private final ItemStack tool;
    public final Container cell;
    public int miningCost() { return VortechsInc.DRILL.get().currentPowerCost(slots.get(MOTOR_SLOT).hasItem()); }

    public DrillMenu(int id, Inventory inv, int toolSlot) {
        super(VortechsInc.DRILL_MENU.get(), id);
        this.inventory = inv;
        this.toolSlot = toolSlot;
        this.tool = toolSlot >= 0 && toolSlot < inv.getContainerSize() ? inv.getItem(toolSlot) : ItemStack.EMPTY;

        cell = moduleInventory(PowerCells.CELL_INPUT_RULE, () -> PowerCells.installed(tool),
                stack -> PowerCells.install(tool, stack));
        addSlot(PowerCells.CELL_INPUT_RULE.createSlot(cell, 0, 20, 32, 1));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addPlayerSlot(9 + row * 9 + col, 8 + col * 18, 84 + row * 18);
        }
        for (int col = 0; col < 9; col++) addPlayerSlot(col, 8 + col * 18, 142);
        addModuleSlot(DrillModule.MOTOR, 60);
        addModuleSlot(DrillModule.HEAD, 100);
        addModuleSlot(DrillModule.ARCANA, 140);
    }

    private void addModuleSlot(DrillModule module, int x) {
        Container storage = moduleInventory(module.inputRule, () -> module.installed(tool),
                stack -> module.install(tool, stack));
        addSlot(module.inputRule.createSlot(storage, 0, x, 32, 1));
    }

    private Container moduleInventory(ItemInputRule rule, Supplier<ItemStack> read, Consumer<ItemStack> write) {
        // Client slots are synchronized mirrors. Server slots operate on the bound drill.
        if (inventory.player.level().isClientSide()) return new SimpleContainer(1);
        return new SimpleContainer(1) {
            @Override public ItemStack getItem(int slot) {
                return stillValid(inventory.player) ? read.get() : ItemStack.EMPTY;
            }

            @Override public void setItem(int slot, ItemStack stack) {
                if (!stillValid(inventory.player) || (!stack.isEmpty() && !rule.accepts(stack))) return;
                write.accept(stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
                inventory.setChanged();
            }

            @Override public ItemStack removeItem(int slot, int amount) {
                if (amount <= 0) return ItemStack.EMPTY;
                ItemStack result = getItem(slot);
                if (!result.isEmpty()) setItem(slot, ItemStack.EMPTY);
                return result;
            }
        };
    }

    private void addPlayerSlot(int inventoryIndex, int x, int y) {
        addSlot(new Slot(inventory, inventoryIndex, x, y) {
            @Override public boolean mayPickup(Player player) { return inventoryIndex != toolSlot; }
            @Override public boolean mayPlace(ItemStack stack) { return inventoryIndex != toolSlot; }
        });
    }

    @Override public void clicked(int slotId, int button, ContainerInput type, Player player) {
        if (!stillValid(player) || (type == ContainerInput.SWAP && button == toolSlot)) return;
        super.clicked(slotId, button, type, player);
    }

    @Override public boolean stillValid(Player player) {
        return player.isAlive() && (player.level().isClientSide()
                || (tool.is(VortechsInc.DRILL.get()) && inventory.getItem(toolSlot) == tool));
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;

        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index == BATTERY_SLOT || index >= PLAYER_INVENTORY_END) {
            if (!moveItemStackTo(stack, MAIN_INVENTORY_START, PLAYER_INVENTORY_END, true)) return ItemStack.EMPTY;
        } else {
            int moduleSlot = matchingModuleSlot(stack);
            if (moduleSlot >= 0) {
                if (!moveItemStackTo(stack, moduleSlot, moduleSlot + 1, false)) return ItemStack.EMPTY;
            } else if (index < HOTBAR_START) {
                if (!moveItemStackTo(stack, HOTBAR_START, PLAYER_INVENTORY_END, false)) return ItemStack.EMPTY;
            } else if (!moveItemStackTo(stack, MAIN_INVENTORY_START, HOTBAR_START, false)) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.set(stack);
        slot.onTake(player, stack);
        return original;
    }

    private int matchingModuleSlot(ItemStack stack) {
        if (slots.get(BATTERY_SLOT).mayPlace(stack)) return BATTERY_SLOT;
        for (int index = PLAYER_INVENTORY_END; index < slots.size(); index++) {
            if (slots.get(index).mayPlace(stack)) return index;
        }
        return -1;
    }
}
