package com.vortechsinc.machine;

import com.vortechsinc.VortechsInc;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Stateless port. The controller owns all energy and the shared receive limit. */
public final class CrucibleFrameEntity extends BlockEntity {
    private final EnergyHandler energy = new EnergyHandler() {
        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount <= 0 || isRemoved() || !(level instanceof ServerLevel server)) return 0;

            int offered = Math.min(amount, CrucibleControllerEntity.RECEIVE_PER_TICK);
            int accepted = 0;
            // A shared frame visits centers in a fixed order and offers only the remaining energy.
            for (BlockPos center : CrucibleStructure.around(worldPosition)) {
                CrucibleControllerEntity controller = CrucibleStructure.controllerAt(server, center, worldPosition);
                if (controller != null && !controller.hasOtherCenter(server, center)) {
                    accepted += controller.receiveEnergy(offered - accepted, transaction);
                    if (accepted == offered) break;
                }
            }
            return accepted;
        }

        @Override public int extract(int amount, TransactionContext transaction) { return 0; }
        @Override public long getAmountAsLong() { return 0; }
        // Like a cable, advertise an input window while keeping the endpoint stable during assembly changes.
        @Override public long getCapacityAsLong() { return CrucibleControllerEntity.RECEIVE_PER_TICK; }
    };

    public CrucibleFrameEntity(BlockPos pos, BlockState state) {
        super(VortechsInc.CRUCIBLE_FRAME_ENTITY.get(), pos, state);
    }

    public EnergyHandler energy() {
        return energy;
    }
}
