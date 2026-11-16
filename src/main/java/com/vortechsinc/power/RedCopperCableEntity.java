package com.vortechsinc.power;

import com.vortechsinc.VortechsInc;
import com.vortechsinc.transfer.EnergyTransfers;
import net.minecraft.core.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import java.util.*;

/** Stateless transport: energy stays at its source until a loaded endpoint accepts it. */
public final class RedCopperCableEntity extends BlockEntity {
    public static final int TRANSFER = 200, MAX_NETWORK_SIZE = 4096;
    private record Budget(long tick, int transferred) {}
    private record Endpoint(BlockPos pos, EnergyHandler storage) {}
    private Budget budget;
    private final BudgetJournal budgetJournal = new BudgetJournal();
    private final EnergyHandler[] ports = new EnergyHandler[7];
    // External networks may call back into this one while forwarding. Never recurse through a cable loop.
    private static final ThreadLocal<Set<RedCopperCableEntity>> ROUTING = ThreadLocal.withInitial(HashSet::new);

    public RedCopperCableEntity(BlockPos pos, BlockState state) {
        super(VortechsInc.CABLE_ENTITY.get(), pos, state);
        for (int i = 0; i < ports.length; i++) {
            Direction incoming = i == 6 ? null : Direction.values()[i];
            ports[i] = new EnergyHandler() {
                public int insert(int amount, TransactionContext transaction) { return route(amount, transaction, incoming); }
                public int extract(int amount, TransactionContext transaction) { return 0; }
                public long getAmountAsLong() { return 0; }
                // Advertise a transit window for FE sources that inspect capacity before pushing.
                public long getCapacityAsLong() { return TRANSFER; }
            };
        }
    }
    public EnergyHandler energy(Direction side) { return ports[side == null ? 6 : side.ordinal()]; }

    private int route(int amount, TransactionContext transaction, Direction incoming) {
        if (amount <= 0 || level == null || level.isClientSide() || isRemoved()) return 0;
        long tick = level.getGameTime();
        List<RedCopperCableEntity> network = new ArrayList<>();
        List<Endpoint> endpoints = new ArrayList<>();
        Set<EnergyHandler> seenEndpoints = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<BlockPos> visited = new HashSet<>();
        Set<Budget> budgets = Collections.newSetFromMap(new IdentityHashMap<>());
        ArrayDeque<BlockPos> pending = new ArrayDeque<>();
        pending.add(worldPosition); visited.add(worldPosition);
        BlockPos source = incoming == null ? null : worldPosition.relative(incoming);
        int used = 0;
        while (!pending.isEmpty()) {
            BlockPos pos = pending.removeFirst();
            if (!(level.getBlockEntity(pos) instanceof RedCopperCableEntity cable) || cable.isRemoved()) continue;
            if (ROUTING.get().contains(cable)) return 0;
            network.add(cable);
            if (network.size() > MAX_NETWORK_SIZE) return 0;
            if (cable.budget != null && cable.budget.tick() == tick && budgets.add(cable.budget))
                used = Math.min(TRANSFER, used + cable.budget.transferred());
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (!level.hasChunkAt(next)) continue;
                if (level.getBlockEntity(next) instanceof RedCopperCableEntity) {
                    if (visited.add(next)) pending.addLast(next);
                } else if (!next.equals(source)) {
                    var endpoint = level.getCapability(Capabilities.Energy.BLOCK, next, direction.getOpposite());
                    if (endpoint != null && endpoint.getAmountAsLong() < endpoint.getCapacityAsLong() && seenEndpoints.add(endpoint)) endpoints.add(new Endpoint(next, endpoint));
                }
            }
        }
        int offered = Math.min(amount, TRANSFER - used);
        if (offered <= 0 || endpoints.isEmpty()) return 0;
        // Keep ordering independent of which cable/face a generator entered this tick.
        endpoints.sort(Comparator.comparingLong(endpoint -> endpoint.pos().asLong()));
        Set<RedCopperCableEntity> active = ROUTING.get();
        active.addAll(network);
        int accepted = 0;
        try {
            int offset = (int) Math.floorMod(tick, endpoints.size());
            for (int i = 0; i < endpoints.size() && accepted < offered; i++) {
                int remaining = offered - accepted;
                int received = endpoints.get((i + offset) % endpoints.size()).storage().insert(remaining, transaction);
                accepted += Math.clamp(received, 0, remaining);
            }
            if (accepted > 0) {
                Budget updated = new Budget(tick, used + accepted);
                for (var cable : network) {
                    cable.budgetJournal.updateSnapshots(transaction);
                    cable.budget = updated;
                }
            }
            return accepted;
        } finally {
            active.removeAll(network);
            if (active.isEmpty()) ROUTING.remove();
        }
    }

    private final class BudgetJournal extends SnapshotJournal<Budget> {
        @Override protected Budget createSnapshot() { return budget; }
        @Override protected void revertToSnapshot(Budget snapshot) { budget = snapshot; }
    }
}
