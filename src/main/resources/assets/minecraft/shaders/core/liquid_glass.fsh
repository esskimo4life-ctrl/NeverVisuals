#version 150

uniform sampler2D Sampler0;     // Kawase blurred scene
uniform sampler2D SceneSampler; // Crisp scene snapshot behind UI

uniform vec2 size;
uniform vec4 radius;
uniform vec2 texSize;
uniform vec4 tintColor;
uniform vec4 outlineColor;
uniform float refractStrength;
uniform float rimStrength;
uniform float chromatic;
uniform float edgeBand;
uniform float blurMix;

in vec2 vLocalPos;
in vec2 vScreenUv;

out vec4 fragColor;

float roundedBoxSDF(vec2 p, vec2 halfSize, vec4 r) {
    float maxR = max(0.0, min(halfSize.x, halfSize.y));
    vec4 cr = clamp(r, vec4(0.0), vec4(maxR));
    vec2 r2 = (p.x > 0.0) ? cr.xy : cr.zw;
    float rad = (p.y > 0.0) ? r2.x : r2.y;
    vec2 q = abs(p) - halfSize + rad;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - rad;
}

vec2 sdfNormal(vec2 p, vec2 halfSize, vec4 r) {
    vec2 e = vec2(1.25, 0.0);
    float dx = roundedBoxSDF(p + e.xy, halfSize, r) - roundedBoxSDF(p - e.xy, halfSize, r);
    float dy = roundedBoxSDF(p + e.yx, halfSize, r) - roundedBoxSDF(p - e.yx, halfSize, r);
    vec2 g = vec2(dx, dy);
    float len = length(g);
    return len > 1.0e-4 ? g / len : vec2(0.0, 1.0);
}

void main() {
    vec2 halfSize = max(size * 0.5, vec2(1.0));
    vec2 p = vLocalPos - halfSize;

    float dist = roundedBoxSDF(p, halfSize, radius);
    float aa = clamp(fwidth(dist), 0.5, 1.5);
    float mask = 1.0 - smoothstep(-aa, aa, dist);
    if (mask <= 0.001) {
        discard;
    }

    vec2 normal = sdfNormal(p, halfSize, radius);
    float band = max(edgeBand, 2.0);
    float edgeT = clamp(1.0 + dist / band, 0.0, 1.0);
    float lensCurve = edgeT * edgeT * (3.0 - 2.0 * edgeT);
    float domeCurve = clamp(1.0 - max(0.0, -dist) / max(min(halfSize.x, halfSize.y), 1.0), 0.0, 1.0);

    vec2 safeTex = max(texSize, vec2(1.0));
    vec2 invTex = 1.0 / safeTex;
    vec2 baseUv = clamp(vScreenUv, invTex, vec2(1.0) - invTex);

    // Edge meniscus refraction + convex magnification inside clear droplets
    float dropletMode = 1.0 - smoothstep(0.15, 0.45, blurMix);
    vec2 convexMag = (p / halfSize) * (0.22 * refractStrength * dropletMode) * invTex;
    vec2 offsetUv = (normal * (lensCurve * refractStrength) + convexMag) * invTex;
    vec2 dispUv = clamp(baseUv - offsetUv, invTex, vec2(1.0) - invTex);

    vec2 caShift = normal * (lensCurve * chromatic * (1.0 + dropletMode * 0.6)) * invTex;
    vec3 sharpSample;
    sharpSample.r = texture(SceneSampler, clamp(dispUv + caShift, invTex, vec2(1.0) - invTex)).r;
    sharpSample.g = texture(SceneSampler, dispUv).g;
    sharpSample.b = texture(SceneSampler, clamp(dispUv - caShift, invTex, vec2(1.0) - invTex)).b;

    vec3 blurSample;
    blurSample.r = texture(Sampler0, clamp(dispUv + caShift * 0.6, invTex, vec2(1.0) - invTex)).r;
    blurSample.g = texture(Sampler0, dispUv).g;
    blurSample.b = texture(Sampler0, clamp(dispUv - caShift * 0.6, invTex, vec2(1.0) - invTex)).b;

    // Curved edges show crisp bent scene; interior settles smoothly into creamy blur
    float localBlur = mix(blurMix, clamp(blurMix * 0.28, 0.0, 1.0), lensCurve);
    vec3 refracted = mix(sharpSample, blurSample, localBlur);

    // Rich Apple-style glass vibrance + slight luminous lift
    float luma = dot(refracted, vec3(0.2126, 0.7152, 0.0722));
    refracted = mix(vec3(luma), refracted, 1.18) + vec3(0.028 * (1.0 - dropletMode * 0.5));

    vec3 glass = mix(refracted, tintColor.rgb, clamp(tintColor.a, 0.0, 0.92));

    // Upper dome specular sheen + subtle internal caustic
    vec2 localNorm = clamp(vLocalPos / max(size, vec2(1.0)), vec2(0.0), vec2(1.0));
    float topSheen = smoothstep(0.50, 0.99, localNorm.y) * (1.0 - abs(localNorm.x - 0.5) * 0.85) * 0.09;
    float edgeGlow = pow(clamp(lensCurve * domeCurve, 0.0, 1.0), 1.6) * 0.06;
    glass += vec3(topSheen + edgeGlow) * rimStrength;

    // Dual opposing Fresnel caustic highlights (top-left bright, bottom-right subtle) + crisp 1px rim
    float fresnel = pow(clamp(1.0 + dist / max(band * 0.34, 2.0), 0.0, 1.0), 2.1);
    float lightA = clamp(dot(normal, normalize(vec2(-0.58, 0.81))), 0.0, 1.0);
    float lightB = clamp(dot(normal, normalize(vec2(0.58, -0.81))), 0.0, 1.0);
    float dirLight = 0.25 + 0.75 * lightA + 0.42 * lightB;
    float rimStroke = smoothstep(-2.1, -0.35, dist) * (1.0 - smoothstep(-0.25, 0.9, dist));
    vec3 rimCol = mix(outlineColor.rgb, vec3(1.0), 0.65);
    glass += rimCol * (fresnel * 0.34 * dirLight + rimStroke * outlineColor.a * 0.95) * rimStrength;

    // Crisp micro drop-shadow halo right outside edge for floating depth
    float dither = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453);
    glass += (dither - 0.5) * 0.004;

    fragColor = vec4(clamp(glass, vec3(0.0), vec3(1.0)), mask);
}
