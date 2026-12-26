#version 330 core

in vec2 uv;
uniform sampler2D uSource;
uniform vec2 uStep;
layout(location = 0) out vec4 frag;

void main() {
    vec3 color = texture(uSource, uv).rgb * 0.227027;
    color += (texture(uSource, uv + uStep * 1.384615).rgb + texture(uSource, uv - uStep * 1.384615).rgb) * 0.316216;
    color += (texture(uSource, uv + uStep * 3.230769).rgb + texture(uSource, uv - uStep * 3.230769).rgb) * 0.070270;
    frag = vec4(color, 1.0);
}
