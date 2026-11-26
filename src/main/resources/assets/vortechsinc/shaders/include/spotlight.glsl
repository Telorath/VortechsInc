#ifndef VORTECHS_SPOTLIGHT_GLSL
#define VORTECHS_SPOTLIGHT_GLSL

vec3 vortechsSpotlight(vec3 worldLight, vec3 viewPosition) {
    float distanceToSurface = length(viewPosition);
    float forward = -viewPosition.z / max(distanceToSurface, 0.0001);
    float cone = smoothstep(VORTECHS_SPOTLIGHT_OUTER_COS, VORTECHS_SPOTLIGHT_INNER_COS, forward);
    float falloff = 1.0 - smoothstep(0.24 * VORTECHS_SPOTLIGHT_RANGE, VORTECHS_SPOTLIGHT_RANGE, distanceToSurface);
    return mix(worldLight, vec3(1.0), cone * falloff);
}

#endif
