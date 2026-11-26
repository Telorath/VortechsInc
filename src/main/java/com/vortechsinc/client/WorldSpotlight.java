package com.vortechsinc.client;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.vortechsinc.VortechsInc;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.context.ContextKey;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.pipeline.PipelineModifier;
import net.neoforged.neoforge.client.pipeline.RegisterPipelineModifiersEvent;

/** Spotlight variants keep each world pipeline's original geometry, depth and transparency state. */
public final class WorldSpotlight {
    public static final float RANGE = 26;
    public static final ContextKey<Boolean> ACTIVE = new ContextKey<>(id("spotlight_active"));
    public static final ResourceKey<PipelineModifier> MODIFIER = ResourceKey.create(PipelineModifier.MODIFIERS_KEY, id("world_spotlight"));
    public static final String SHADER_PREFIX = "spotlight/";
    private static final Set<String> LIT_SHADERS = Set.of("core/terrain", "core/block", "core/entity", "core/item", "core/particle");
    private static final Map<RenderPipeline, RenderPipeline> VARIANTS = new IdentityHashMap<>();
    private static final Map<RenderPipeline, RenderPipeline> ORIGINALS = new IdentityHashMap<>();

    private WorldSpotlight() {}

    static void registerPipelines(RegisterRenderPipelinesEvent event) {
        for (RenderPipeline pipeline : RenderPipelines.requiredPipelines()) registerVariant(event, pipeline);
        for (RenderPipeline pipeline : RenderPipelines.optionalPipelines()) registerVariant(event, pipeline);
    }

    static void registerModifier(RegisterPipelineModifiersEvent event) {
        event.register(MODIFIER, (original, name) -> VARIANTS.getOrDefault(original, original));
    }

    public static RenderPipeline originalFor(RenderPipeline variant) {
        return ORIGINALS.getOrDefault(variant, variant);
    }

    private static void registerVariant(RegisterRenderPipelinesEvent event, RenderPipeline pipeline) {
        Identifier vertex = pipeline.getShaders().get(ShaderType.VERTEX);
        Identifier fragment = pipeline.getShaders().get(ShaderType.FRAGMENT);
        var flags = pipeline.getShaderDefines().flags();
        if (vertex == null || !vertex.equals(fragment) || !vertex.getNamespace().equals("minecraft")
                || !LIT_SHADERS.contains(vertex.getPath()) || flags.contains("OIT_ALPHA_ONLY")
                || flags.contains("EMISSIVE") || pipeline.getPolygonMode() != com.mojang.renderpearl.api.pipeline.PolygonMode.FILL) return;

        Identifier shader = id(SHADER_PREFIX + vertex.getPath());
        Identifier location = id("pipeline/spotlight/" + pipeline.getLocation().getNamespace() + "/" + pipeline.getLocation().getPath());
        RenderPipeline variant = pipeline.toBuilder().withLocation(location)
                .withVertexShader(shader).withFragmentShader(shader)
                .withShaderDefine("VORTECHS_SPOTLIGHT_RANGE", RANGE)
                .withShaderDefine("VORTECHS_SPOTLIGHT_INNER_COS", (float) Math.cos(Math.toRadians(17)))
                .withShaderDefine("VORTECHS_SPOTLIGHT_OUTER_COS", (float) Math.cos(Math.toRadians(32)))
                .build();
        VARIANTS.put(pipeline, variant);
        ORIGINALS.put(variant, pipeline);
        event.registerOptionalPipeline(variant);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(VortechsInc.ID, path);
    }
}
