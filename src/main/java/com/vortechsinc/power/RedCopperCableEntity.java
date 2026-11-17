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
    private record RouteCache(long tick, long topologyVersion, List<RedCopperCableEntity> network, List<Endpoint> endpoints) {}
    private static volatile long topologyVersion;
    private Budget budget;
    private RouteCache routeCache;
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

    /** Called when cable connectivity or an adjacent block's capability may have changed. */
    public static void invalidateRouteCaches() { topologyVersion++; }

    @Override public void onLoad() {
        super.onLoad();
        invalidateRouteCaches();
    }

    private int route(int amount, TransactionContext transaction, Direction incoming) {
        if (amount <= 0 || level == null || level.isClientSide() || isRemoved()) return 0;
        long tick = level.getGameTime();
        RouteCache cache = routeCache;
        long version = topologyVersion;
        if (cache == null || cache.tick() != tick || cache.topologyVersion() != version) {
            cache = discoverNetwork(tick, version);
            if (cache == null) return 0;
            for (RedCopperCableEntity cable : cache.network()) cable.routeCache = cache;
        }
        List<RedCopperCableEntity> network = cache.network();
        List<Endpoint> endpoints = cache.endpoints();
        Set<Budget> budgets = Collections.newSetFromMap(new IdentityHashMap<>());
        int used = 0;
        for (RedCopperCableEntity cable : network) {
            if (cable.isRemoved() || cable.level != level) return 0;
            if (ROUTING.get().contains(cable)) return 0;
            if (cable.budget != null && cable.budget.tick() == tick && budgets.add(cable.budget))
                used = Math.min(TRANSFER, used + cable.budget.transferred());
        }
        int offered = Math.min(amount, TRANSFER - used);
        if (offered <= 0 || endpoints.isEmpty()) return 0;
        BlockPos source = incoming == null ? null : worldPosition.relative(incoming);
        Set<RedCopperCableEntity> active = ROUTING.get();
        active.addAll(network);
        int accepted = 0;
        try {
            int offset = (int) Math.floorMod(tick, endpoints.size());
            for (int i = 0; i < endpoints.size() && accepted < offered; i++) {
                int remaining = offered - accepted;
                Endpoint endpoint = endpoints.get((i + offset) % endpoints.size());
                if (endpoint.pos().equals(source)
                        || endpoint.storage().getAmountAsLong() >= endpoint.storage().getCapacityAsLong()) continue;
                int received = endpoint.storage().insert(remaining, transaction);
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

    private RouteCache discoverNetwork(long tick, long version) {
        List<RedCopperCableEntity> network = new ArrayList<>();
        List<Endpoint> endpoints = new ArrayList<>();
        Set<EnergyHandler> seenEndpoints = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> pending = new ArrayDeque<>();
        pending.add(worldPosition);
        visited.add(worldPosition);
        while (!pending.isEmpty()) {
            BlockPos pos = pending.removeFirst();
            if (!(level.getBlockEntity(pos) instanceof RedCopperCableEntity cable) || cable.isRemoved()) continue;
            network.add(cable);
            if (network.size() > MAX_NETWORK_SIZE) return null;
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (!level.hasChunkAt(next)) continue;
                if (level.getBlockEntity(next) instanceof RedCopperCableEntity) {
                    if (visited.add(next)) pending.addLast(next);
                } else {
                    EnergyHandler endpoint = level.getCapability(Capabilities.Energy.BLOCK, next, direction.getOpposite());
                    if (endpoint != null && seenEndpoints.add(endpoint)) endpoints.add(new Endpoint(next, endpoint));
                }
            }
        }
        // Keep ordering independent of which cable/face a generator entered this tick.
        endpoints.sort(Comparator.comparingLong(endpoint -> endpoint.pos().asLong()));
        return new RouteCache(tick, version, List.copyOf(network), List.copyOf(endpoints));
    }

    private final class BudgetJournal extends SnapshotJournal<Budget> {
        @Override protected Budget createSnapshot() { return budget; }
        @Override protected void revertToSnapshot(Budget snapshot) { budget = snapshot; }
    }
}
