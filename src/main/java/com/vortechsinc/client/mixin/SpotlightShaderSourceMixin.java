package com.vortechsinc.client.mixin;

import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.vortechsinc.client.SpotlightShaderSource;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ShaderManager.Configs.class)
abstract class SpotlightShaderSourceMixin {
    @Inject(method = "getShader", at = @At("HEAD"), cancellable = true)
    private void vortechsinc$resolveSpotlightShader(Identifier id, ShaderType type, CallbackInfoReturnable<String> result) {
        String shader = SpotlightShaderSource.resolve((ShaderManager.Configs) (Object) this, id, type);
        if (shader != null) result.setReturnValue(shader);
    }
}
