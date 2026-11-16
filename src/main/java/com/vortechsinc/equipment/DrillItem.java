package com.vortechsinc.equipment;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import java.util.List;

public final class DrillItem extends Item {
    public DrillItem(Properties properties) { super(properties.stacksTo(1)); }
    private boolean effective(BlockState state) { return state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(BlockTags.MINEABLE_WITH_SHOVEL); }
    @Override public float getDestroySpeed(ItemStack stack, BlockState state) {
        return PowerCells.powered(stack) && effective(state) ? 6f : 1f;
    }
    @Override public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        return PowerCells.powered(stack) && effective(state) && !state.is(BlockTags.INCORRECT_FOR_IRON_TOOL);
    }
    @Override public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        if (!level.isClientSide() && !(miner instanceof Player p && p.isCreative())
                && state.getDestroySpeed(level, pos) > 0 && PowerCells.powered(stack)) MiningCharges.record(stack, level, pos, state);
        return true;
    }
    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : 40;
        if (player instanceof ServerPlayer server) server.openMenu(new SimpleMenuProvider(
                (id, inv, owner) -> new DrillMenu(id, inv, slot), Component.translatable("screen.vortechsinc.drill")),
                buffer -> buffer.writeVarInt(slot));
        return InteractionResult.SUCCESS;
    }
    @Override public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() != null && context.getPlayer().isShiftKeyDown())
            return use(context.getLevel(), context.getPlayer(), context.getHand());
        return InteractionResult.PASS;
    }
    @Override public boolean isBarVisible(ItemStack stack) { return !PowerCells.installed(stack).isEmpty(); }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13f * PowerCells.charge(PowerCells.installed(stack)) / PowerCells.CAPACITY); }
    @Override public int getBarColor(ItemStack stack) { return 0xdb6247; }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, java.util.function.Consumer<Component> lines, TooltipFlag flags) {
        ItemStack cell = PowerCells.installed(stack);
        lines.accept(cell.isEmpty() ? Component.translatable("tooltip.vortechsinc.no_cell") :
                Component.translatable("tooltip.vortechsinc.charge", PowerCells.charge(cell), PowerCells.CAPACITY));
        lines.accept(Component.translatable("tooltip.vortechsinc.swap"));
    }
}
