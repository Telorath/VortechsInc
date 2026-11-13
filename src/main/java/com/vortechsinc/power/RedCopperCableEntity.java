package com.vortechsinc.power;

import com.vortechsinc.VortechsInc;
import net.minecraft.core.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import java.util.*;

/** Stateless transport: energy stays at its source until a loaded endpoint accepts it. */
public final class RedCopperCableEntity extends BlockEntity {
    public static final int TRANSFER = 200, MAX_NETWORK_SIZE = 4096;
    private record Budget(long tick, int transferred) {}
    private record Endpoint(BlockPos pos, IEnergyStorage storage) {}
    private Budget budget;
    private final IEnergyStorage[] ports = new IEnergyStorage[7];
    // External networks may call back into this one while forwarding. Never recurse through a cable loop.
    private static final ThreadLocal<Set<RedCopperCableEntity>> ROUTING = ThreadLocal.withInitial(HashSet::new);

    public RedCopperCableEntity(BlockPos pos, BlockState state) {
        super(VortechsInc.CABLE_ENTITY.get(), pos, state);
        for (int i = 0; i < ports.length; i++) {
            Direction incoming = i == 6 ? null : Direction.values()[i];
            ports[i] = new IEnergyStorage() {
                public int receiveEnergy(int amount, boolean simulate) { return route(amount, simulate, incoming); }
                public int extractEnergy(int amount, boolean simulate) { return 0; }
                public int getEnergyStored() { return 0; }
                // Advertise a transit window for FE sources that inspect capacity before pushing.
                public int getMaxEnergyStored() { return TRANSFER; }
                public boolean canExtract() { return false; }
                public boolean canReceive() { return true; }
            };
        }
    }
    public IEnergyStorage energy(Direction side) { return ports[side == null ? 6 : side.ordinal()]; }

    private int route(int amount, boolean simulate, Direction incoming) {
        if (amount <= 0 || level == null || level.isClientSide || isRemoved()) return 0;
        long tick = level.getGameTime();
        List<RedCopperCableEntity> network = new ArrayList<>();
        List<Endpoint> endpoints = new ArrayList<>();
        Set<IEnergyStorage> seenEndpoints = Collections.newSetFromMap(new IdentityHashMap<>());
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
                    var endpoint = level.getCapability(Capabilities.EnergyStorage.BLOCK, next, direction.getOpposite());
                    if (endpoint != null && endpoint.canReceive() && seenEndpoints.add(endpoint)) endpoints.add(new Endpoint(next, endpoint));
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
                int received = endpoints.get((i + offset) % endpoints.size()).storage().receiveEnergy(remaining, simulate);
                accepted += Math.clamp(received, 0, remaining);
            }
            if (!simulate && accepted > 0) {
                Budget updated = new Budget(tick, used + accepted);
                for (var cable : network) cable.budget = updated;
            }
            return accepted;
        } finally {
            active.removeAll(network);
            if (active.isEmpty()) ROUTING.remove();
        }
    }
}
