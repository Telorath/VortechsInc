package com.vortechsinc.transfer;

import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class EnergyTransfers {
    private EnergyTransfers() {}
    public static int insert(EnergyHandler handler, int amount, boolean simulate) {
        try (Transaction transaction = Transaction.openRoot()) {
            int inserted = handler.insert(Math.max(0, amount), transaction);
            if (!simulate) transaction.commit();
            return inserted;
        }
    }
    public static int extract(EnergyHandler handler, int amount, boolean simulate) {
        try (Transaction transaction = Transaction.openRoot()) {
            int extracted = handler.extract(Math.max(0, amount), transaction);
            if (!simulate) transaction.commit();
            return extracted;
        }
    }
}
