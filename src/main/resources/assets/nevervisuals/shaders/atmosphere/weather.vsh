#version 330 core

layout(location = 0) in vec2 aCorner;
layout(location = 1) in vec4 aPositionSize;
layout(location = 2) in vec4 aMotion;
layout(location = 3) in vec4 aWindRest;

uniform mat4 uViewProjection;
uniform vec3 uRight;
uniform vec3 uUp;
uniform int uMode;

out vec2 point;
flat out float seed;
flat out float opacity;
flat out float light;

void main() {
    point = aCorner * 1.12;
    vec3 center = aPositionSize.xyz;
    vec3 right = normalize(uRight);
    vec3 up = normalize(uUp);
    vec3 towardEye = -normalize(center);
    vec3 side;
    vec3 axis;
    float angle = aMotion.x;
    light = 1.0;

    if (uMode == 4 || uMode == 5) {
        bool landed = aWindRest.w >= 0.0;
        float tiltWeight = 1.0 - max(0.0, aWindRest.w);
        vec3 tangent = vec3(cos(angle), 0.0, sin(angle));
        vec3 bitangent = vec3(-tangent.z, 0.0, tangent.x);
        float pitch = sin(aMotion.y) * 1.06 * tiltWeight;
        axis = tangent * cos(pitch) + vec3(0.0, sin(pitch), 0.0);
        vec3 crossAxis = cross(axis, bitangent);
        float angleToRest = mod(aMotion.y + 3.14159265, 6.28318530) - 3.14159265;
        float roll = landed ? angleToRest * tiltWeight : aMotion.y;
        side = bitangent * cos(roll) + crossAxis * sin(roll);
        vec3 normal = cross(side, axis);
        light = 0.83 + 0.17 * abs(normal.y) + 0.12 * abs(dot(normal, towardEye));
        float halfWidth = uMode == 4 && aMotion.z >= 0.945 ? 0.92 : uMode == 5 ? 0.77 : 0.52;
        if (landed) {
            center.y += aPositionSize.w * (abs(axis.y) * (uMode == 5 ? 1.06 : 1.0) + abs(side.y) * halfWidth);
        }
    } else if (uMode == 1 || uMode == 3 || uMode == 6) {
        vec3 along = normalize(aWindRest.xyz);
        vec3 transverse = cross(towardEye, along);
        side = dot(transverse, transverse) > 0.001 ? normalize(transverse) : right;
        axis = along * (uMode == 1 ? 2.65 : uMode == 3 ? 2.15 : 1.0);
        side *= uMode == 6 ? 0.043 : uMode == 1 ? 0.40 : 0.90;
    } else {
        side = right * cos(angle) + up * sin(angle);
        axis = -right * sin(angle) + up * cos(angle);
        side *= 0.70 + 0.30 * abs(cos(aMotion.y));
        float edgeOn = smoothstep(0.58, 0.91, aMotion.z) * abs(sin(aMotion.y));
        side *= 1.0 - 0.40 * edgeOn;
        axis *= 1.0 + 0.40 * edgeOn;
    }

    seed = aMotion.z;
    opacity = aMotion.w;
    gl_Position = uViewProjection * vec4(center + aPositionSize.w * (side * point.x + axis * point.y), 1.0);
}
