#version 330 core
in vec2 vUv;
uniform sampler2D uBeforeTex;
uniform sampler2D uAfterTex;
uniform vec2 uResolution;
uniform vec3 uColor;
uniform float uTime;
uniform float uSpeed;
uniform float uGlow;
uniform int uMode;
uniform int uShaderOnly;
out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}
float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash(i);
    float b = hash(i + vec2(1.0, 0.0));
    float c = hash(i + vec2(0.0, 1.0));
    float d = hash(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}
float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p *= 2.03;
        a *= 0.5;
    }
    return v;
}

void main() {
    vec3 beforeC = texture(uBeforeTex, vUv).rgb;
    vec3 afterC = texture(uAfterTex, vUv).rgb;
    float diff = length(afterC - beforeC);
    float mask = smoothstep(0.015, 0.075, diff);
    if (mask <= 0.002) {
        discard;
    }
    float t = uTime * uSpeed;
    vec2 p = vUv * vec2(uResolution.x / max(1.0, uResolution.y), 1.0);
    vec3 fx = uColor;
    if (uMode == 0) { // Nebula
        float n = fbm(p * 4.5 + vec2(t * 0.25, -t * 0.18));
        float n2 = fbm(p * 9.0 - vec2(t * 0.35, t * 0.22));
        fx = mix(uColor * 0.35, uColor * 1.45 + vec3(0.18, 0.10, 0.28), smoothstep(0.25, 0.85, n * 0.7 + n2 * 0.5));
    } else if (uMode == 1) { // Stars
        vec2 g = floor(p * 32.0);
        vec2 f = fract(p * 32.0) - 0.5;
        float h = hash(g);
        float tw = 0.5 + 0.5 * sin(t * 4.0 + h * 40.0);
        float star = step(0.92, h) * smoothstep(0.35, 0.02, length(f)) * tw;
        fx = uColor * 0.3 + vec3(1.0) * star * 1.6;
    } else if (uMode == 2) { // Web
        float w = abs(sin(p.x * 26.0 + sin(p.y * 12.0 + t * 2.0) * 1.4));
        float w2 = abs(sin(p.y * 26.0 + cos(p.x * 12.0 - t * 2.0) * 1.4));
        float line = smoothstep(0.22, 0.0, min(w, w2));
        fx = uColor * (0.28 + line * 1.5);
    } else if (uMode == 3) { // Plasma
        float v = sin(p.x * 12.0 + t * 2.0) + sin(p.y * 12.0 - t * 1.7) + sin((p.x + p.y) * 9.0 + t);
        v = v * 0.166 + 0.5;
        fx = uColor * (0.4 + 1.1 * v) + vec3(0.12 * sin(v * 6.28), 0.12 * cos(v * 6.28), 0.2);
    } else if (uMode == 4) { // Fire
        float n = fbm(vec2(p.x * 6.0, p.y * 7.0 - t * 2.2));
        fx = mix(vec3(0.9, 0.15, 0.02), vec3(1.0, 0.85, 0.25), smoothstep(0.25, 0.82, n));
    } else if (uMode == 5) { // Smoke
        float n = fbm(p * 5.0 + vec2(0.0, -t * 0.6));
        fx = mix(uColor * 0.2, vec3(0.85), n * 0.85);
    } else if (uMode == 6) { // Snow
        vec2 sp = p * 18.0 + vec2(sin(t + p.y * 3.0) * 0.5, t * 2.2);
        float s = step(0.88, hash(floor(sp))) * smoothstep(0.45, 0.05, length(fract(sp) - 0.5));
        fx = mix(uColor * 0.35, vec3(0.92, 0.97, 1.0), 0.35 + s * 0.9);
    } else if (uMode == 7) { // Stripes
        float stripe = smoothstep(0.42, 0.52, fract((p.x + p.y) * 7.0 - t * 0.9));
        fx = mix(uColor * 0.25, uColor * 1.4 + vec3(0.15), stripe);
    } else { // Solid
        fx = uColor;
    }
    float g = clamp(uGlow * 0.01, 0.0, 1.0);
    vec3 outCol = uShaderOnly == 1 ? fx * (0.45 + 0.85 * g) : mix(afterC, fx + afterC * 0.35, 0.25 + 0.65 * g);
    fragColor = vec4(outCol, mask);
}
