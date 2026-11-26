package com.vortechsinc.client.mixin;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.vortechsinc.client.WorldSpotlight;
import java.util.Map;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PipelineCache.class)
abstract class SpotlightPipelineCacheMixin {
    @Shadow @Final private Map<RenderPipeline, CompiledRenderPipeline> cache;

    @Shadow public abstract CompiledRenderPipeline get(RenderPipeline pipeline);

    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    private void vortechsinc$useOriginalIfSpotlightDidNotCompile(RenderPipeline pipeline,
            CallbackInfoReturnable<CompiledRenderPipeline> result) {
        RenderPipeline original = WorldSpotlight.originalFor(pipeline);
        // Optional variants are compiled on reload. Do not recompile a failed variant on every draw.
        if (original != pipeline && !cache.containsKey(pipeline)) result.setReturnValue(get(original));
    }
}
