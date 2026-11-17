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

    public CellEnergy(ItemAccess access) {
        this(access, null);
    }

    public CellEnergy(ItemAccess access, LongSupplier tickSource) {
        super(access, com.vortechsinc.VortechsInc.CELL_CHARGE.get(), PowerCells.CAPACITY, PowerCells.TRANSFER, 0);
        this.tickSource = tickSource;
    }

    @Override protected int getAmountFrom(net.neoforged.neoforge.transfer.item.ItemResource resource) {
        return resource.is(com.vortechsinc.VortechsInc.POWER_CELL.get())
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
        int inserted = super.insert(Math.min(amount, Math.max(0, PowerCells.TRANSFER - used)), transaction);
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
