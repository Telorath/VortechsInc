package com.vortechsinc.power;

import com.mojang.serialization.MapCodec;
import com.vortechsinc.VortechsInc;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

public final class FuelGeneratorBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty STEAM_UPGRADED = BooleanProperty.create("steam_upgraded");
    public FuelGeneratorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(STEAM_UPGRADED, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, LIT, STEAM_UPGRADED); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new FuelGeneratorEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, VortechsInc.GENERATOR_ENTITY.get(), FuelGeneratorEntity::tick);
    }
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(VortechsInc.STEAM_UPGRADE_KIT.get())) {
            if (!level.isClientSide()) {
                if (state.getValue(STEAM_UPGRADED)) {
                    player.sendOverlayMessage(Component.translatable("message.vortechsinc.steam_upgrade_installed"));
                } else if (level.getBlockEntity(pos) instanceof FuelGeneratorEntity
                        && level.setBlockAndUpdate(pos, state.setValue(STEAM_UPGRADED, true))) {
                    stack.consume(1, player);
                    level.invalidateCapabilities(pos);
                    player.sendOverlayMessage(Component.translatable("message.vortechsinc.steam_upgrade_installed"));
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (state.getValue(STEAM_UPGRADED) && stack.is(Items.WATER_BUCKET)) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof FuelGeneratorEntity entity) {
                var input = entity.waterInput();
                if (input != null && !FluidUtil.interactWithFluidHandler(player, hand, pos, input, null)) {
                    player.sendOverlayMessage(Component.translatable("message.vortechsinc.generator_no_bucket_space"));
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof FuelGeneratorEntity entity) serverPlayer.openMenu(entity, pos);
        return InteractionResult.SUCCESS;
    }
    @Override protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean movedByPiston) {
        if (level.getBlockEntity(pos) instanceof FuelGeneratorEntity entity) entity.dropContents();
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }
}
