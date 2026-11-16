package com.vortechsinc.equipment;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.ItemAccessEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Transactional item energy capability with a 200 FE/t shared charge budget. */
public final class CellEnergy extends ItemAccessEnergyHandler {
    private record Budget(long tick, int used) {}
    private final BudgetJournal budget = new BudgetJournal();

    public CellEnergy(ItemAccess access) {
        super(access, com.vortechsinc.VortechsInc.CELL_CHARGE.get(), PowerCells.CAPACITY, PowerCells.TRANSFER, 0);
    }

    public boolean receivedAt(long tick) { return budget.value.tick == tick && budget.value.used > 0; }
    public boolean receivedThisTick() {
        var server = ServerLifecycleHooks.getCurrentServer();
        return server != null && receivedAt(server.getTickCount());
    }

    @Override public int insert(int amount, TransactionContext transaction) {
        if (itemAccess.getAmount() != 1) return 0;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) return 0;
        long tick = server.getTickCount();
        int used = budget.value.tick == tick ? budget.value.used : 0;
        int inserted = super.insert(Math.min(amount, Math.max(0, PowerCells.TRANSFER - used)), transaction);
        if (inserted > 0) {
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
