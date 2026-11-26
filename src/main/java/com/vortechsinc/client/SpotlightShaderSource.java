package com.vortechsinc.client;

import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.vortechsinc.VortechsInc;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Adds the beam at the lightmap multiplication in the currently loaded world shaders. */
public final class SpotlightShaderSource {
    private static final Logger LOGGER = LoggerFactory.getLogger(SpotlightShaderSource.class);
    private static final String CONE_INCLUDE = "#include <vortechsinc:spotlight.glsl>\n";
    private static final String MAIN = "void main() {";
    private static final String FINAL_COLOR = "vec4 calculateFinalColor(vec4 color) {";
    private static final String LIGHTED_VERTEX = "vertexColor = Color * sample_lightmap(Sampler2, UV2);";
    private static final String APPLY_LIGHTMAP = "color *= lightMapColor;";
    private static final String WRITE_COLOR = "fragColor = calculateFinalColor(color);";
    private static final String CHUNK_VISIBILITY = "color = mix(FogColor * vec4(1, 1, 1, color.a), color, chunkVisibility);";

    private SpotlightShaderSource() {}

    public static @Nullable String resolve(ShaderManager.Configs source, Identifier id, ShaderType type) {
        if (!id.getNamespace().equals(VortechsInc.ID) || !id.getPath().startsWith(WorldSpotlight.SHADER_PREFIX)) return null;
        String path = id.getPath().substring(WorldSpotlight.SHADER_PREFIX.length());
        Identifier original = Identifier.withDefaultNamespace(path);
        String vertex = source.getShader(original, ShaderType.VERTEX);
        String fragment = source.getShader(original, ShaderType.FRAGMENT);
        if (vertex == null || fragment == null) return null;

        boolean combinedLight = switch (path) {
            case "core/terrain", "core/block", "core/particle" -> true;
            default -> false;
        };
        boolean terrain = path.equals("core/terrain");
        String position = switch (path) {
            case "core/terrain", "core/block" -> "pos";
            default -> "Position";
        };
        String project = "gl_Position = ProjMat * ModelViewMat * vec4(" + position + ", 1.0);";
        String fragmentInsertion = combinedLight ? MAIN : FINAL_COLOR;
        String lighting = terrain ? CHUNK_VISIBILITY : combinedLight ? WRITE_COLOR : APPLY_LIGHTMAP;
        if (!vertex.contains(MAIN) || !vertex.contains(project) || (combinedLight && !vertex.contains(LIGHTED_VERTEX))
                || !fragment.contains(fragmentInsertion) || !fragment.contains(lighting)) {
            LOGGER.warn("Spotlight could not adapt the loaded {} shader. Using its normal lighting.", original);
            return type == ShaderType.VERTEX ? vertex : fragment;
        }

        if (type == ShaderType.VERTEX) {
            String output = "layout(location = 8) out vec3 vortechsViewPosition;\n";
            if (combinedLight) output += "layout(location = 9) out vec3 vortechsWorldLight;\n";
            vertex = vertex.replace(MAIN, output + MAIN).replace(project, """
                    vortechsViewPosition = (ModelViewMat * vec4(%s, 1.0)).xyz;
                    %s
                    """.formatted(position, project));
            if (combinedLight) {
                vertex = vertex.replace(LIGHTED_VERTEX, """
                        vertexColor = Color;
                        vortechsWorldLight = sample_lightmap(Sampler2, UV2).rgb;
                        """);
            }
            return vertex;
        }

        String input = CONE_INCLUDE + "layout(location = 8) in vec3 vortechsViewPosition;\n";
        if (combinedLight) {
            input += "layout(location = 9) in vec3 vortechsWorldLight;\n";
            // Terrain must light the material before vanilla mixes in the chunk fade's fog color.
            fragment = fragment.replace(lighting,
                    "color.rgb *= vortechsSpotlight(vortechsWorldLight, vortechsViewPosition);\n" + lighting);
        } else {
            fragment = fragment.replace(APPLY_LIGHTMAP, """
                    color *= vec4(vortechsSpotlight(lightMapColor.rgb, vortechsViewPosition), lightMapColor.a);
                    """);
        }
        return fragment.replace(fragmentInsertion, input + fragmentInsertion);
    }
}
