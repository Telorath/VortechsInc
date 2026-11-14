package com.vortechsinc.equipment;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import java.util.Map;
import java.util.WeakHashMap;

/** Budgets belong to the stack, so repeated capability queries cannot bypass the limit. */
public final class CellEnergy implements IEnergyStorage {
    private static final Map<ItemStack, Budget> BUDGETS = new WeakHashMap<>();
    private static final class Budget { long tick = Long.MIN_VALUE; int used; }
    private final ItemStack cell;
    public CellEnergy(ItemStack cell) { this.cell = cell; }
    public int receiveEnergy(int amount, boolean simulate) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) return 0;
        long tick = server.getTickCount();
        Budget budget = BUDGETS.computeIfAbsent(cell, ignored -> new Budget());
        int used = budget.tick == tick ? budget.used : 0;
        int accepted = PowerCells.receive(cell, Math.min(amount, PowerCells.TRANSFER - used), simulate);
        if (!simulate && accepted > 0) { budget.tick = tick; budget.used = used + accepted; }
        return accepted;
    }
    public int extractEnergy(int amount, boolean simulate) { return 0; }
    public int getEnergyStored() { return PowerCells.charge(cell); }
    public int getMaxEnergyStored() { return PowerCells.CAPACITY; }
    public boolean canExtract() { return false; }
    public boolean canReceive() { return cell.getCount() == 1 && PowerCells.compatible(cell) && getEnergyStored() < getMaxEnergyStored(); }
}
