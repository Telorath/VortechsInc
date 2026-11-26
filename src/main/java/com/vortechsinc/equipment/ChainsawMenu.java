package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import net.minecraft.world.entity.player.Inventory;

public final class ChainsawMenu extends HeldCellMenu {
    public ChainsawMenu(int id, Inventory inventory, int toolSlot) {
        super(VortechsInc.CHAINSAW_MENU.get(), id, inventory, toolSlot, VortechsInc.CHAINSAW.get());
    }

    public int currentPowerCost() {
        return VortechsInc.CHAINSAW.get().currentPowerCost(tool);
    }
}
