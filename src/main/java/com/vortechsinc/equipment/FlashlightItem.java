package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class FlashlightItem extends Item {
    public static final int TARGET_TICKS = 15 * 60 * 20;

    public FlashlightItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static boolean isOn(ItemStack stack) {
        return stack.getOrDefault(VortechsInc.FLASHLIGHT_ON.get(), false) && canToggle(stack);
    }

    public static boolean canToggle(ItemStack stack) {
        return stack.is(VortechsInc.FLASHLIGHT.get()) && PowerCells.charge(PowerCells.installed(stack)) > 0;
    }

    public static InteractionHand emittingHand(Player player) {
        if (!player.isAlive() || player.isSpectator()) return null;
        if (isOn(player.getMainHandItem())) return InteractionHand.MAIN_HAND;
        return isOn(player.getOffhandItem()) ? InteractionHand.OFF_HAND : null;
    }

    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        InteractionHand hand = emittingHand(player);
        if (hand != null) drainOneTick(player.getItemInHand(hand));
    }

    static void drainOneTick(ItemStack stack) {
        ItemStack cell = PowerCells.installed(stack);
        int charge = PowerCells.charge(cell);
        // Carry fractional FE across active ticks. Both cell tiers pay the same rate.
        long accumulated = (long) VortechsInc.POWER_CELL.get().capacity()
                + stack.getOrDefault(VortechsInc.FLASHLIGHT_DRAIN_REMAINDER.get(), 0);
        int consumed = Math.min(charge, (int) (accumulated / TARGET_TICKS));
        if (consumed > 0) {
            PowerCells.consume(cell, consumed);
            PowerCells.install(stack, cell);
        }
        if (charge == consumed) {
            switchOff(stack);
            stack.remove(VortechsInc.FLASHLIGHT_DRAIN_REMAINDER.get());
        } else {
            stack.set(VortechsInc.FLASHLIGHT_DRAIN_REMAINDER.get(), (int) (accumulated % TARGET_TICKS));
        }
    }

    static void switchOff(ItemStack stack) {
        stack.remove(VortechsInc.FLASHLIGHT_ON.get());
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.isSpectator()) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSecondaryUseActive()) {
            int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND;
            if (player instanceof ServerPlayer server) {
                server.openMenu(new SimpleMenuProvider((id, inventory, owner) -> new FlashlightMenu(id, inventory, slot),
                        Component.translatable("screen.vortechsinc.flashlight")), buffer -> buffer.writeVarInt(slot));
            }
        } else {
            if (!canToggle(stack)) return InteractionResult.PASS;
            if (!level.isClientSide()) {
                if (isOn(stack)) switchOff(stack);
                else stack.set(VortechsInc.FLASHLIGHT_ON.get(), true);
            }
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        return player != null && player.isSecondaryUseActive()
                ? use(context.getLevel(), player, context.getHand()) : InteractionResult.PASS;
    }

    @Override public boolean isBarVisible(ItemStack stack) { return !PowerCells.installed(stack).isEmpty(); }
    @Override public int getBarWidth(ItemStack stack) { return PowerCells.barWidth(PowerCells.installed(stack), 13); }
    @Override public int getBarColor(ItemStack stack) { return 0xdb6247; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flags) {
        ItemStack cell = PowerCells.installed(stack);
        lines.accept(Component.translatable(isOn(stack) ? "tooltip.vortechsinc.flashlight.on" : "tooltip.vortechsinc.flashlight.off"));
        lines.accept(cell.isEmpty() ? Component.translatable("tooltip.vortechsinc.no_cell")
                : Component.translatable("tooltip.vortechsinc.charge", PowerCells.charge(cell), PowerCells.capacity(cell)));
        lines.accept(Component.translatable("tooltip.vortechsinc.flashlight.toggle"));
        lines.accept(Component.translatable("tooltip.vortechsinc.swap"));
    }
}
