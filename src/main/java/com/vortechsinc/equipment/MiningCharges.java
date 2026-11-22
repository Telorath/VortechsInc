package com.vortechsinc.equipment;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;

/** Vanilla calls mineBlock before removal. Settle only after the block actually changes. */
public final class MiningCharges {
    private record Pending(Level level, BlockPos pos, BlockState state, int cost) {}
    private static final Map<ItemStack, ArrayList<Pending>> PENDING = new IdentityHashMap<>();
    private MiningCharges() {}
    public static void record(ItemStack drill, Level level, BlockPos pos, BlockState state) {
        PENDING.computeIfAbsent(drill, ignored -> new ArrayList<>()).add(new Pending(level, pos.immutable(), state, PowerCells.miningCost(drill)));
    }
    public static void settle(ItemStack drill) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        // Integrated-server clients share this class but must never touch server pending work.
        if (server != null && server.isSameThread()) settle(drill, false);
    }
    private static void settle(ItemStack drill, boolean endTick) {
        var pending = PENDING.get(drill);
        if (pending == null) return;
        var costs = new ArrayList<Integer>();
        var iterator = pending.iterator();
        while (iterator.hasNext()) {
            Pending entry = iterator.next();
            boolean removed = entry.level.getBlockState(entry.pos) != entry.state;
            if (removed || endTick) { iterator.remove(); if (removed) costs.add(entry.cost()); }
        }
        if (pending.isEmpty()) PENDING.remove(drill);
        // Remove completed entries before calling the shared service, which also settles pending work.
        for (int cost : costs) PowerCells.consume(drill, cost);
    }
    public static void endTick(ServerTickEvent.Post event) {
        for (ItemStack drill : new ArrayList<>(PENDING.keySet())) settle(drill, true);
    }
}
