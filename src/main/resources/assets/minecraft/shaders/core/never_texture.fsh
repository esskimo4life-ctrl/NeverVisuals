#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float AlphaCutout;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
    float cutoff = max(AlphaCutout, 0.003);
    if (color.a <= cutoff) {
        discard;
    }
    fragColor = color;
}
