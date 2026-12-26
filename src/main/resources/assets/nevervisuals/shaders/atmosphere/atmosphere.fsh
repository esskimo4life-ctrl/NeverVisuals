#version 330 core

in vec2 uv;
layout(location = 0) out vec4 fragColor;

uniform sampler2D uScene;
uniform sampler2D uDepth;
uniform sampler2D uBloomTexture;
uniform sampler2D uLightTexture;
uniform sampler2D uSoftTexture;
uniform sampler2D uShadowMap;
uniform sampler2D uSnowColumns;
uniform sampler2D uEntityMask;
uniform sampler2D uSnowField;

uniform mat4 uInverseViewProjection;
uniform vec2 uResolution;
uniform vec3 uSkyTop;
uniform vec3 uSkyHorizon;
uniform vec3 uFogCool;
uniform vec3 uFogWarm;
uniform vec3 uSunColor;
uniform vec3 uSunDirection;
uniform vec3 uSunScreen;
uniform vec3 uTerrainFog;
uniform vec3 uCameraPos;
uniform vec3 uShadowOffset;
uniform vec4 uShadowLayout;
uniform vec2 uShadowProjection;
uniform vec3 uSnowOffset;
uniform vec3 uSnowFieldOffset;

uniform int uMode;
uniform float uTime;
uniform float uDistance;
uniform float uRenderBlocks;
uniform float uOutside;
uniform float uHasSky;
uniform float uDensity;
uniform float uScatterHeight;
uniform float uShafts;
uniform float uSoftness;
uniform float uLighting;
uniform float uHaze;
uniform float uGrade;
uniform float uVignette;
uniform float uClouds;
uniform float uBloom;
uniform float uDepthZeroToOne;
uniform float uLightingPackedDepth;
uniform float uShadowStrength;
uniform float uSnowCover;
uniform float uSnowDepth;
uniform float uSnowFieldActive;
uniform float uSnowMeshRadius;
uniform float uGroundLitter;
uniform float uLightningFlash;

const int DAWN = 0, DUST = 1, SNOW = 2, EMBERS = 3, JAPAN = 4, AUTUMN = 5, STORM = 6, NIGHT = 7, AURORA = 8, BLOOD_MOON = 9, SUNSET = 10, MISTY_FOREST = 11;
const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

/* atmosphere:leaf */

bool isSkyDepth(float d) {
    return d <= 1.0e-5;
}

float hash2(vec2 p) {
    vec3 h = fract(vec3(p.xyx) * 0.1031);
    h += dot(h, h.yzx + 33.33);
    return fract((h.x + h.y) * h.z);
}

float noise(vec2 p) {
    vec2 cell = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash2(cell), hash2(cell + vec2(1.0, 0.0)), f.x),
        mix(hash2(cell + vec2(0.0, 1.0)), hash2(cell + vec2(1.0, 1.0)), f.x),
        f.y
    );
}

float terrainHash(ivec2 cell) {
    vec2 p = vec2(float(cell.x & 4095), float(cell.y & 4095));
    return hash2(p);
}

float terrainNoise(vec2 blocks, float frequency, float footprint) {
    vec2 p = blocks * frequency;
    ivec2 cell = ivec2(floor(p));
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = terrainHash(cell);
    float b = terrainHash(cell + ivec2(1, 0));
    float c = terrainHash(cell + ivec2(0, 1));
    float d = terrainHash(cell + ivec2(1, 1));
    float signal = mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
    return mix(signal, 0.5, smoothstep(0.32, 0.87, footprint * frequency));
}

float cloudNoise(vec2 p) {
    mat2 turn = mat2(0.80, 0.60, -0.60, 0.80);
    vec2 q = p;
    float acc = noise(q) * 0.533;
    q = turn * q * 2.03 + vec2(17.1, 31.7);
    acc += noise(q) * 0.267;
    q = turn * q * 2.07 - vec2(13.4, 21.9);
    acc += noise(q) * 0.133;
    q = turn * q * 2.05 + vec2(9.2, -14.6);
    acc += noise(q) * 0.067;
    return acc;
}

float cloudDetail(vec2 p) {
    mat2 turn = mat2(0.80, 0.60, -0.60, 0.80);
    float a = noise(p);
    float b = noise(turn * p * 2.09 + vec2(11.3, -7.7));
    return a * 0.66 + b * 0.34;
}

vec3 unproject(vec2 point, float depth) {
    float clipZ = uDepthZeroToOne > 0.5 ? depth : depth * 2.0 - 1.0;
    vec4 p = uInverseViewProjection * vec4(point * 2.0 - 1.0, clipZ, 1.0);
    return p.xyz / p.w;
}

vec3 clouds(vec3 sky, vec3 ray, float facing) {
    if (ray.y <= 0.015) return sky;
    bool storm = uMode == STORM;
    float y = max(ray.y, 0.015);
    float R = 8.0;
    float H = storm ? 0.22 : 0.30;
    float domeDist = sqrt(R * R * y * y + 2.0 * R * H + H * H) - R * y;
    vec2 domeXZ = ray.xz * domeDist;

    vec2 wind = vec2(0.42, 0.16) * uTime * (storm ? 0.11 : 0.032);
    vec2 p = domeXZ * (storm ? 3.4 : 4.2) + uCameraPos.xz * 0.0004 + wind;

    float broad = cloudNoise(p);
    float detail = cloudDetail(p * 2.15 + vec2(17.3, -9.1) + wind * 0.45);
    float field = broad * 0.74 + detail * 0.26;
    if (storm) {
        float billow = cloudDetail(p * 0.85 - wind * 0.35 + vec2(4.2, -6.1));
        field = broad * 0.52 + detail * 0.26 + billow * 0.22;
    }
    float threshold = storm ? 0.46 : uMode == SNOW ? 0.36
        : uMode == MISTY_FOREST ? 0.46
        : uMode == BLOOD_MOON ? 0.56 : uMode == AURORA ? 0.63
        : uMode == NIGHT ? 0.61 : uMode == JAPAN ? 0.64 : uMode == AUTUMN ? 0.65 : 0.47;
    float cover = smoothstep(threshold - 0.12, threshold + (storm ? 0.18 : 0.22), field);
    if (storm) cover = mix(0.37, 1.0, cover);
    float horizonFade = smoothstep(0.02, 0.24, ray.y);
    float strength = storm ? 1.08 : uMode == SNOW ? 0.76
        : uMode == MISTY_FOREST ? 0.64 : uMode == SUNSET ? 0.54
        : uMode == JAPAN ? 0.55 : uMode == AUTUMN ? 0.43 : uMode == BLOOD_MOON ? 0.46
        : uMode == AURORA ? 0.22 : uMode == NIGHT ? 0.24 : 0.52;
    float opacity = clamp(cover * strength * horizonFade * uClouds, 0.0, 0.92);

    vec2 sunDirXZ = normalize(uSunDirection.xz + vec2(1.0e-4));
    float relief = field - cloudDetail(p + sunDirXZ * 0.24);
    float ridge = clamp((storm ? 0.13 : 0.46) + relief * (storm ? 1.08 : 0.85)
        + (detail - 0.5) * (storm ? 0.48 : 0.36), 0.0, 1.0);
    vec3 underside = storm ? vec3(0.024, 0.032, 0.052)
        : uMode == BLOOD_MOON ? vec3(0.06, 0.015, 0.022)
        : uMode == AURORA ? vec3(0.03, 0.08, 0.10)
        : uMode == MISTY_FOREST ? vec3(0.11, 0.17, 0.16)
        : uMode == SNOW ? vec3(0.43, 0.49, 0.59)
        : mix(uSkyTop, vec3(0.48, 0.49, 0.58), 0.38);
    vec3 lit = storm ? vec3(0.26, 0.32, 0.43) : uMode == SNOW
        ? mix(vec3(0.68, 0.74, 0.82), uSunColor, 0.20) : mix(vec3(0.83, 0.88, 0.94), uSunColor, 0.33);
    if (uMode == EMBERS) lit *= vec3(0.88, 0.33, 0.12);
    if (uMode == JAPAN) lit = mix(lit, vec3(0.43, 0.27, 0.64), 0.66);
    if (uMode == NIGHT) lit = mix(underside, vec3(0.27, 0.37, 0.64), 0.60);
    if (uMode == AURORA) lit = mix(underside, vec3(0.16, 0.52, 0.44), 0.52);
    if (uMode == BLOOD_MOON) lit = mix(underside, vec3(0.48, 0.10, 0.12), 0.68);
    if (uMode == SUNSET) lit = mix(vec3(0.96, 0.54, 0.32), vec3(1.0, 0.84, 0.54), ridge);
    if (uMode == MISTY_FOREST) lit = mix(underside, vec3(0.42, 0.55, 0.49), 0.58);
    vec3 cloud = mix(underside, lit, ridge) + uSunColor * pow(facing, 6.0) * (storm ? 0.012 : 0.14);
    float aerial = (1.0 - smoothstep(0.04, 0.32, ray.y)) * 0.45;
    cloud = mix(cloud, uSkyHorizon, aerial);
    return mix(sky, cloud, opacity);
}

vec3 auroraRibbons(vec3 ray) {
    if (ray.y <= 0.02) return vec3(0.0);
    vec2 proj = ray.xz / (max(ray.y, 0.08) + 0.18);
    float wave1 = sin(proj.x * 1.45 + uTime * 0.22 + noise(proj * 0.75 + uTime * 0.05) * 3.4);
    float wave2 = sin(proj.x * 2.35 - proj.y * 0.9 - uTime * 0.17 + noise(proj * 1.2 - uTime * 0.04) * 2.8);
    float curtain1 = exp(-abs(proj.y - 0.55 - wave1 * 0.42) * 3.8);
    float curtain2 = exp(-abs(proj.y - 1.15 - wave2 * 0.36) * 4.4);
    float rays = 0.58 + 0.42 * sin(proj.x * 16.0 + uTime * 0.65 + noise(proj * 3.5) * 4.0);
    float elevMask = smoothstep(0.04, 0.24, ray.y) * (1.0 - smoothstep(0.62, 0.96, ray.y));
    vec3 green = vec3(0.12, 0.92, 0.58);
    vec3 cyan = vec3(0.10, 0.72, 0.95);
    vec3 violet = vec3(0.55, 0.22, 0.88);
    vec3 c1 = mix(green, mix(cyan, violet, smoothstep(0.18, 0.60, ray.y)), 0.45);
    vec3 c2 = mix(cyan, violet, smoothstep(0.15, 0.55, ray.y));
    return (c1 * curtain1 + c2 * curtain2 * 0.72) * rays * elevMask * (0.65 + 0.35 * uBloom);
}

vec3 skyColor(vec3 ray, float facing, bool solarCore) {
    float horizon = pow(1.0 - clamp(ray.y, 0.0, 1.0), uMode == JAPAN ? 3.7 : 3.1);
    vec3 color = mix(uSkyTop, uSkyHorizon, horizon);
    if (uMode == JAPAN) {
        float middle = horizon * (1.0 - horizon) * 2.2;
        color = mix(color, vec3(0.47, 0.34, 0.68), middle);
        color += uSunColor * pow(facing, 18.0) * (0.032 + 0.08 * uBloom) * (0.35 + 0.65 * horizon);
    }
    if (uMode == DAWN) {
        float light = pow(facing, 9.0);
        vec3 rose = mix(vec3(0.61, 0.40, 0.47), uSkyHorizon, 0.26);
        color = mix(color, rose, horizon * (0.83 - 0.42 * light) * uLighting);
    }
    if (uMode == EMBERS) {
        float glow = pow(facing, 3.4) * pow(horizon, 0.52);
        color = mix(vec3(0.125, 0.038, 0.061), vec3(0.36, 0.095, 0.068), horizon * 0.65);
        color += vec3(0.81, 0.25, 0.041) * glow * 0.84;
    }
    if (uMode == SNOW) color = mix(color, vec3(0.56, 0.64, 0.75), 0.34);
    if (uMode == SUNSET) {
        float golden = pow(facing, 5.0) * pow(horizon, 0.65);
        color = mix(color, vec3(0.95, 0.36, 0.24), horizon * 0.42);
        color += vec3(1.0, 0.56, 0.18) * golden * 0.46;
    }
    if (uMode == BLOOD_MOON) {
        color = mix(color, vec3(0.36, 0.045, 0.07), horizon * 0.55);
    }
    if (uMode == MISTY_FOREST) {
        color = mix(color, vec3(0.34, 0.48, 0.44), horizon * 0.50);
    }
    if (solarCore && (uMode == JAPAN || uMode == NIGHT || uMode == AURORA || uMode == BLOOD_MOON)) {
        vec2 p = vec2(atan(ray.z, ray.x), asin(clamp(ray.y, -1.0, 1.0))) * 220.0;
        float seed = hash2(floor(p));
        float star = (1.0 - smoothstep(0.028, 0.105, length(fract(p) - 0.5))) * smoothstep(0.958, 1.0, seed);
        float twinkle = 0.78 + 0.22 * sin(uTime * 1.7 + seed * 83.0);
        vec3 starTint = uMode == BLOOD_MOON ? vec3(1.0, 0.72, 0.72) : vec3(0.86, 0.90, 1.0);
        color += starTint * star * twinkle * smoothstep(0.04, 0.22, ray.y) * (uMode == AURORA ? 0.85 : 0.6);
    }
    if (solarCore && uMode == AURORA) {
        color += auroraRibbons(ray);
    }
    float disc = smoothstep(0.99917, 0.99965, facing);
    float halo = pow(facing, 92.0) * (0.12 + 0.26 * uBloom) + pow(facing, 22.0) * (0.031 + 0.105 * uBloom);
    float visibleSun = uMode == SNOW || uMode == STORM ? 0.0 : 1.0;
    if (solarCore) {
        if (uMode == JAPAN) {
            color += uSunColor * (disc * 0.45 + halo * 0.83);
        } else if (uMode == BLOOD_MOON) {
            float moonDisc = smoothstep(0.9986, 0.99945, facing);
            color += vec3(0.98, 0.16, 0.14) * (moonDisc * 0.78 + pow(facing, 18.0) * 0.28);
        } else {
            float warmScatter = (uMode == DAWN || uMode == SUNSET) ? pow(facing, 34.0) * horizon * 0.12 * uLighting : 0.0;
            color += uSunColor * (disc * 0.37 + halo + warmScatter) * visibleSun;
        }
    }
    return color;
}

float heightIntegral(float height, float scale) {
    return height < 0.0 ? height : scale * (1.0 - exp(-height / scale));
}

float fogAmount(vec3 ray, float distanceToSurface, float facing) {
    float dist = min(distanceToSurface, max(48.0, max(uDistance, uRenderBlocks * 1.15)));
    float start = 3.5;
    float amount = uMode == DAWN ? uDensity * 0.92 : uHaze * 0.42;
    if (uMode == STORM) amount *= 1.45;
    if (uMode == SNOW) amount *= 1.02;
    if (uMode == NIGHT) amount *= 0.60;
    if (uMode == AURORA) amount *= 0.65;
    if (uMode == BLOOD_MOON) amount *= 1.05;
    if (uMode == SUNSET) amount *= 0.78;
    if (uMode == MISTY_FOREST) amount *= 1.65;
    if (amount <= 0.0) return 0.0;
    float scale = uMode == STORM ? 15.0 : uMode == MISTY_FOREST ? 11.0 : 22.0;
    float rise = ray.y * dist;
    float eyeHeight = uMode == DAWN ? uCameraPos.y - uScatterHeight : -4.0;
    float layer = abs(rise) < 0.08
        ? exp(-max(eyeHeight + rise * 0.5, 0.0) / scale)
        : (heightIntegral(eyeHeight + rise, scale) - heightIntegral(eyeHeight, scale)) / rise;
    float optical = 0.068 + 0.30 * clamp(layer, 0.0, 1.0);
    float distantLight = max(uOutside, smoothstep(14.0, 42.0, dist) * 0.42);
    float lighting = uMode == JAPAN ? 0.84 : 0.38 + 0.62 * distantLight;
    float lowRdBoost = clamp(128.0 / max(uRenderBlocks, 24.0), 1.0, 2.75);
    float nearProtect = smoothstep(3.0, 14.0, dist);
    float extinction = max(0.0, dist - start) * optical * amount * lighting * mix(1.0, lowRdBoost, nearProtect);
    float extinctionScale = uMode == STORM ? 0.025 : uMode == SNOW ? 0.022 : 0.018;
    return 1.0 - exp(-extinction * extinctionScale * (1.0 + 0.12 * facing));
}

float sampleShadowCompare(vec2 uvCoord, float reference) {
    vec2 size = vec2(textureSize(uShadowMap, 0));
    vec2 pos = uvCoord * size - 0.5;
    ivec2 c = ivec2(floor(pos));
    vec2 f = fract(pos);
    float s00 = reference <= texelFetch(uShadowMap, clamp(c, ivec2(0), ivec2(size) - 1), 0).r ? 1.0 : 0.0;
    float s10 = reference <= texelFetch(uShadowMap, clamp(c + ivec2(1, 0), ivec2(0), ivec2(size) - 1), 0).r ? 1.0 : 0.0;
    float s01 = reference <= texelFetch(uShadowMap, clamp(c + ivec2(0, 1), ivec2(0), ivec2(size) - 1), 0).r ? 1.0 : 0.0;
    float s11 = reference <= texelFetch(uShadowMap, clamp(c + ivec2(1, 1), ivec2(0), ivec2(size) - 1), 0).r ? 1.0 : 0.0;
    return mix(mix(s00, s10, f.x), mix(s01, s11, f.x), f.y);
}

vec3 applySunShadow(vec3 base, vec3 worldPos) {
    if (uShadowStrength <= 0.0) return base;
    vec3 point = worldPos + uShadowOffset;
    float size = uShadowLayout.x;
    float edge = min(min(min(point.x, point.z), min(size - point.x, size - point.z)),
        min(point.y, uShadowLayout.y - point.y));
    if (edge <= 0.0) return base;
    float along = uShadowLayout.w > 0.0 ? point.x : size - point.x;
    float row = point.y + 0.18 + uShadowProjection.x * (size - along) + uShadowProjection.y;
    float reference = 1.0 - (along + 0.075) / size;
    vec2 texSize = vec2(textureSize(uShadowMap, 0));
    vec2 shadowUv = vec2(point.z / size, (row * uShadowLayout.z) / max(texSize.y, 1.0));
    if (any(lessThan(shadowUv, vec2(0.0))) || any(greaterThan(shadowUv, vec2(1.0)))) return base;
    float lit = sampleShadowCompare(shadowUv, reference);
    float occlusion = 1.0 - lit;
    float amount = occlusion * smoothstep(0.0, 7.0, edge) * uShadowStrength * smoothstep(0.25, 0.95, uOutside);
    return base * (1.0 - amount * vec3(1.0, 0.91, 0.79));
}

vec2 snowCoverField(vec2 blocks, float footprint) {
    float drift = terrainNoise(blocks + vec2(13.0, 27.0), 0.25, footprint);
    float breakUp = terrainNoise(blocks, 1.0, footprint);
    float field = drift * 0.62 + breakUp * 0.38;
    float threshold = mix(0.83, 0.05, uSnowCover);
    float edgeWidth = mix(0.09, 0.17, smoothstep(0.07, 0.7, footprint));
    float patches = smoothstep(threshold - edgeWidth, threshold + edgeWidth, field);
    float dusting = smoothstep(0.34, 0.94, uSnowCover) * 0.50;
    float amount = mix(dusting, 1.0, patches) * smoothstep(0.0, 0.48, uSnowCover);
    float powder = smoothstep(threshold - 0.02, threshold + 0.39, field);
    return vec2(amount, powder);
}

vec3 winterSnowShade(vec3 base, vec2 blocks, float footprint, float powder, float shadeLuma) {
    float grain = terrainNoise(blocks, 16.0, footprint);
    float blockTexture = clamp(dot(base, LUMA) / max(shadeLuma, 0.25), 0.0, 1.0);
    vec3 snow = mix(vec3(0.75, 0.80, 0.88), vec3(0.95, 0.97, 1.0), powder);
    snow += vec3((grain - 0.5) * 0.07 + (blockTexture - 0.42) * 0.24);
    return snow * clamp(shadeLuma * 1.15 + 0.18, 0.22, 1.06);
}

vec3 groundLitter(vec3 base, vec2 blocks, float footprint, float exposed, bool autumn) {
    float distantFade = 1.0 - smoothstep(0.24, 0.68, footprint);
    if (distantFade <= 0.0) return base;
    float litterPatch = terrainNoise(blocks + vec2(27.0, 64.0), 0.25, footprint);
    float density = uGroundLitter * (autumn ? mix(0.32, 0.88, litterPatch) : mix(0.24, 0.72, litterPatch));
    float lumaLift = clamp(dot(base, LUMA) * 1.15 + 0.22, 0.25, 1.0);
    for (int layer = 0; layer < 2; ++layer) {
        float frequency = layer == 0 ? 2.0 : 4.0;
        vec2 tile = blocks * frequency + vec2(float(layer) * 0.61);
        ivec2 cell = ivec2(floor(tile));
        float rnd = terrainHash(cell);
        if (rnd > density) continue;
        vec2 seed = vec2(terrainHash(cell + ivec2(13, 71)), terrainHash(cell + ivec2(37, 59)));
        vec2 pt = fract(tile) - mix(vec2(0.30), vec2(0.70), seed);
        float angle = seed.x * 6.2831853;
        float c = cos(angle);
        float s = sin(angle);
        pt = mat2(c, -s, s, c) * pt / mix(0.13, 0.27, seed.y);
        float aa = clamp(footprint * frequency * 3.0, 0.04, 0.46);
        float halfWidth = atmosphereIsBlossom(seed.y, autumn) ? 0.92 : autumn ? 0.77 : 0.66;
        if (abs(pt.x) > halfWidth + aa || abs(pt.y) > 1.08 + aa) continue;
        vec2 leaf = atmosphereLeafContour(pt, seed.y, autumn);
        float ink = 1.0 - smoothstep(-aa, aa, leaf.x);
        vec3 pigment = atmosphereLeafPigment(pt, leaf.y, seed.y, autumn) * lumaLift;
        base = mix(base, pigment, ink * exposed * distantFade * (autumn ? 0.94 : 0.90));
    }
    return base;
}

vec3 applyScreenTerrainMaterials(vec3 color, vec3 position, vec3 dx, vec3 dy, float terrainMask) {
    if (terrainMask <= 0.05) return color;
    vec3 worldPos = position + uCameraPos;
    vec3 normal = cross(dx, dy);
    normal *= inversesqrt(max(1.0e-12, dot(normal, normal)));
    if (dot(position, normal) > 0.0) normal = -normal;

    float footprint = clamp(max(length(dFdx(worldPos.xz)), length(dFdy(worldPos.xz))), 0.001, 2.0);
    float slope = smoothstep(0.57, 0.87, normal.y);
    float exposure = smoothstep(0.05, 0.45, uOutside) * terrainMask;
    float shadeLuma = dot(color, LUMA);

    if (uMode == SNOW && uSnowCover > 0.0 && exposure > 0.0) {
        if (abs(normal.y) < 0.24 && uSnowDepth > 0.0 && dot(normal.xz, normal.xz) > 0.5) {
            vec2 inset = worldPos.xz - normal.xz * 0.025;
            ivec2 cell = ivec2(floor(inset + uSnowOffset.xz));
            ivec2 size = textureSize(uSnowColumns, 0);
            if (all(greaterThanEqual(cell, ivec2(0))) && all(lessThan(cell, size))) {
                float top = texelFetch(uSnowColumns, cell, 0).r;
                float belowTop = top - worldPos.y;
                float sideFoot = max(footprint, fwidth(worldPos.y));
                if (belowTop >= -0.02 && belowTop <= 0.55 && sideFoot <= 0.42) {
                    vec2 cov = snowCoverField(inset, sideFoot);
                    float grain = terrainNoise(inset, 8.0, sideFoot);
                    float thickness = uSnowDepth * mix(0.12, 0.34, cov.y) * mix(0.84, 1.08, grain) * smoothstep(0.10, 0.78, cov.x);
                    float aa = clamp(sideFoot * 0.8, 0.008, 0.12);
                    float rim = 1.0 - smoothstep(max(0.0, thickness - aa), thickness + aa, belowTop);
                    float bottom = smoothstep(0.02, max(0.021, thickness), belowTop);
                    vec3 snow = winterSnowShade(color, inset, sideFoot, cov.y, shadeLuma);
                    snow *= mix(vec3(0.95, 0.97, 1.0), vec3(0.82, 0.86, 0.93), bottom);
                    color = mix(color, snow, rim * cov.x * exposure * (1.0 - smoothstep(0.16, 0.42, sideFoot)) * 0.94);
                }
            }
        }
        float exposed = slope * exposure;
        if (exposed > 0.01) {
            float waterMask = smoothstep(0.06, 0.16, color.b - color.r)
                * smoothstep(0.01, 0.09, color.b - color.g)
                * smoothstep(0.82, 0.96, normal.y);
            if (waterMask > 0.01) {
                vec3 iceCol = mix(vec3(0.56, 0.72, 0.86), vec3(0.84, 0.92, 0.98), terrainNoise(worldPos.xz, 1.5, footprint));
                color = mix(color, iceCol, waterMask * exposed * uSnowCover * 0.85);
            }
            vec2 cov = snowCoverField(worldPos.xz, footprint);
            float snowWeight = cov.x * exposed * (1.0 - waterMask * 0.7) * 0.94;
            vec3 snowCol = winterSnowShade(color, worldPos.xz, footprint, cov.y, shadeLuma);
            if (uSnowFieldActive > 0.5) {
                vec2 fieldUv = (worldPos.xz + uSnowFieldOffset.xz) / max(uSnowFieldOffset.y, 1.0);
                if (all(greaterThan(fieldUv, vec2(0.004))) && all(lessThan(fieldUv, vec2(0.996)))) {
                    vec4 sf = texture(uSnowField, fieldUv);
                    float accum = smoothstep(0.02, 0.36, sf.r);
                    float texel = 1.0 / 256.0;
                    vec4 sL = texture(uSnowField, fieldUv - vec2(texel, 0.0));
                    vec4 sR = texture(uSnowField, fieldUv + vec2(texel, 0.0));
                    vec4 sD = texture(uSnowField, fieldUv - vec2(0.0, texel));
                    vec4 sU = texture(uSnowField, fieldUv + vec2(0.0, texel));
                    float hL = sL.r * (1.0 - 0.80 * sL.g) + sL.b * 0.35;
                    float hR = sR.r * (1.0 - 0.80 * sR.g) + sR.b * 0.35;
                    float hD = sD.r * (1.0 - 0.80 * sD.g) + sD.b * 0.35;
                    float hU = sU.r * (1.0 - 0.80 * sU.g) + sU.b * 0.35;
                    vec3 bumpN = normalize(vec3((hL - hR) * 2.8, 1.0, (hD - hU) * 2.8));
                    float sunRelief = clamp(dot(bumpN, uSunDirection) * 0.45 + 0.78, 0.55, 1.15);
                    snowCol *= sunRelief;
                    snowCol = mix(snowCol, snowCol * vec3(0.72, 0.80, 0.93), sf.g * 0.65);
                    snowCol += vec3(0.09, 0.10, 0.12) * sf.b;
                    float radialDist = length(position.xz);
                    float farFieldWeight = mix(accum, 1.0, smoothstep(uSnowMeshRadius, uSnowMeshRadius + 10.0, radialDist));
                    snowWeight *= mix(1.0, farFieldWeight, step(0.20, sf.a));
                }
            }
            color = mix(color, snowCol, snowWeight);
        }
    } else if ((uMode == JAPAN || uMode == AUTUMN) && exposure > 0.0) {
        bool autumn = uMode == AUTUMN;
        if (uGrade > 0.0) {
            float greenDom = max(
                smoothstep(0.012, 0.095, color.g - max(color.r, color.b)),
                smoothstep(0.02, 0.11, color.g - color.b) * smoothstep(-0.03, 0.05, color.g - color.r * 0.93)
            );
            if (greenDom > 0.01) {
                float var = terrainNoise(worldPos.xz + vec2(97.0, 17.0), 0.125, footprint);
                vec3 seasonal;
                float weight;
                if (autumn) {
                    if (slope > 0.65) {
                        seasonal = mix(vec3(0.64, 0.45, 0.17), vec3(0.92, 0.72, 0.28), var) * clamp(shadeLuma * 1.45 + 0.18, 0.25, 1.12);
                        weight = 0.78;
                    } else {
                        seasonal = mix(vec3(0.78, 0.17, 0.04), vec3(0.98, 0.60, 0.14), var) * clamp(shadeLuma * 1.45 + 0.16, 0.24, 1.12);
                        weight = 0.88;
                    }
                } else {
                    seasonal = mix(vec3(0.54, 0.21, 0.41), vec3(0.99, 0.67, 0.84), clamp(shadeLuma * 1.35 + var * 0.25, 0.12, 1.0));
                    weight = slope > 0.65 ? 0.42 : 0.86;
                }
                color = mix(color, seasonal, greenDom * smoothstep(0.0, 0.62, uGrade) * terrainMask * weight);
            }
        }
        float exposed = slope * exposure;
        if (uGroundLitter > 0.0 && exposed > 0.01) {
            color = groundLitter(color, worldPos.xz, footprint, exposed, autumn);
        }
    } else if (uMode == STORM && uHaze > 0.0 && exposure > 0.0) {
        float damp = terrainNoise(worldPos.xz + vec2(21.0, 7.0), 0.50, footprint);
        color *= 1.0 - slope * exposure * uHaze * mix(0.065, 0.19, damp);
    }

    return applySunShadow(color, worldPos);
}

vec3 grade(vec3 color) {
    vec3 tint = vec3(1.0);
    if (uMode == DUST) tint = vec3(1.10, 1.025, 0.86);
    if (uMode == SNOW) tint = vec3(0.87, 0.94, 1.055);
    if (uMode == EMBERS) tint = vec3(0.68, 0.48, 0.65);
    if (uMode == JAPAN) tint = vec3(1.06, 0.97, 1.06);
    if (uMode == AUTUMN) tint = vec3(1.12, 1.036, 0.78);
    if (uMode == STORM) {
        float green = smoothstep(0.016, 0.12, color.g - color.r) * smoothstep(0.02, 0.14, color.g - color.b);
        tint = mix(vec3(0.88, 0.90, 0.91), vec3(1.10, 0.96, 0.40), green);
    }
    if (uMode == AURORA) tint = vec3(0.76, 1.02, 1.04);
    if (uMode == BLOOD_MOON) tint = vec3(1.12, 0.64, 0.68);
    if (uMode == SUNSET) tint = vec3(1.15, 0.96, 0.78);
    if (uMode == MISTY_FOREST) tint = vec3(0.86, 1.03, 0.93);
    if (uMode == NIGHT) {
        float luminance = dot(color, LUMA);
        vec3 moon = vec3(0.34, 0.51, 1.08) * luminance;
        float warmth = smoothstep(0.13, 0.38, color.r - color.b) * smoothstep(0.38, 0.78, luminance) * 0.44;
        return mix(color, mix(moon, color, warmth), uGrade * 0.86);
    }
    return mix(color, color * tint, uGrade);
}

vec3 surfaceLight(vec3 color, vec3 ray, vec3 dx, vec3 dy, float cleanDepth) {
    float luminance = dot(color, LUMA);
    vec3 normal = cross(dx, dy);
    normal *= inversesqrt(max(1.0e-12, dot(normal, normal)));
    if (dot(ray, normal) > 0.0) normal = -normal;
    float diffuse = max(0.0, dot(normal, uSunDirection));
    float upward = max(normal.y, 0.0);
    vec3 cool = uMode == NIGHT ? vec3(0.62, 0.77, 1.13)
        : uMode == AURORA ? vec3(0.56, 0.94, 0.92)
        : uMode == BLOOD_MOON ? vec3(0.95, 0.48, 0.52)
        : uMode == MISTY_FOREST ? vec3(0.74, 0.92, 0.86)
        : uMode == JAPAN ? vec3(0.81, 0.81, 1.07) : vec3(0.78, 0.87, 1.035);
    if (uMode == STORM) cool = vec3(0.85, 0.89, 0.93);
    vec3 warm = mix(vec3(1.0), uSunColor, 0.41) + vec3(0.31);
    float skyLight = smoothstep(0.045, 0.34, luminance) * uHasSky;
    float source = uMode == STORM || uMode == SNOW ? 0.27 : uMode == NIGHT ? 0.36 : 1.0;
    float directional = (0.58 * diffuse + 0.42 * upward) * source;
    color *= mix(vec3(1.0), mix(cool, warm, directional), skyLight * uLighting * cleanDepth);
    float contrast = 1.0 + (0.17 - 0.10 * luminance) * uLighting;
    return max(vec3(0.0), (color - luminance) * contrast + luminance);
}

void main() {
    vec4 original = texture(uScene, uv);
    float depth = texture(uDepth, uv).r;
    bool sky = isSkyDepth(depth);
    float farZ = 1.0e-4;
    vec3 position = unproject(uv, sky ? farZ : depth);
    float positionLength = length(position);
    vec3 ray = position / max(1.0e-6, positionLength);
    float distanceToSurface = sky ? max(uDistance * 2.5, 320.0) : positionLength;
    vec3 sunRay = uMode == JAPAN && !sky && distanceToSurface < 18.0 ? normalize(unproject(uv, farZ)) : ray;
    float facing = max(dot(sunRay, uSunDirection), 0.0);
    float fog = fogAmount(ray, distanceToSurface, facing);
    vec3 dx = dFdx(position);
    vec3 dy = dFdy(position);
    vec4 light = !sky && (uLighting > 0.0 || uSoftness > 0.0) ? texture(uLightTexture, uv) : vec4(0.0);
    vec3 color = original.rgb;

    vec2 pxStep = 1.0 / max(uResolution, vec2(1.0));
    float entityMask = max(texture(uEntityMask, uv).a, max(texture(uEntityMask, uv + vec2(pxStep.x, 0.0)).a, texture(uEntityMask, uv - vec2(pxStep.x, 0.0)).a));
    bool isEntity = !sky && entityMask > 0.05;

    if (sky && uHasSky > 0.5) {
        color = skyColor(ray, facing, true);
        if (uClouds > 0.0) color = clouds(color, ray, facing);
        float skyHorizonMist = (1.0 - smoothstep(0.0, 0.24, abs(ray.y))) * clamp(0.24 + 0.36 * uHaze + 0.18 * uDensity, 0.18, 0.62);
        vec3 mistCol = uMode == DAWN ? mix(uSkyHorizon, uFogWarm, 0.55) : mix(uSkyHorizon, uFogCool, 0.50);
        color = mix(color, mistCol, skyHorizonMist);
    } else if (!sky && !isEntity) {
        float z = positionLength;
        float lightZ = uLightingPackedDepth > 0.5 ? light.a * 1024.0 : light.a;
        float discontinuity = max(length(dx), length(dy));
        float cleanDepth = 1.0 - smoothstep(max(0.10, z * 0.013), max(0.30, z * 0.035), discontinuity);
        float depthMatch = 1.0 - smoothstep(max(0.19, z * 0.025), max(0.48, z * 0.105), abs(z - lightZ));
        float confidence = cleanDepth * depthMatch;
        if (uSoftness > 0.0 && z < 900.0) {
            float focus = max(0.22 * (1.0 - smoothstep(0.55, 4.0, z)), smoothstep(9.0, 50.0, z));
            float softness = uSoftness * focus * confidence * (0.62 + 0.38 * fog);
            if (softness > 0.012) color = mix(color, texture(uSoftTexture, uv).rgb, softness);
        }
        float relStep = (length(dx) + length(dy)) / max(z, 1.0);
        float terrainMask = 1.0 - smoothstep(0.18, 0.48, relStep);
        color = applyScreenTerrainMaterials(color, position, dx, dy, terrainMask);
        color = grade(color);
        if (uLighting > 0.0) color = surfaceLight(color, ray, dx, dy, terrainMask);
    }

    float warmFog = pow(facing, uMode == JAPAN ? 5.0 : 3.0);
    if (uMode == SNOW) warmFog *= 0.22;
    vec3 fogColor = mix(uFogCool, uFogWarm, warmFog);
    if (uMode == DAWN) fogColor = mix(fogColor, vec3(0.62, 0.43, 0.48), 0.55 * (1.0 - pow(facing, 12.0)) * uLighting);
    float horizon = pow(1.0 - clamp(abs(ray.y), 0.0, 1.0), 6.0);
    float fogMix = sky ? fog * 0.29 * horizon * uHasSky : fog * 0.83;
    if (isEntity) {
        fogMix *= smoothstep(14.0, 48.0, distanceToSurface);
    }
    if (!sky && !isEntity && uHasSky > 0.5) {
        float range = max(length(position.xz), abs(position.y));
        if (uMode == JAPAN) {
            float distant = smoothstep(0.54, 0.98, range / max(uDistance, 24.0));
            if (distant > 0.001) {
                fogColor = mix(fogColor, skyColor(ray, facing, false), distant);
                fogMix = max(fogMix, distant);
            }
        } else if (uTerrainFog.y > 0.0) {
            float distant = smoothstep(uTerrainFog.x, uTerrainFog.y, range) * uTerrainFog.z;
            if (distant > 0.001) {
                float skyline = 1.0 - smoothstep(0.025, 0.38, abs(ray.y));
                vec3 edgeColor = uMode == DAWN ? fogColor : uFogCool;
                if (uMode == SNOW) edgeColor = mix(uFogCool, uSkyTop, 0.62) * 0.90;
                if (skyline > 0.001) {
                    vec3 edgeRay = normalize(vec3(ray.x, max(0.0, ray.y), ray.z));
                    float edgeFacing = max(dot(edgeRay, uSunDirection), 0.0);
                    vec3 skyAtEdge = skyColor(edgeRay, edgeFacing, false);
                    if (uClouds > 0.0) skyAtEdge = clouds(skyAtEdge, edgeRay, edgeFacing);
                    edgeColor = mix(edgeColor, skyAtEdge, skyline);
                }
                fogColor = mix(fogColor, edgeColor, distant);
                fogMix = max(fogMix, distant);
            }
        }
    }
    color = mix(color, fogColor, fogMix);

    if (uMode == STORM && uLightningFlash > 0.001) {
        float flash = uLightningFlash * (sky ? 1.0 : (0.30 + 0.70 * uOutside));
        color += vec3(0.30, 0.38, 0.52) * flash;
    }
    if (!sky && uLighting > 0.0) {
        float glare = pow(facing, 34.0) * (0.024 + 0.080 * uBloom) * light.b;
        if (uMode == JAPAN) {
            float airPath = smoothstep(2.0, 22.0, distanceToSurface);
            glare = airPath * (glare + pow(facing, 16.0) * (0.025 + 0.075 * uBloom));
        }
        color += uSunColor * glare * (0.4 + 0.6 * fog) * uLighting;
    }
    if (!sky && uShafts > 0.001) {
        vec2 fromSun = (uv - uSunScreen.xy) * vec2(uResolution.x / max(uResolution.y, 1.0), 1.0);
        float beam = light.g * exp(-dot(fromSun, fromSun) * 2.05) * smoothstep(0.16, 0.90, facing);
        float path = uMode == JAPAN ? smoothstep(1.6, 14.0, distanceToSurface) : 1.0;
        color += uSunColor * beam * uShafts * (0.28 + 0.85 * fog) * path;
    }
    if (uBloom > 0.0) {
        vec3 highlight = texture(uBloomTexture, uv).rgb;
        color += highlight * (1.0 - clamp(dot(color, LUMA), 0.0, 1.0)) * uBloom * 0.45;
    }

    vec2 q = uv * 2.0 - 1.0;
    float edge = smoothstep(0.30, 1.55, dot(q, q));
    color *= 1.0 - edge * uVignette * 0.36;
    if (uMode == SNOW) color = mix(color, vec3(0.74, 0.85, 0.96), pow(edge, 3.0) * uVignette * 0.10);
    fragColor = vec4(clamp(color, 0.0, 1.0), original.a);
}
