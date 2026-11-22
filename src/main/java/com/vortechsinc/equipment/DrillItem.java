package com.vortechsinc.equipment;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.RegistryLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class DrillItem extends Item {
    public static final int BASE_POWER_COST = 200;
    public DrillItem(Properties properties) { super(properties.stacksTo(1)); }
    public int currentPowerCost(ItemStack stack) {
        return currentPowerCost(DrillModule.MOTOR.isInstalled(stack));
    }
    public int currentPowerCost(boolean motorInstalled) { return motorInstalled ? BASE_POWER_COST * 5 : BASE_POWER_COST; }
    private boolean powered(ItemStack stack) { return PowerCells.hasCharge(PowerCells.installed(stack), currentPowerCost(stack)); }
    private boolean effective(BlockState state) { return state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(BlockTags.MINEABLE_WITH_SHOVEL); }
    @Override public float getDestroySpeed(ItemStack stack, BlockState state) {
        if (!effective(state) || !powered(stack)) return 1f;
        return (DrillModule.MOTOR.isInstalled(stack) ? ToolMaterial.DIAMOND : ToolMaterial.IRON).speed();
    }
    @Override public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        ToolMaterial head = DrillModule.HEAD.isInstalled(stack) ? ToolMaterial.DIAMOND : ToolMaterial.IRON;
        return effective(state) && !state.is(head.incorrectBlocksForDrops()) && powered(stack);
    }
    @Override public int getEnchantmentLevel(ItemInstance stack, Holder<Enchantment> enchantment) {
        return arcanaEnchantments(stack).getLevel(enchantment);
    }
    @Override public ItemEnchantments getAllEnchantments(ItemStack stack, RegistryLookup<Enchantment> lookup) {
        return arcanaEnchantments(stack);
    }
    @Override public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return false;
    }
    private static ItemEnchantments arcanaEnchantments(ItemInstance stack) {
        // Expose gameplay effects without adding a second enchantment component to the drill.
        ItemStackTemplate arcana = DrillModule.ARCANA.installedTemplate(stack);
        return arcana == null ? ItemEnchantments.EMPTY : arcana.getTagEnchantments();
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
    @Override public int getBarWidth(ItemStack stack) {
        return PowerCells.barWidth(PowerCells.installed(stack), 13);
    }
    @Override public int getBarColor(ItemStack stack) { return 0xdb6247; }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, java.util.function.Consumer<Component> lines, TooltipFlag flags) {
        ItemStack cell = PowerCells.installed(stack);
        lines.accept(cell.isEmpty() ? Component.translatable("tooltip.vortechsinc.no_cell") :
                Component.translatable("tooltip.vortechsinc.charge", PowerCells.charge(cell), PowerCells.capacity(cell)));
        lines.accept(Component.translatable("tooltip.vortechsinc.drill.swap"));
    }
}
