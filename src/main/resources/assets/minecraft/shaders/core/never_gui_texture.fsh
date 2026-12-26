#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform vec4 uUvRect;
uniform vec2 uSize;
uniform float uRadius;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

float sdRoundedRect(vec2 p, vec2 b, float r) {
    vec2 q = abs(p - b) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    vec4 color = tex * vertexColor * ColorModulator;

    if (uRadius > 0.01 && uSize.x > 0.0 && uSize.y > 0.0) {
        vec2 span = max(abs(uUvRect.zw - uUvRect.xy), vec2(0.0001));
        vec2 localUv = clamp((texCoord0 - uUvRect.xy) / (uUvRect.zw - uUvRect.xy), 0.0, 1.0);
        if (abs(uUvRect.z - uUvRect.x) < 0.0001 || abs(uUvRect.w - uUvRect.y) < 0.0001) {
            localUv = vec2(0.5);
        } else {
            localUv = clamp((texCoord0 - min(uUvRect.xy, uUvRect.zw)) / span, 0.0, 1.0);
        }
        vec2 p = localUv * uSize;
        float r = min(uRadius, min(uSize.x, uSize.y) * 0.5);
        float dist = sdRoundedRect(p, uSize * 0.5, r);
        float edgeAlpha = 1.0 - smoothstep(-1.0, 0.0, dist);
        color.a *= edgeAlpha;
    }

    if (color.a <= 0.003) {
        discard;
    }
    fragColor = color;
}
