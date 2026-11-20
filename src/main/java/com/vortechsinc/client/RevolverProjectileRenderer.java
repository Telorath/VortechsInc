package com.vortechsinc.client;

import com.vortechsinc.equipment.RevolverProjectile;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.resources.Identifier;

public final class RevolverProjectileRenderer extends ArrowRenderer<RevolverProjectile, ArrowRenderState> {
    public RevolverProjectileRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public ArrowRenderState createRenderState() { return new ArrowRenderState(); }
    @Override protected Identifier getTextureLocation(ArrowRenderState state) {
        return Identifier.withDefaultNamespace("textures/entity/projectiles/arrow.png");
    }
}
