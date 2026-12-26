#version 150

in vec3 Position;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 vLocalPos;
out vec2 vScreenUv;

void main() {
    vLocalPos = UV0;
    vec4 clip = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vScreenUv = clip.xy * 0.5 + 0.5;
    gl_Position = clip;
}
