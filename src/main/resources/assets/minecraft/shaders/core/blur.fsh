#version 150

uniform vec2 size;
uniform vec2 location;
uniform vec4 radius;
uniform float thickness;
uniform float softness;

uniform sampler2D InputSampler;
uniform vec2 BlurRegionOffset;
uniform vec2 BlurRegionSize;

uniform vec4 color1;
uniform vec4 color2;
uniform vec4 color3;
uniform vec4 color4;
uniform vec4 outlineColor;

in vec2 vLocalPos;
in vec2 vScreenUv;

out vec4 fragColor;

// ── SDF ──────────────────────────────────────────────────────────────

float roundedBoxSDF(vec2 p, vec2 halfSize, vec4 r) {
    float maxR = max(0.0, min(halfSize.x, halfSize.y));
    vec4 cr = clamp(r, vec4(0.0), vec4(maxR));
    vec2 r2 = (p.x > 0.0) ? cr.xy : cr.zw;
    float rad = (p.y > 0.0) ? r2.x : r2.y;
    vec2 q = abs(p) - halfSize + rad;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - rad;
}

vec4 gradient(vec2 uv) {
    vec4 c = mix(mix(color1, color2, uv.y), mix(color3, color4, uv.y), uv.x);
    c.rgb += mix(0.002, -0.002, fract(sin(dot(uv, vec2(12.9898, 78.233))) * 43758.5453));
    return clamp(c, vec4(0.0), vec4(1.0));
}

// ── Main ─────────────────────────────────────────────────────────────

void main() {
    vec2 halfSize = size * 0.5;
    vec2 p = vLocalPos - halfSize;

    float dist = roundedBoxSDF(p, halfSize, radius);
    float aa = clamp(fwidth(dist), 0.35, 1.5);

    // Outer edge
    float outer = 1.0 - smoothstep(-aa, aa, dist);

    // Sample blur texture
    vec2 uv = clamp(vScreenUv, vec2(0.0), vec2(1.0));
    vec4 blurColor = texture(InputSampler, uv);

    // Gradient overlay on top of blur (frosted glass compositing)
    vec2 gradUV = clamp(vLocalPos / max(size, vec2(0.001)), vec2(0.0), vec2(1.0));
    vec4 rectColor = gradient(gradUV);
    vec3 frosted = mix(blurColor.rgb, rectColor.rgb, clamp(rectColor.a, 0.25, 0.96));
    float fillAlpha = clamp(max(rectColor.a, 0.86), 0.0, 1.0);
    vec4 combined = vec4(frosted, fillAlpha);

    if (thickness <= 0.0) {
        // Simple blurred fill, no outline
        fragColor = vec4(combined.rgb, combined.a * outer);
        return;
    }

    // ── Outline mode ─────────────────────────────────────────────────
    float inner = 1.0 - smoothstep(-aa, aa, dist + thickness);

    // Blend factor: 1.0 in fill, 0.0 in outline band
    float t = (outer > 0.001) ? clamp(inner / outer, 0.0, 1.0) : 0.0;

    // Interpolate between outline and blurred fill
    vec4 blended = mix(outlineColor, combined, t);

    fragColor = vec4(blended.rgb, blended.a * outer);
}
