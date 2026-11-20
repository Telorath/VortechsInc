package com.vortechsinc.power;

import com.vortechsinc.VortechsInc;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

public final class BatteryBankMenu extends AbstractContainerMenu {
    private final BatteryBankEntity bank;
    private final SimpleContainerData charge;

    public BatteryBankMenu(int id, Inventory inventory) {
        this(id, inventory, null);
    }

    BatteryBankMenu(int id, Inventory inventory, BatteryBankEntity bank) {
        super(VortechsInc.BATTERY_BANK_MENU.get(), id);
        this.bank = bank;
        // Menu data travels as signed shorts, so send the FE value in two parts.
        charge = bank == null ? new SimpleContainerData(2) : new SimpleContainerData(2) {
            @Override
            public int get(int index) {
                return (bank.storedEnergy() >>> (Short.SIZE * index)) & 0xffff;
            }
        };
        addDataSlots(charge);
    }

    public int storedEnergy() {
        return (charge.get(1) << Short.SIZE) | (charge.get(0) & 0xffff);
    }

    @Override
    public boolean stillValid(Player player) {
        if (bank == null) return true;
        var pos = bank.getBlockPos();
        return !bank.isRemoved() && player.level().getBlockEntity(pos) == bank
                && player.isWithinBlockInteractionRange(pos, 4.0);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
