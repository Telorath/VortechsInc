package com.vortechsinc.power;

import com.mojang.serialization.MapCodec;
import com.vortechsinc.VortechsInc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;

public final class ChargingStationBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private final boolean blueIron;
    public ChargingStationBlock(Properties properties) {
        this(properties, false);
    }
    public ChargingStationBlock(Properties properties, boolean blueIron) {
        super(properties); this.blueIron = blueIron;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, LIT); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return blueIron ? new BlueIronChargingStationEntity(pos, state) : new ChargingStationEntity(pos, state);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return blueIron ? createTickerHelper(type, VortechsInc.BLUE_IRON_CHARGER_ENTITY.get(), BlueIronChargingStationEntity::tick)
                : createTickerHelper(type, VortechsInc.CHARGER_ENTITY.get(), ChargingStationEntity::tick);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            if (level.getBlockEntity(pos) instanceof BlueIronChargingStationEntity entity) serverPlayer.openMenu(entity, pos);
            else if (level.getBlockEntity(pos) instanceof ChargingStationEntity entity) serverPlayer.openMenu(entity, pos);
        }
        return InteractionResult.SUCCESS;
    }
    @Override protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean movedByPiston) {
        if (blueIron && level.getBlockEntity(pos) instanceof BlueIronChargingStationEntity entity) entity.dropContents();
        else if (!blueIron && level.getBlockEntity(pos) instanceof ChargingStationEntity entity) entity.dropContents();
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }
}
