package com.vortechsinc.equipment;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Lightweight bullet-shaped projectile; ammunition is not recoverable after firing. */
public final class RevolverProjectile extends AbstractArrow {
    public RevolverProjectile(EntityType<? extends RevolverProjectile> type, Level level) { super(type, level); }
    public RevolverProjectile(Level level, LivingEntity owner) {
        super(net.minecraft.world.entity.EntityTypes.ARROW, owner, level, ItemStack.EMPTY, null);
        setBaseDamage(5.0);
    }
    @Override protected ItemStack getDefaultPickupItem() { return ItemStack.EMPTY; }
}
