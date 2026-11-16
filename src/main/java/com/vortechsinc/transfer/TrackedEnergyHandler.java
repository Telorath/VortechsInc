package com.vortechsinc.transfer;

import java.util.function.LongSupplier;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Energy storage with transaction-aware change notification and an optional shared per-tick input cap. */
public final class TrackedEnergyHandler extends SimpleEnergyHandler {
    private record Budget(long tick, int inserted, int extracted) {}
    private final Runnable changed;
    private final LongSupplier tickSource;
    private final int perTickInput;
    private final int perTickOutput;
    private final BudgetJournal budget = new BudgetJournal();

    public TrackedEnergyHandler(int capacity, int maxInsert, int maxExtract, int perTickInput, int perTickOutput, LongSupplier tickSource, Runnable changed) {
        super(capacity, maxInsert, maxExtract);
        this.perTickInput = perTickInput;
        this.perTickOutput = perTickOutput;
        this.tickSource = tickSource;
        this.changed = changed;
    }

    @Override public int insert(int amount, TransactionContext transaction) {
        if (perTickInput <= 0) return super.insert(amount, transaction);
        long tick = tickSource.getAsLong();
        int used = budget.value.tick == tick ? budget.value.inserted : 0;
        int inserted = super.insert(Math.min(amount, Math.max(0, perTickInput - used)), transaction);
        if (inserted > 0) {
            budget.updateSnapshots(transaction);
            int extracted = budget.value.tick == tick ? budget.value.extracted : 0;
            budget.value = new Budget(tick, used + inserted, extracted);
        }
        return inserted;
    }

    @Override public int extract(int amount, TransactionContext transaction) {
        if (perTickOutput <= 0) return super.extract(amount, transaction);
        long tick = tickSource.getAsLong();
        int used = budget.value.tick == tick ? budget.value.extracted : 0;
        int extracted = super.extract(Math.min(amount, Math.max(0, perTickOutput - used)), transaction);
        if (extracted > 0) {
            budget.updateSnapshots(transaction);
            int inserted = budget.value.tick == tick ? budget.value.inserted : 0;
            budget.value = new Budget(tick, inserted, used + extracted);
        }
        return extracted;
    }

    @Override protected void onEnergyChanged(int previousAmount) { changed.run(); }

    private final class BudgetJournal extends SnapshotJournal<Budget> {
        private Budget value = new Budget(Long.MIN_VALUE, 0, 0);
        @Override protected Budget createSnapshot() { return value; }
        @Override protected void revertToSnapshot(Budget snapshot) { value = snapshot; }
    }
}
