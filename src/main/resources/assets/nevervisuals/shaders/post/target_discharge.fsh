#version 330 core

uniform sampler2D Sampler0; // Blurred silhouette coverage
uniform sampler2D Sampler1; // Raw entity capture (rgb = entity color, a = sharp coverage)

layout(std140) uniform TargetDischargeUniforms {
    vec4 Params0;   // x = Time, y = Flash, z = CenterX, w = CenterY
    vec4 Params1;   // x = Scale, y = Aspect, z = BandV, w = BandDir
    vec4 Params2;   // x = SharpFlip, y = ScanPhase, z = ScanSpan, w = unused
    vec4 TintColor; // rgb = esp color, a = visibility alpha
};

in vec2 uv;
out vec4 fragColor;

const float PI = 3.14159265;
const float TAU = 6.28318530;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
        mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x),
        u.y
    );
}

float falloff(float x, float knee, float decay) {
    return exp(-x * x / ((x + knee) * decay));
}

void main() {
    float uTime = Params0.x;
    float uFlash = Params0.y;
    float uCenterX = Params0.z;
    float uCenterY = Params0.w;

    float scale = max(Params1.x, 1.0e-4);
    float uAspect = Params1.y;
    float uBandV = Params1.z;
    float uBandDir = Params1.w;

    float uSharpFlip = Params2.x;
    float uScanPhase = Params2.y;
    float uScanSpan = Params2.z;

    vec2 p = vec2((uv.x - uCenterX) * uAspect, uv.y - uCenterY) / scale;
    float edgeShape = 0.028 * sin(p.x * 7.0 + uTime * 4.0)
        + 0.016 * sin(p.x * 19.0 - uTime * 9.0)
        + 0.020 * (vnoise(vec2(p.x * 28.0, uTime * 9.0)) - 0.5);
    float band = (uv.y - uBandV) / scale - edgeShape;

    float slice = floor(p.y * 32.0);
    float frame = floor(uTime * 20.0);
    float glitchZone = exp(-band * band / 0.006);
    float glitch = step(0.55, hash(vec2(slice, frame)))
        * (hash(vec2(slice + 17.0, frame)) - 0.5)
        * 0.16 * glitchZone;

    vec2 sharpCoord = vec2(uv.x, mix(uv.y, 1.0 - uv.y, uSharpFlip));
    float sharp = texture(Sampler1, sharpCoord).a;
    vec3 skin = texture(Sampler1, sharpCoord + vec2(glitch * scale / max(uAspect, 1.0e-4), 0.0)).rgb;
    float blurred = texture(Sampler0, uv).r;

    float span = uScanSpan < 0.0 ? min(uScanSpan, -0.25 * scale) : max(uScanSpan, 0.25 * scale);
    float travel = 0.5 - 0.5 * cos(uScanPhase) + band * scale / span;
    float crossUp = acos(1.0 - 2.0 * clamp(travel, 0.0, 1.0));
    float since = min(mod(uScanPhase - crossUp, TAU), mod(uScanPhase + crossUp, TAU));
    float until = min(mod(crossUp - uScanPhase, TAU), mod(-crossUp - uScanPhase, TAU));
    float beyond = max(max(-travel, travel - 1.0), 0.0) * abs(span) / scale;

    float charge = max(falloff(since, 0.06, 0.6), falloff(until, 0.04, 0.1)) * exp(-beyond / 0.08);
    float core = charge * charge * charge;
    float crest = exp(-band * band / 0.0016);
    float near = exp(-band * band / 0.008);
    float ping = 1.0 - smoothstep(0.0, 0.5, abs(uBandDir));
    float flow = (PI - abs(uScanPhase - PI)) * 0.95;
    float streaks = 0.75 + 0.25 * vnoise(vec2(p.x * 11.0 + uTime * 0.3, p.y * 3.0 - flow));

    float rim = smoothstep(0.35, 0.95, 1.0 - abs(2.0 * blurred - 1.0));
    float outer = clamp(blurred - sharp, 0.0, 1.0);
    float rows = (0.5 + 0.5 * sin(p.y * 120.0 + uTime * 3.0)) * smoothstep(0.02, 0.06, Params1.x);

    vec3 accent = TintColor.rgb;
    vec3 hot = mix(accent, vec3(1.0), 0.45);
    float lum = dot(skin, vec3(0.299, 0.587, 0.114));
    vec3 body = mix(accent * (0.3 + 1.05 * lum), vec3(1.0), 0.55 * uFlash);
    float bodyA = sharp * (0.36 + 0.3 * charge + 0.3 * uFlash) * (1.0 - 0.14 * rows) * TintColor.a;

    vec3 light = (accent * outer * (0.18 + 0.3 * near + 0.6 * uFlash)
        + hot * rim * (0.12 + 0.35 * near + 0.6 * uFlash)
        + accent * charge * streaks * sharp * 0.75
        + mix(accent, hot, 0.5) * core * sharp * 0.4
        + hot * crest * (sharp + 0.4 * outer) * (0.7 + 0.5 * ping + uFlash)) * TintColor.a;

    vec3 col = body * bodyA + light;
    if (bodyA + max(col.r, max(col.g, col.b)) <= 0.002) {
        discard;
    }
    fragColor = vec4(col, bodyA);
}
