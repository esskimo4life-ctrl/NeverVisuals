#version 330 core

uniform sampler2D Sampler0;

layout(std140) uniform TargetDischargeBlurUniforms {
    vec4 BlurParams; // x = texelDx, y = texelDy, z = blurOffset, w = unused
};

in vec2 uv;
out vec4 fragColor;

const int MAX_TAPS = 48;

float gaussian(float x, float sigma) {
    return exp(-(x * x) / (2.0 * sigma * sigma));
}

void main() {
    vec2 dir = BlurParams.xy;
    float offset = BlurParams.z;
    float sigma = max(abs(offset) * 1.5, 0.5);
    int radius = min(MAX_TAPS, int(ceil(sigma * 2.0)));

    float weightSum = gaussian(0.0, sigma);
    vec4 sum = texture(Sampler0, uv) * weightSum;

    for (int i = 1; i <= radius; i += 2) {
        float w1 = gaussian(float(i), sigma);
        float w2 = (i + 1 <= radius) ? gaussian(float(i + 1), sigma) : 0.0;
        float w = w1 + w2;
        if (w <= 1.0e-5) {
            continue;
        }
        float tapOffset = (float(i) * w1 + float(i + 1) * w2) / w;
        vec2 delta = dir * tapOffset;
        sum += (texture(Sampler0, uv + delta) + texture(Sampler0, uv - delta)) * w;
        weightSum += 2.0 * w;
    }

    fragColor = sum / max(weightSum, 1.0e-5);
}
