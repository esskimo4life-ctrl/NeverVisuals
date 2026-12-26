#version 330 core

in vec2 point;
flat in float seed;
flat in float opacity;
flat in float light;
uniform int uMode;
uniform sampler2D uDepth;
uniform vec2 uResolution;
uniform float uUseShaderDepth;
uniform float uDepthZeroToOne;
layout(location = 0) out vec4 fragColor;

/* atmosphere:leaf */

float snowEdge(vec2 p) {
    vec2 q = abs(p);
    float arms = min(q.y, min(abs(dot(p, vec2(0.866, 0.5))), abs(dot(p, vec2(0.866, -0.5)))));
    float r = length(p);
    float needles = max(arms - 0.09, r - 0.92);
    float core = max(q.x * 0.866 + q.y * 0.5, q.y) - mix(0.22, 0.56, seed);
    return min(core, max(needles, seed * 0.33 - 0.22));
}

void main() {
    if (uUseShaderDepth > 0.5) {
        ivec2 px = clamp(ivec2(gl_FragCoord.xy), ivec2(0), max(ivec2(0), ivec2(uResolution) - 1));
        float wd = texelFetch(uDepth, px, 0).r;
        // Minecraft 26.2 always uses Reversed-Z depth (1.0 near, 0.0 far).
        if (gl_FragCoord.z < wd - 1.0e-5) discard;
    }
    float aa = clamp(max(length(dFdx(point)), length(dFdy(point))) * 0.62, 0.035, 0.49);
    float edge;
    float gain;
    vec3 color;

    if (uMode == 4 || uMode == 5) {
        bool autumn = uMode == 5;
        vec2 leaf = atmosphereLeafContour(point, seed, autumn);
        edge = leaf.x;
        color = atmosphereLeafPigment(point, leaf.y, seed, autumn) * light;
        color = mix(color, vec3(1.0, 0.91, 0.98), autumn ? 0.07 : 0.19);
        gain = autumn ? 0.88 : 0.94;
    } else if (uMode == 2) {
        edge = snowEdge(point);
        color = mix(vec3(0.74, 0.86, 0.98), vec3(0.98, 0.99, 1.0), seed);
        gain = 0.80;
    } else if (uMode == 3 || uMode == 9) {
        float head = length(vec2(point.x * 1.28, (point.y - 0.18) * 2.05));
        float core = 1.0 - smoothstep(0.12, 0.40 + aa, head);
        float halo = (1.0 - smoothstep(0.10, 0.98, length(vec2(point.x, point.y * 0.84)))) * 0.41;
        color = uMode == 9
            ? mix(vec3(0.65, 0.06, 0.09), vec3(1.0, 0.32, 0.28), clamp(seed * 0.6 + core * 0.5, 0.0, 1.0))
            : mix(vec3(0.97, 0.23, 0.045), vec3(1.0, 0.76, 0.32), clamp(seed * 0.6 + core * 0.5, 0.0, 1.0));
        float alpha = opacity * (core * 0.82 + halo);
        if (alpha < 0.012) discard;
        fragColor = vec4(color, min(0.96, alpha));
        return;
    } else if (uMode == 8 || uMode == 10 || uMode == 11) {
        float r = length(point);
        float glow = 1.0 - smoothstep(0.10, 0.95, r);
        color = uMode == 8
            ? mix(vec3(0.24, 0.94, 0.72), vec3(0.68, 0.92, 1.0), seed)
            : uMode == 10
            ? mix(vec3(1.0, 0.66, 0.30), vec3(1.0, 0.90, 0.62), seed)
            : mix(vec3(0.45, 0.82, 0.58), vec3(0.74, 0.96, 0.76), seed);
        float alpha = opacity * glow * (uMode == 11 ? 0.52 : 0.62);
        if (alpha < 0.012) discard;
        fragColor = vec4(color, alpha);
        return;
    } else {
        float width = max(0.0, 1.0 - abs(point.y));
        edge = max(abs(point.x) - width, abs(point.y) - 0.99);
        color = uMode == 1
            ? mix(vec3(0.67, 0.52, 0.31), vec3(0.98, 0.88, 0.63), seed)
            : vec3(0.63, 0.73, 0.82);
        gain = uMode == 1 ? 0.68 : 0.19;
        gain *= 1.0 - 0.54 * abs(point.y);
    }

    float alpha = (1.0 - smoothstep(-aa, aa, edge)) * opacity * gain;
    if (alpha < 0.012) discard;
    fragColor = vec4(color, alpha);
}
