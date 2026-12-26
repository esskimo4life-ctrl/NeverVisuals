#version 330 core

uniform sampler2D Sampler0;

in vec2 uv;
out vec4 fragColor;

void main() {
    float coverage = texture(Sampler0, uv).a;
    fragColor = vec4(vec3(coverage), coverage);
}
