package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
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

public final class ChainsawItem extends Item {
    public static final int BASE_POWER_COST = 200;
    public ChainsawItem(Properties properties) { super(properties.stacksTo(1)); }
    public int currentPowerCost(ItemStack stack) { return BASE_POWER_COST; }
    private boolean powered(ItemStack stack) { return PowerCells.hasCharge(PowerCells.installed(stack), currentPowerCost(stack)); }
    private boolean effective(BlockState state) { return state.is(BlockTags.MINEABLE_WITH_AXE); }
    @Override public float getDestroySpeed(ItemStack stack, BlockState state) {
        return powered(stack) && effective(state) ? 6f : 1f;
    }
    @Override public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        return powered(stack) && effective(state) && !state.is(BlockTags.INCORRECT_FOR_IRON_TOOL);
    }
    @Override public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        if (!level.isClientSide() && !(miner instanceof Player p && p.isCreative())
                && state.getDestroySpeed(level, pos) > 0) {
            ItemStack cell = PowerCells.installed(stack);
            if (PowerCells.consume(cell, currentPowerCost(stack))) PowerCells.install(stack, cell);
        }
        return true;
    }
    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : 40;
        if (player instanceof ServerPlayer server) server.openMenu(new SimpleMenuProvider(
                (id, inv, owner) -> new ChainsawMenu(id, inv, slot), Component.translatable("screen.vortechsinc.chainsaw")),
                buffer -> buffer.writeVarInt(slot));
        return InteractionResult.SUCCESS;
    }
    @Override public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() != null && context.getPlayer().isShiftKeyDown())
            return use(context.getLevel(), context.getPlayer(), context.getHand());
        return InteractionResult.PASS;
    }
    @Override public boolean isBarVisible(ItemStack stack) { return !PowerCells.installed(stack).isEmpty(); }
    @Override public int getBarWidth(ItemStack stack) {
        return PowerCells.barWidth(PowerCells.installed(stack), 13);
    }
    @Override public int getBarColor(ItemStack stack) { return 0xdb6247; }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, java.util.function.Consumer<Component> lines, TooltipFlag flags) {
        ItemStack cell = PowerCells.installed(stack);
        lines.accept(cell.isEmpty() ? Component.translatable("tooltip.vortechsinc.no_cell") :
                Component.translatable("tooltip.vortechsinc.charge", PowerCells.charge(cell), PowerCells.capacity(cell)));
        lines.accept(Component.translatable("tooltip.vortechsinc.swap"));
    }
}
