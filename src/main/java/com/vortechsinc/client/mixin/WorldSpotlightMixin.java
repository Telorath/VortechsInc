package com.vortechsinc.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.vortechsinc.client.WorldSpotlight;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(LevelRenderer.class)
abstract class WorldSpotlightMixin {
    @Shadow @Final private LevelRenderState levelRenderState;

    @WrapMethod(method = "render")
    private void vortechsinc$renderWithSpotlight(GraphicsResourceAllocator allocator, boolean renderOutline,
                                               CameraRenderState camera, GpuBufferSlice fog, Vector4f fogColor,
                                               boolean renderSky, boolean consistentDepth, Operation<Void> original) {
        boolean active = Boolean.TRUE.equals(levelRenderState.getRenderData(WorldSpotlight.ACTIVE));
        if (active) RenderSystem.pushPipelineModifier(WorldSpotlight.MODIFIER);
        try {
            original.call(allocator, renderOutline, camera, fog, fogColor, renderSky, consistentDepth);
        } finally {
            if (active) RenderSystem.popPipelineModifier();
        }
    }
}
