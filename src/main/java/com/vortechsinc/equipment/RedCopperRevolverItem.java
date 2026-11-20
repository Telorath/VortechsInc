package com.vortechsinc.equipment;

import com.vortechsinc.VortechsInc;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import java.util.function.Consumer;

/** Six-shot, manually reloaded Red Copper firearm. All firing and ammunition mutation is server-owned. */
public final class RedCopperRevolverItem extends Item {
    public static final int CAPACITY = 6, FIRE_INTERVAL = 8, RELOAD_TICKS = 40;
    public RedCopperRevolverItem(Properties properties) { super(properties.stacksTo(1)); }

    private static int rounds(ItemStack stack) { return stack.getOrDefault(VortechsInc.REVOLVER_ROUNDS.get(), 0); }
    private static void setRounds(ItemStack stack, int value) { stack.set(VortechsInc.REVOLVER_ROUNDS.get(), Math.max(0, Math.min(CAPACITY, value))); }
    @Override public int getUseDuration(ItemStack stack, net.minecraft.world.entity.LivingEntity user) { return 72000; }
    @Override public net.minecraft.world.item.ItemUseAnimation getUseAnimation(ItemStack stack) { return net.minecraft.world.item.ItemUseAnimation.CROSSBOW; }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack gun = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (rounds(gun) == CAPACITY || !hasAmmo(player)) return InteractionResult.FAIL;
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }
        if (level.isClientSide()) {
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }
        if (player.getCooldowns().isOnCooldown(gun) || rounds(gun) <= 0) return InteractionResult.FAIL;
        setRounds(gun, rounds(gun) - 1);
        fireHitscan((ServerLevel) level, player);
        player.playSound(VortechsInc.REVOLVER_FIRE_SOUND.get(), 1.0F, 1.0F);
        player.getCooldowns().addCooldown(gun, FIRE_INTERVAL);
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    private static void fireHitscan(ServerLevel level, Player player) {
        Vec3 start = player.getEyePosition();
        Vec3 direction = player.getLookAngle().normalize();
        Vec3 maxEnd = start.add(direction.scale(32.0));
        BlockHitResult blockHit = level.clip(new ClipContext(start, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 end = blockHit.getType() == HitResult.Type.MISS ? maxEnd : blockHit.getLocation();
        AABB search = new AABB(start, end).inflate(0.6);
        EntityHitResult entityHit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
                player, start, end, search, entity -> entity instanceof LivingEntity && entity != player && entity.isPickable(), 0.0F);
        if (entityHit != null && (blockHit.getType() == HitResult.Type.MISS
                || start.distanceToSqr(entityHit.getLocation()) <= start.distanceToSqr(blockHit.getLocation()))) {
            Entity target = entityHit.getEntity();
            if (target instanceof LivingEntity living)
                living.hurtServer(level, level.damageSources().source(DamageTypes.ARROW, player), 6.0F);
            end = entityHit.getLocation();
        }
        Vec3 delta = end.subtract(start);
        int count = Math.max(2, (int) (delta.length() * 2.5));
        level.sendParticles(ParticleTypes.CRIT, (start.x + end.x) * 0.5, (start.y + end.y) * 0.5, (start.z + end.z) * 0.5,
                count, delta.x * 0.25, delta.y * 0.25, delta.z * 0.25, 0.0);
        level.sendParticles(ParticleTypes.SMOKE, start.x + direction.x * 0.6, start.y + direction.y * 0.6, start.z + direction.z * 0.6,
                3, 0.025, 0.025, 0.025, 0.01);
    }

    private static boolean hasAmmo(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
            if (player.getInventory().getItem(i).is(VortechsInc.RED_COPPER_CARTRIDGE.get())) return true;
        return false;
    }

    @Override public boolean releaseUsing(ItemStack stack, Level level, net.minecraft.world.entity.LivingEntity user, int timeLeft) {
        return false;
    }

    @Override public boolean useOnRelease(ItemStack stack) { return true; }

    @Override public void onUseTick(Level level, net.minecraft.world.entity.LivingEntity user, ItemStack stack, int remainingUseDuration) {
        if (level.isClientSide() || !(user instanceof Player player)) return;
        int elapsed = getUseDuration(stack, user) - remainingUseDuration;
        if (elapsed <= 0 || elapsed % RELOAD_TICKS != 0) return;
        if (!loadOneFromInventory(stack, player)) player.stopUsingItem();
    }

    private boolean loadOneFromInventory(ItemStack stack, Player player) {
        if (rounds(stack) >= CAPACITY) { player.stopUsingItem(); return false; }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack ammo = player.getInventory().getItem(i);
            if (!ammo.is(VortechsInc.RED_COPPER_CARTRIDGE.get())) continue;
            ammo.shrink(1);
            setRounds(stack, rounds(stack) + 1);
            player.playSound(VortechsInc.REVOLVER_RELOAD_SOUND.get(), 0.65F, 0.9F + rounds(stack) * 0.025F);
            if (rounds(stack) >= CAPACITY || !hasAmmo(player)) player.stopUsingItem();
            return true;
        }
        return false;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("tooltip.vortechsinc.revolver_rounds", rounds(stack), CAPACITY));
        lines.accept(Component.translatable("tooltip.vortechsinc.revolver_reload"));
    }
}
