package com.vortechsinc.power;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import java.util.Map;

public final class RedCopperCableBlock extends BaseEntityBlock {
    public static final MapCodec<RedCopperCableBlock> CODEC = simpleCodec(RedCopperCableBlock::new);
    public static final Map<Direction, BooleanProperty> CONNECTIONS = PipeBlock.PROPERTY_BY_DIRECTION;
    private static final VoxelShape CORE = box(6, 6, 6, 10, 10, 10);
    private static final VoxelShape[] SHAPES = makeShapes();
    private static VoxelShape[] makeShapes() {
        VoxelShape[] arms = {box(6,0,6,10,6,10), box(6,10,6,10,16,10), box(6,6,0,10,10,6),
                box(6,6,10,10,10,16), box(0,6,6,6,10,10), box(10,6,6,16,10,10)};
        VoxelShape[] result = new VoxelShape[64];
        for (int mask = 0; mask < 64; mask++) {
            VoxelShape shape = CORE;
            for (Direction d : Direction.values()) if ((mask & (1 << d.ordinal())) != 0) shape = Shapes.or(shape, arms[d.ordinal()]);
            result[mask] = shape;
        }
        return result;
    }
    public RedCopperCableBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any();
        for (var property : CONNECTIONS.values()) state = state.setValue(property, false);
        registerDefaultState(state);
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { CONNECTIONS.values().forEach(builder::add); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new RedCopperCableEntity(pos, state); }
    private boolean connects(LevelAccessor accessor, BlockPos pos, Direction direction) {
        BlockPos target = pos.relative(direction);
        if (!accessor.hasChunkAt(target)) return false;
        if (accessor.getBlockState(target).getBlock() instanceof RedCopperCableBlock) return true;
        if (!(accessor instanceof Level level)) return false;
        var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, target, direction.getOpposite());
        return energy != null && (energy.canReceive() || energy.canExtract());
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction d : Direction.values()) state = state.setValue(CONNECTIONS.get(d), connects(context.getLevel(), context.getClickedPos(), d));
        return state;
    }
    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.setValue(CONNECTIONS.get(direction), connects(level, pos, direction));
    }
    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos neighbor, boolean moving) {
        BlockState updated = state;
        for (Direction d : Direction.values()) updated = updated.setValue(CONNECTIONS.get(d), connects(level, pos, d));
        if (updated != state) level.setBlock(pos, updated, 2);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction d : Direction.values()) if (state.getValue(CONNECTIONS.get(d))) mask |= 1 << d.ordinal();
        return SHAPES[mask];
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState result = state;
        for (Direction d : Direction.values()) result = result.setValue(CONNECTIONS.get(rotation.rotate(d)), state.getValue(CONNECTIONS.get(d)));
        return result;
    }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState result = state;
        for (Direction d : Direction.values()) result = result.setValue(CONNECTIONS.get(mirror.mirror(d)), state.getValue(CONNECTIONS.get(d)));
        return result;
    }
}
