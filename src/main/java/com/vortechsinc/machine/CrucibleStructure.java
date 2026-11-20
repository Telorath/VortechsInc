package com.vortechsinc.machine;

import com.vortechsinc.VortechsInc;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

final class CrucibleStructure {
    private CrucibleStructure() {}

    static Iterable<BlockPos> around(BlockPos pos) {
        return BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1));
    }

    // The caller supplies a shell member, so the opposite position must also be on the shell.
    static CrucibleControllerEntity controllerAt(ServerLevel level, BlockPos center, BlockPos member) {
        if (center.equals(member) || !level.hasChunkAt(center) || !level.getBlockState(center).isAir()) return null;
        BlockPos opposite = center.offset(center.subtract(member));
        if (!level.hasChunkAt(opposite)) return null;
        var oppositeState = level.getBlockState(opposite);
        if (!oppositeState.is(VortechsInc.CRUCIBLE_FRAME.get())
                && !oppositeState.is(VortechsInc.CRUCIBLE_CONTROLLER.get())) return null;

        BlockPos controller = null;
        for (BlockPos pos : around(center)) {
            if (pos.equals(center)) continue;
            if (!level.hasChunkAt(pos)) return null;
            var state = level.getBlockState(pos);
            if (state.is(VortechsInc.CRUCIBLE_FRAME.get())) continue;
            if (!state.is(VortechsInc.CRUCIBLE_CONTROLLER.get()) || controller != null) return null;
            controller = pos.immutable();
        }
        if (controller != null && level.getBlockEntity(controller) instanceof CrucibleControllerEntity entity
                && !entity.isRemoved()) return entity;
        return null;
    }
}
