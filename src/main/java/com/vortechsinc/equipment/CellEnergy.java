package com.vortechsinc.equipment;

import java.util.function.LongSupplier;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.ItemAccessEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** FE capability with a per-operation limit, and an optional shared per-tick limit. */
public final class CellEnergy extends ItemAccessEnergyHandler {
    private record Budget(long tick, int used) {}
    private final BudgetJournal budget = new BudgetJournal();
    private final LongSupplier tickSource;
    private final int transferRate;

    public CellEnergy(ItemAccess access) {
        this(access, null);
    }

    public CellEnergy(ItemAccess access, LongSupplier tickSource) {
        this(access, tickSource, cellType(access));
    }

    private CellEnergy(ItemAccess access, LongSupplier tickSource, PowerCellItem cellType) {
        super(access, com.vortechsinc.VortechsInc.CELL_CHARGE.get(), cellType.capacity(), cellType.transferRate(), 0);
        this.tickSource = tickSource;
        this.transferRate = cellType.transferRate();
    }

    private static PowerCellItem cellType(ItemAccess access) {
        if (access.getResource().getItem() instanceof PowerCellItem cellType) return cellType;
        throw new IllegalArgumentException("Cell energy requires a power cell item");
    }

    @Override protected int getAmountFrom(net.neoforged.neoforge.transfer.item.ItemResource resource) {
        return resource.getItem() instanceof PowerCellItem
                ? resource.getOrDefault(com.vortechsinc.VortechsInc.CELL_CHARGE.get(), 0) : 0;
    }

    public boolean receivedAt(long tick) {
        return budget.value.tick == tick && budget.value.used > 0;
    }

    public boolean receivedThisTick() {
        if (tickSource == null) return false;
        long tick = tickSource.getAsLong();
        return receivedAt(tick);
    }

    @Override public int insert(int amount, TransactionContext transaction) {
        long tick = tickSource == null ? Long.MIN_VALUE : tickSource.getAsLong();
        if (itemAccess.getAmount() != 1) return 0;
        int used = tickSource != null && budget.value.tick == tick ? budget.value.used : 0;
        int inserted = super.insert(Math.min(amount, Math.max(0, transferRate - used)), transaction);
        if (inserted > 0 && tickSource != null) {
            budget.updateSnapshots(transaction);
            budget.value = new Budget(tick, used + inserted);
        }
        return inserted;
    }

    private final class BudgetJournal extends SnapshotJournal<Budget> {
        private Budget value = new Budget(Long.MIN_VALUE, 0);
        @Override protected Budget createSnapshot() { return value; }
        @Override protected void revertToSnapshot(Budget snapshot) { value = snapshot; }
    }
}
