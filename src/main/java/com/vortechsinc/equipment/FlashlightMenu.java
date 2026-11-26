package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;

public final class FlashlightMenu extends HeldCellMenu {
    private final DataSlot powered;

    public FlashlightMenu(int id, Inventory inventory, int toolSlot) {
        super(VortechsInc.FLASHLIGHT_MENU.get(), id, inventory, toolSlot, VortechsInc.FLASHLIGHT.get());
        powered = addDataSlot(inventory.player.level().isClientSide() ? DataSlot.standalone() : new DataSlot() {
            @Override public int get() { return FlashlightItem.isOn(tool) ? 1 : 0; }
            @Override public void set(int value) {}
        });
    }

    @Override
    protected void saveCell(ItemStack cell) {
        super.saveCell(cell);
        FlashlightItem.switchOff(tool);
        tool.remove(VortechsInc.FLASHLIGHT_DRAIN_REMAINDER.get());
    }

    public int status() {
        ItemStack installed = cell.getItem(0);
        if (installed.isEmpty()) return 0;
        if (PowerCells.charge(installed) == 0) return 2;
        return powered.get() != 0 ? 3 : 1;
    }
}
