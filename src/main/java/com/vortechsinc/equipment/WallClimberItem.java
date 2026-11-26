package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class WallClimberItem extends Item {
    public WallClimberItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        var wall = context.getClickedPos();
        var outward = context.getClickedFace();
        if (player != null && player.isSecondaryUseActive()) return use(context.getLevel(), player, context.getHand());
        if (player == null || outward.getAxis() == Direction.Axis.Y) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;

        var climber = new WallClimberEntity(VortechsInc.WALL_CLIMBER_ENTITY.get(), level);
        climber.attach(wall, outward, player.getUUID(), PowerCells.installed(context.getItemInHand()));
        var upgrades = net.minecraft.core.NonNullList.withSize(WallClimberEntity.UPGRADE_SLOT_COUNT, net.minecraft.world.item.ItemStack.EMPTY);
        context.getItemInHand().getOrDefault(VortechsInc.WALL_CLIMBER_UPGRADES.get(),
                net.minecraft.world.item.component.ItemContainerContents.EMPTY).copyInto(upgrades);
        for (int i = 0; i < upgrades.size(); i++) climber.setInstalledUpgrade(i, upgrades.get(i));
        String placementFailure = climber.deploymentFailure(player);
        if (player.isSpectator() || player.isPassenger()
                || !level.mayInteract(player, wall) || !level.mayInteract(player, wall.relative(outward))
                || !player.mayUseItemAt(wall.relative(outward), outward, context.getItemInHand())
                || placementFailure != null || !level.addFreshEntity(climber)) {
            if (player instanceof ServerPlayer server) {
                String reason = placementFailure != null ? placementFailure : "invalid_placement";
                server.sendOverlayMessage(Component.translatable("climber.vortechsinc." + reason));
            }
            return InteractionResult.FAIL;
        }
        context.getItemInHand().shrink(1);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isSecondaryUseActive() || player.isSpectator()) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer server) {
            server.openMenu(new net.minecraft.world.SimpleMenuProvider(
                    (id, inventory, owner) -> new WallClimberMenu(id, inventory, hand),
                    Component.translatable("screen.vortechsinc.wall_climber")),
                    buffer -> {
                        buffer.writeByte(hand == InteractionHand.MAIN_HAND ? 1 : 2);
                        buffer.writeVarInt(hand == InteractionHand.MAIN_HAND
                                ? player.getInventory().getSelectedSlot() : 40);
                    });
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return !PowerCells.installed(stack).isEmpty();
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return PowerCells.barWidth(PowerCells.installed(stack), 13);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xdb6247;
    }

    static boolean returnToInventory(Player player, ItemStack stack) {
        var inventory = player.getInventory();
        int slot = inventory.getSlotWithRemainingSpace(stack);
        if (slot == -1) slot = inventory.getFreeSlot();
        return slot != -1 && inventory.add(slot, stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        ItemStack cell = PowerCells.installed(stack);
        lines.accept(cell.isEmpty() ? Component.translatable("tooltip.vortechsinc.no_cell")
                : Component.translatable("tooltip.vortechsinc.charge", PowerCells.charge(cell), PowerCells.capacity(cell)));
        lines.accept(Component.translatable("climber.vortechsinc.deploy_hint"));
    }
}
