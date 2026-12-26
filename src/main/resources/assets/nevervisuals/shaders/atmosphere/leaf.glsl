// The same silhouette and pigment shade the leaf in flight and on the ground.
// Point y runs from the stem to the tip; point x crosses the midrib.
bool atmosphereIsBlossom(float seed, bool autumn) {
    return !autumn && seed >= 0.945;
}

vec2 atmosphereLeafContour(vec2 point, float seed, bool autumn) {
    if (atmosphereIsBlossom(seed, autumn)) {
        float radius = length(point);
        float angle = atan(point.y, point.x + 1.0e-6);
        float petals = 0.5 + 0.5 * cos(angle * 5.0 + seed * 7.0);
        return vec2(radius - (0.59 + 0.30 * petals), radius);
    }
    float t = clamp((point.y + 1.0) * 0.5, 0.0, 1.0);
    float x = point.x - (0.08 + 0.11 * seed) * (t * t - 0.28);
    if (autumn) {
        float bladeT = clamp((point.y + 0.72) / 1.72, 0.0, 1.0);
        float blade = 4.0 * bladeT * (1.0 - bladeT);
        float ribs = 1.0 - abs(fract(bladeT * 4.0 + seed * 0.25) * 2.0 - 1.0);
        float width = blade * (0.31 + 0.05 * ribs);
        if (seed > 0.34) width = sqrt(blade) * (0.45 + 0.04 * ribs) * (1.1 - 0.24 * bladeT);
        if (seed > 0.73) {
            float lobes = 0.5 + 0.5 * cos(bladeT * 21.0 + abs(x) * 2.2);
            width = blade * (0.34 + 0.32 * lobes);
        }
        float edge = max(abs(x) - width, max(-0.72 - point.y, point.y - 1.0));
        float petiole = max(abs(x + 0.055 * (point.y + 0.70)) - 0.024, max(-1.06 - point.y, point.y + 0.59));
        return vec2(min(edge, petiole), x);
    }
    float width = 1.12 * pow(t, 0.90) * sqrt(1.0 - t);
    float notch = 0.088 * smoothstep(0.79, 0.98, t);
    float edge = max(abs(x) - width, abs(point.y) - 1.0);
    return vec2(max(edge, notch - abs(x) - (1.0 - smoothstep(0.78, 0.83, t))), x);
}

vec3 atmosphereLeafPigment(vec2 point, float midrib, float seed, bool autumn) {
    if (atmosphereIsBlossom(seed, autumn)) {
        float colorBand = smoothstep(0.09, 0.67, midrib);
        vec3 petal = mix(vec3(0.89, 0.41, 0.69), vec3(0.99, 0.83, 0.96), colorBand);
        return mix(petal, vec3(1.0, 0.86, 0.65), 1.0 - smoothstep(0.095, 0.17, midrib));
    }
    float vein = 1.0 - smoothstep(0.018, 0.071, abs(midrib));
    float sides = smoothstep(-0.35, 0.35, midrib) * 0.14;
    if (autumn) {
        vec3 maroon = vec3(0.38, 0.060, 0.036);
        vec3 red = vec3(0.81, 0.15, 0.043);
        vec3 copper = vec3(0.91, 0.33, 0.075);
        vec3 gold = vec3(1.0, 0.69, 0.19);
        float hue = fract(seed * 7.13);
        vec3 base = mix(maroon, red, smoothstep(0.04, 0.31, hue));
        base = mix(base, copper, smoothstep(0.32, 0.59, hue));
        base = mix(base, gold, smoothstep(0.65, 0.95, hue));
        float ribs = 1.0 - smoothstep(0.018, 0.109, abs(fract(point.y * 2.3 + abs(midrib) * 1.45) - 0.5));
        float secondary = ribs * (1.0 - smoothstep(0.12, 0.53, abs(midrib)));
        if (point.y < -0.71) return mix(vec3(0.29, 0.11, 0.025), base, 0.42);
        return base * (0.83 + 0.09 * point.y + sides) + vec3(0.14, 0.072, 0.017) * (vein + secondary * 0.25);
    }
    vec3 stem = mix(vec3(0.69, 0.23, 0.51), vec3(0.89, 0.42, 0.68), seed);
    vec3 edge = mix(vec3(0.93, 0.67, 0.90), vec3(1.0, 0.91, 0.99), seed);
    float gradient = smoothstep(-0.65, 0.78, point.y + midrib * 0.24);
    return mix(stem, edge, gradient) * (0.92 + sides * 0.45) + vec3(0.045, 0.036, 0.043) * vein;
}
