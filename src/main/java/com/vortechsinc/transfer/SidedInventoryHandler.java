package com.vortechsinc.transfer;

import java.util.Objects;
import java.util.function.Predicate;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Transactional single or ranged view with independent insert/extract policy. */
public final class SidedInventoryHandler<T extends Resource> implements ResourceHandler<T> {
    private final ResourceHandler<T> delegate;
    private final int start, end;
    private final boolean insert, extract;
    private final Predicate<T> insertFilter, extractFilter;
    public SidedInventoryHandler(ResourceHandler<T> delegate, int start, int end, boolean insert, boolean extract) {
        this(delegate, start, end, insert, extract, resource -> true, resource -> true);
    }
    public SidedInventoryHandler(ResourceHandler<T> delegate, int start, int end, boolean insert, boolean extract,
            Predicate<T> insertFilter, Predicate<T> extractFilter) {
        this.delegate = delegate; this.start = start; this.end = end; this.insert = insert; this.extract = extract;
        this.insertFilter = insertFilter; this.extractFilter = extractFilter;
    }
    private int slot(int index) { Objects.checkIndex(index, size()); return start + index; }
    @Override public int size() { return end - start; }
    @Override public T getResource(int index) { return delegate.getResource(slot(index)); }
    @Override public long getAmountAsLong(int index) { return delegate.getAmountAsLong(slot(index)); }
    @Override public long getCapacityAsLong(int index, T resource) { return delegate.getCapacityAsLong(slot(index), resource); }
    @Override public boolean isValid(int index, T resource) { return insert && insertFilter.test(resource) && delegate.isValid(slot(index), resource); }
    @Override public int insert(int index, T resource, int amount, TransactionContext tx) { return isValid(index, resource) ? delegate.insert(slot(index), resource, amount, tx) : 0; }
    @Override public int extract(int index, T resource, int amount, TransactionContext tx) { return extract && extractFilter.test(resource) ? delegate.extract(slot(index), resource, amount, tx) : 0; }
}
