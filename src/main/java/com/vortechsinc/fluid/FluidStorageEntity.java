package com.vortechsinc.fluid;

import com.vortechsinc.VortechsInc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

public final class FluidStorageEntity extends BlockEntity {
    public static final int TANK_CAPACITY = 32_000;
    private static final int TRANSFER_INTERVAL = 20;
    private static final FluidResource WATER = FluidResource.of(Fluids.WATER);

    private final boolean collector;
    private final int capacity;
    private final FluidStacksResourceHandler storage;

    public FluidStorageEntity(BlockPos pos, BlockState state) {
        super(VortechsInc.FLUID_STORAGE_ENTITY.get(), pos, state);
        collector = state.is(VortechsInc.WATER_COLLECTOR.get());
        capacity = collector ? FluidType.BUCKET_VOLUME : TANK_CAPACITY;
        storage = new FluidStacksResourceHandler(1, capacity) {
            @Override
            public boolean isValid(int index, FluidResource resource) {
                return !collector && !isRemoved();
            }

            @Override
            public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
                return isRemoved() ? 0 : super.extract(index, resource, amount, transaction);
            }

            @Override
            protected void onContentsChanged(int index, FluidStack previousContents) {
                setChanged();
            }
        };
    }

    public ResourceHandler<FluidResource> fluidHandler(Direction side) {
        return isRemoved() || (collector && side == Direction.DOWN) ? null : storage;
    }

    static void tick(Level level, BlockPos pos, BlockState state, FluidStorageEntity entity) {
        if (Math.floorMod(level.getGameTime() + pos.hashCode(), TRANSFER_INTERVAL) != 0) return;
        if (entity.collector && entity.storage.getAmountAsInt(0) < FluidType.BUCKET_VOLUME
                && level.getFluidState(pos.below()).isSourceOfType(Fluids.WATER)) {
            entity.storage.set(0, WATER, FluidType.BUCKET_VOLUME);
        }
        int available = entity.storage.getAmountAsInt(0);
        if (available > 0) {
            FluidPipeBlock.distribute(level, pos, entity.storage, entity.collector,
                    Math.min(available, FluidType.BUCKET_VOLUME));
        }
    }

    Component contentsMessage() {
        FluidResource contents = storage.getResource(0);
        Component name = contents.isEmpty() ? Component.translatable("message.vortechsinc.fluid_empty")
                : contents.getHoverName();
        return Component.translatable("message.vortechsinc.fluid_contents", name, storage.getAmountAsInt(0), capacity);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("fluid", FluidStack.OPTIONAL_CODEC, FluidUtil.getStack(storage, 0));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        FluidStack fluid = input.read("fluid", FluidStack.OPTIONAL_CODEC).orElse(FluidStack.EMPTY);
        FluidResource resource = FluidResource.of(fluid);
        if (collector && !resource.equals(WATER)) {
            storage.set(0, FluidResource.EMPTY, 0);
        } else {
            storage.set(0, resource, Math.min(fluid.getAmount(), capacity));
        }
    }
}
