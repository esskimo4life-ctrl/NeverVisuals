#version 330 core

in vec2 uv;
uniform sampler2D uSource;
uniform vec2 uPixel;
layout(location = 0) out vec4 frag;

vec3 highlight(vec2 p) {
    vec3 color = texture(uSource, p).rgb;
    float luminance = dot(color, vec3(0.2126, 0.7152, 0.0722));
    float peak = max(max(color.r, color.g), color.b);
    return color * smoothstep(0.55, 0.95, mix(luminance, peak, 0.40));
}

void main() {
    vec2 sampleOffset = uPixel * 1.1;
    vec3 total = highlight(uv + sampleOffset)
        + highlight(uv - sampleOffset)
        + highlight(uv + sampleOffset * vec2(-1.0, 1.0))
        + highlight(uv + sampleOffset * vec2(1.0, -1.0));
    frag = vec4(total * 0.25, 1.0);
}
