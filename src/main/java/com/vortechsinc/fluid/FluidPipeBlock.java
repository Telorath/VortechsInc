package com.vortechsinc.fluid;

import com.vortechsinc.VortechsInc;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

public final class FluidPipeBlock extends PipeBlock {
    public FluidPipeBlock(Properties properties) {
        super(6, properties);
        BlockState state = stateDefinition.any();
        for (BooleanProperty connection : PROPERTY_BY_DIRECTION.values()) state = state.setValue(connection, false);
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        PROPERTY_BY_DIRECTION.values().forEach(builder::add);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction direction : Direction.values()) {
            state = state.setValue(PROPERTY_BY_DIRECTION.get(direction),
                    connects(context.getLevel(), context.getClickedPos().relative(direction), direction.getOpposite()));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return state.setValue(PROPERTY_BY_DIRECTION.get(direction), connects(level, neighborPos, direction.getOpposite()));
    }

    private static boolean connects(LevelReader level, BlockPos pos, Direction face) {
        if (!level.hasChunkAt(pos)) return false;
        if (level.getBlockState(pos).getBlock() instanceof FluidPipeBlock) return true;
        return level instanceof Level world && world.getCapability(Capabilities.Fluid.BLOCK, pos, face) != null;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState rotated = state;
        for (Direction direction : Direction.values()) {
            rotated = rotated.setValue(PROPERTY_BY_DIRECTION.get(rotation.rotate(direction)),
                    state.getValue(PROPERTY_BY_DIRECTION.get(direction)));
        }
        return rotated;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = state;
        for (Direction direction : Direction.values()) {
            mirrored = mirrored.setValue(PROPERTY_BY_DIRECTION.get(mirror.mirror(direction)),
                    state.getValue(PROPERTY_BY_DIRECTION.get(direction)));
        }
        return mirrored;
    }

    static void distribute(Level level, BlockPos sourcePos, ResourceHandler<FluidResource> source,
            boolean collector, int amount) {
        ArrayDeque<Connection> pending = new ArrayDeque<>();
        Set<BlockPos> visitedPipes = new HashSet<>();
        if (collector) {
            for (Direction direction : Direction.values()) {
                if (direction == Direction.DOWN) continue;
                pending.add(new Connection(sourcePos.relative(direction), direction.getOpposite()));
            }
        } else {
            pending.add(new Connection(sourcePos.below(), Direction.UP));
        }

        int remaining = amount;
        while (remaining > 0 && !pending.isEmpty()) {
            Connection connection = pending.removeFirst();
            BlockPos pos = connection.pos();
            if (pos.equals(sourcePos) || !level.hasChunkAt(pos)) continue;

            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof FluidPipeBlock) {
                if (!visitedPipes.add(pos)) continue;
                for (Direction direction : Direction.values()) {
                    if (direction != connection.face()) {
                        pending.add(new Connection(pos.relative(direction), direction.getOpposite()));
                    }
                }
            } else {
                // Tank-to-tank gravity flow prevents a pipe loop from circulating stored fluid.
                if (!collector && state.is(VortechsInc.BLUE_IRON_TANK.get()) && pos.getY() >= sourcePos.getY()) continue;
                var target = level.getCapability(Capabilities.Fluid.BLOCK, pos, connection.face());
                remaining -= ResourceHandlerUtil.move(source, target, fluid -> true, remaining, null);
            }
        }
    }

    private record Connection(BlockPos pos, Direction face) {}
}
