#version 330 core

in vec2 uv;
layout(location = 0) out vec4 lighting;
layout(location = 1) out vec4 softened;

uniform sampler2D uScene;
uniform sampler2D uDepth;
uniform mat4 uInverseViewProjection;
uniform vec2 uSize;
uniform vec3 uSunScreen;
uniform float uSoftness;
uniform float uShafts;
uniform float uDepthZeroToOne;
uniform float uPackDepth;

const vec2 TAP[8] = vec2[8](
    vec2(1.0, 0.0), vec2(0.0, 1.0), vec2(-1.0, 0.0), vec2(0.0, -1.0),
    vec2(0.707, 0.707), vec2(-0.707, 0.707), vec2(-0.707, -0.707), vec2(0.707, -0.707)
);

bool isSkyDepth(float d) {
    return d <= 1.0e-5;
}

float eyeDepth(vec2 coord, float d) {
    float clipZ = uDepthZeroToOne > 0.5 ? d : d * 2.0 - 1.0;
    vec4 pos = uInverseViewProjection * vec4(coord * 2.0 - 1.0, clipZ, 1.0);
    return length(pos.xyz / max(abs(pos.w), 1.0e-6));
}

float skyAt(vec2 p) {
    if (any(lessThan(p, vec2(0.0))) || any(greaterThan(p, vec2(1.0)))) {
        return 0.0;
    }
    return isSkyDepth(texture(uDepth, p).r) ? 1.0 : 0.0;
}

float sunVisibility(vec2 center) {
    vec2 radius = vec2(uSize.y / max(uSize.x, 1.0), 1.0) * 0.023;
    float visibility = 0.20 * skyAt(center);
    for (int i = 0; i < 8; i++) {
        visibility += 0.10 * skyAt(center + TAP[i] * radius);
    }
    return visibility;
}

void main() {
    float depth = texture(uDepth, uv).r;
    bool sky = isSkyDepth(depth);
    float z = sky ? 0.0 : eyeDepth(uv, depth);
    float sunVisible = 0.0;
    float beam = 0.0;
    if (uSunScreen.z > 0.0) {
        sunVisible = sunVisibility(uSunScreen.xy);
        vec2 toSun = uSunScreen.xy - uv;
        if (uShafts > 0.001 && abs(toSun.x) < 0.79 && abs(toSun.y) < 0.69) {
            float lit = 0.0;
            for (int i = 0; i < 10; i++) {
                float t = (float(i) + 0.65) * 0.089;
                lit += skyAt(uv + toSun * t);
            }
            beam = smoothstep(0.11, 0.84, lit * 0.09 + sunVisible * 0.17) * uSunScreen.z;
        }
    }

    vec3 sum = vec3(0.0);
    if (!sky && uSoftness > 0.001) {
        sum = texture(uScene, uv).rgb;
        float weightSum = 1.0;
        float focus = max(0.26 * (1.0 - smoothstep(0.55, 4.0, z)), smoothstep(9.0, 50.0, z));
        if (focus > 0.02) {
            vec2 offset = vec2(uSize.y / max(uSize.x, 1.0), 1.0) * mix(0.003, 0.024, uSoftness) * focus;
            float tolerance = max(0.30, z * 0.105);
            for (int i = 0; i < 8; i++) {
                vec2 p = uv + TAP[i] * offset;
                float d = texture(uDepth, p).r;
                if (isSkyDepth(d)) continue;
                float weight = 0.23 * (1.0 - smoothstep(0.0, tolerance, abs(eyeDepth(p, d) - z)));
                sum += texture(uScene, p).rgb * weight;
                weightSum += weight;
            }
        }
        sum /= weightSum;
    }

    float outZ = uPackDepth > 0.5 ? clamp(z / 1024.0, 0.0, 1.0) : min(z, 1024.0);
    lighting = vec4(0.0, beam, sunVisible * uSunScreen.z, outZ);
    softened = vec4(sum, 1.0);
}
