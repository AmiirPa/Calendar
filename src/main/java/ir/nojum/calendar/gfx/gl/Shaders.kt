package ir.nojum.calendar.gfx.gl

/**
 * GLSL ES 3.00 sources for the 3D engine. Pure Kotlin constants so the JVM harness can dump and validate them
 * with glslang (test/F/check_shaders.mjs). Sphere mapping convention (Mesh.sphere):
 *   pos = (cosφ·sinλ, sinφ, cosφ·cosλ), u = (λ+π)/2π, v = (π/2−φ)/π  → Greenwich (λ=0) faces +Z, north = +Y.
 */
object Shaders {
    private const val H = "#version 300 es\nprecision highp float;\n"

    // ------------------------------------------------------------------ planets
    val PLANET_VS = H + """
layout(location=0) in vec3 aPos;
layout(location=1) in vec2 aUv;
uniform mat4 uMvp;
uniform mat4 uModel;
out vec3 vWorld;
out vec3 vObj;
out vec2 vUv;
void main() {
    vec4 w = uModel * vec4(aPos, 1.0);
    vWorld = w.xyz; vObj = aPos; vUv = aUv;
    gl_Position = uMvp * vec4(aPos, 1.0);
}
"""

    /** Flags: 1 night lights, 2 clouds, 4 normal map, 8 specular map, 16 atmosphere rim, 32 ring shadow, 64 point light (sun at uSunPos). */
    val PLANET_FS = H + """
in vec3 vWorld;
in vec3 vObj;
in vec2 vUv;
uniform sampler2D uDay;
uniform sampler2D uNight;
uniform sampler2D uClouds;
uniform sampler2D uNormal;
uniform sampler2D uSpec;
uniform sampler2D uRing;
uniform int uFlags;
uniform mat3 uRot;
uniform vec3 uSunPos;
uniform vec3 uSunDir;
uniform vec3 uCam;
uniform vec3 uCenter;
uniform float uRadius;
uniform vec3 uAtmo;
uniform float uCloudShift;
uniform float uAmbient;
uniform float uExposure;
uniform vec3 uRingN;
uniform vec2 uRingR;
uniform float uNormalStrength;
out vec4 frag;

vec3 toLin(vec3 c) { return c * c; }

void main() {
    vec3 n0 = normalize(vObj);
    vec3 Ng = normalize(uRot * n0);
    vec3 L = (uFlags & 64) != 0 ? normalize(uSunPos - vWorld) : normalize(uSunDir);
    vec3 V = normalize(uCam - vWorld);
    vec3 N = Ng;
    if ((uFlags & 4) != 0) {
        vec3 t = normalize(vec3(n0.z, 0.0, -n0.x) + vec3(1e-5, 0.0, 0.0));
        vec3 b = cross(n0, t);
        vec3 nm = texture(uNormal, vUv).xyz * 2.0 - 1.0;
        nm.xy *= uNormalStrength;
        N = normalize(uRot * normalize(t * nm.x + b * nm.y + n0 * nm.z));
    }
    float ndlG = dot(Ng, L);
    float ndl = max(dot(N, L), 0.0);
    float term = smoothstep(-0.12, 0.18, ndlG);
    vec3 albedo = toLin(texture(uDay, vUv).rgb);
    float shadow = 1.0;
    if ((uFlags & 32) != 0) {
        float d = dot(L, uRingN);
        if (abs(d) > 1e-4) {
            float t = dot(uCenter - vWorld, uRingN) / d;
            if (t > 0.0) {
                float r = length(vWorld + L * t - uCenter) / uRadius;
                if (r > uRingR.x && r < uRingR.y) shadow = 1.0 - 0.85 * texture(uRing, vec2((r - uRingR.x) / (uRingR.y - uRingR.x), 0.5)).a;
            }
        }
    }
    vec3 col = albedo * (ndl * term * shadow + uAmbient);
    if ((uFlags & 2) != 0) {
        float c = texture(uClouds, vUv + vec2(uCloudShift, 0.0)).r;
        float cs = texture(uClouds, vUv + vec2(uCloudShift - 0.0015, 0.0008)).r;
        col *= 1.0 - 0.45 * cs * term;
        col = mix(col, vec3(1.0) * (max(ndlG, 0.0) * shadow + uAmbient * 0.5), c * 0.92);
        if ((uFlags & 1) != 0) col += toLin(texture(uNight, vUv).rgb) * (1.0 - c) * smoothstep(0.12, -0.18, ndlG) * 2.2;
    } else if ((uFlags & 1) != 0) {
        col += toLin(texture(uNight, vUv).rgb) * smoothstep(0.12, -0.18, ndlG) * 2.2;
    }
    if ((uFlags & 8) != 0) {
        float s = texture(uSpec, vUv).r;
        vec3 Hh = normalize(L + V);
        col += vec3(1.0, 0.95, 0.85) * pow(max(dot(N, Hh), 0.0), 60.0) * s * 0.9 * term * shadow;
    }
    if ((uFlags & 16) != 0) {
        float fres = pow(1.0 - max(dot(Ng, V), 0.0), 3.0);
        float lit = smoothstep(-0.35, 0.55, ndlG);
        vec3 sunset = mix(vec3(1.0, 0.45, 0.15), uAtmo, smoothstep(0.0, 0.35, ndlG));
        col += sunset * fres * lit * 1.3;
        col = mix(col, uAtmo * lit, 0.08 * lit);
    }
    col = vec3(1.0) - exp(-col * uExposure);
    frag = vec4(sqrt(col), 1.0);
}
"""

    // ------------------------------------------------------------------ atmosphere shell (back faces, additive)
    val ATMO_FS = H + """
in vec3 vWorld;
in vec3 vObj;
in vec2 vUv;
uniform vec3 uSunDir;
uniform vec3 uSunPos;
uniform int uFlags;
uniform vec3 uCam;
uniform vec3 uCenter;
uniform vec3 uAtmo;
uniform float uShellR;
uniform float uIntensity;
out vec4 frag;
void main() {
    vec3 N = normalize(vWorld - uCenter);
    vec3 V = normalize(uCam - vWorld);
    vec3 L = (uFlags & 64) != 0 ? normalize(uSunPos - uCenter) : normalize(uSunDir);
    float thr = sqrt(1.0 - 1.0 / (uShellR * uShellR));
    float vdn = abs(dot(N, V));
    float a = pow(clamp(vdn / thr, 0.0, 1.0), 2.2);
    a *= smoothstep(1.35, 0.85, vdn / thr);
    float ndl = dot(N, L);
    float lit = smoothstep(-0.45, 0.4, ndl);
    vec3 c = mix(vec3(1.0, 0.42, 0.12), uAtmo, smoothstep(-0.05, 0.4, ndl));
    float fwd = pow(max(dot(-V, L), 0.0), 8.0) * 0.8;
    frag = vec4(c * a * (lit + fwd) * uIntensity, 1.0);
}
"""

    // ------------------------------------------------------------------ sun surface
    val SUN_FS = H + """
in vec3 vWorld;
in vec3 vObj;
in vec2 vUv;
uniform sampler2D uDay;
uniform vec3 uCam;
uniform vec3 uCenter;
uniform float uTime;
out vec4 frag;
void main() {
    vec3 N = normalize(vWorld - uCenter);
    vec3 V = normalize(uCam - vWorld);
    vec2 uv = vUv + 0.0035 * vec2(sin(vUv.y * 60.0 + uTime * 0.7), cos(vUv.x * 80.0 + uTime * 0.5));
    vec3 a = texture(uDay, uv).rgb;
    vec3 b = texture(uDay, uv * 1.7 + vec2(uTime * 0.002, 0.0)).rgb;
    vec3 c = mix(a, b, 0.35);
    float mu = max(dot(N, V), 0.0);
    float limb = 0.35 + 0.65 * pow(mu, 0.55);
    vec3 col = c * c * vec3(2.6, 1.9, 1.2) * limb + vec3(1.0, 0.75, 0.35) * 0.35 * limb;
    col = vec3(1.0) - exp(-col * 1.6);
    frag = vec4(sqrt(col), 1.0);
}
"""

    // ------------------------------------------------------------------ billboards (corona, glare, markers)
    val BILLBOARD_VS = H + """
layout(location=0) in vec2 aCorner;
uniform mat4 uView;
uniform mat4 uProj;
uniform vec3 uCenter;
uniform float uSize;
out vec2 vC;
void main() {
    vC = aCorner;
    vec4 c = uView * vec4(uCenter, 1.0);
    c.xy += aCorner * uSize;
    gl_Position = uProj * c;
}
"""
    /** uMode: 0 soft glow, 1 sun corona with rays, 2 location marker ring (pulsing), 3 lens star (4-point). */
    val BILLBOARD_FS = H + """
in vec2 vC;
uniform vec4 uColor;
uniform float uTime;
uniform int uMode;
out vec4 frag;
void main() {
    float d = length(vC);
    if (d > 1.0) discard;
    float a;
    if (uMode == 1) {
        float ang = atan(vC.y, vC.x);
        float rays = 0.55 + 0.25 * sin(ang * 14.0 + uTime * 0.3) + 0.2 * sin(ang * 37.0 - uTime * 0.2);
        a = pow(1.0 - d, 2.4) * 1.1 + pow(1.0 - d, 6.0) * 2.0;
        a *= mix(1.0, rays, smoothstep(0.15, 0.6, d));
    } else if (uMode == 2) {
        float p = fract(uTime * 0.6);
        float ring = smoothstep(0.08, 0.0, abs(d - p)) * (1.0 - p);
        float core = smoothstep(0.24, 0.16, d) + 0.5 * smoothstep(0.42, 0.2, d);
        a = ring + core;
    } else if (uMode == 3) {
        float cross1 = exp(-abs(vC.x) * 40.0) + exp(-abs(vC.y) * 40.0);
        a = exp(-d * d * 18.0) + cross1 * pow(1.0 - d, 3.0) * 0.6;
    } else {
        a = pow(1.0 - d, 3.0);
    }
    frag = vec4(uColor.rgb * a * uColor.a, a * uColor.a);
}
"""

    // ------------------------------------------------------------------ Saturn rings
    val RING_VS = H + """
layout(location=0) in vec3 aPos;
layout(location=1) in vec2 aUv;
uniform mat4 uMvp;
uniform mat4 uModel;
out vec3 vWorld;
out vec2 vUv;
void main() { vWorld = (uModel * vec4(aPos, 1.0)).xyz; vUv = aUv; gl_Position = uMvp * vec4(aPos, 1.0); }
"""
    val RING_FS = H + """
in vec3 vWorld;
in vec2 vUv;
uniform sampler2D uRing;
uniform vec3 uSunPos;
uniform vec3 uCenter;
uniform float uRadius;
uniform vec3 uCam;
uniform vec3 uRingN;
uniform float uExposure;
out vec4 frag;
void main() {
    vec4 t = texture(uRing, vec2(vUv.x, 0.5));
    vec3 L = normalize(uSunPos - vWorld);
    vec3 oc = vWorld - uCenter;
    float b = dot(oc, L);
    float c = dot(oc, oc) - uRadius * uRadius;
    float h = b * b - c;
    float sh = (h > 0.0 && -b - sqrt(h) > 0.0) ? 0.08 : 1.0;
    vec3 V = normalize(uCam - vWorld);
    float lit = 0.35 + 0.65 * abs(dot(uRingN, L));
    float back = (dot(uRingN, L) * dot(uRingN, V) < 0.0) ? 0.55 : 1.0;
    float fwd = 1.0 + 1.5 * pow(max(dot(-V, L), 0.0), 12.0);
    vec3 col = t.rgb * t.rgb * lit * sh * back * fwd;
    col = vec3(1.0) - exp(-col * uExposure * 1.4);
    frag = vec4(sqrt(col) * t.a, t.a);
}
"""

    // ------------------------------------------------------------------ sky sphere (Milky Way) & dome
    val SKY_VS = H + """
layout(location=0) in vec3 aPos;
layout(location=1) in vec2 aUv;
uniform mat4 uViewRot;
uniform mat4 uProj;
uniform mat3 uSkyRot;
out vec2 vUv;
out vec3 vDir;
void main() {
    vUv = aUv;
    vDir = uSkyRot * aPos;
    vec4 p = uProj * uViewRot * vec4(vDir, 1.0);
    gl_Position = p.xyww;
}
"""
    val SKY_FS = H + """
in vec2 vUv;
in vec3 vDir;
uniform sampler2D uDay;
uniform float uBright;
out vec4 frag;
void main() {
    vec3 c = texture(uDay, vUv).rgb;
    c = c * c * uBright;
    frag = vec4(c, 1.0);
}
"""
    /** Planetarium dome: sky colour by sun altitude above the horizon, opaque ground below. vDir is local ENU (z up). */
    val DOME_FS = H + """
in vec2 vUv;
in vec3 vDir;
uniform float uSunAlt;
uniform vec3 uSunDirL;
uniform int uGround;
out vec4 frag;
void main() {
    vec3 d = normalize(vDir);
    float day = smoothstep(-0.30, 0.15, uSunAlt);
    float twi = smoothstep(-0.35, -0.05, uSunAlt) * (1.0 - smoothstep(0.0, 0.25, uSunAlt));
    float sunAz = max(dot(normalize(d.xy + 1e-5), normalize(uSunDirL.xy + 1e-5)), 0.0);
    if (uGround == 1) {
        if (d.z > 0.0) discard;
        float g = smoothstep(-0.25, 0.0, d.z);
        vec3 ground = mix(vec3(0.010, 0.012, 0.020), vec3(0.05, 0.06, 0.08) * (0.25 + day), g);
        ground += vec3(0.9, 0.45, 0.2) * twi * pow(sunAz, 6.0) * g * 0.25;
        frag = vec4(ground, 1.0);
        return;
    }
    float alt = max(d.z, 0.0);
    vec3 zenith = mix(vec3(0.0, 0.0, 0.008), vec3(0.10, 0.28, 0.62), day);
    vec3 horizon = mix(vec3(0.015, 0.02, 0.05), vec3(0.55, 0.72, 0.92), day);
    vec3 c = mix(horizon, zenith, pow(alt, 0.45));
    c += vec3(1.0, 0.45, 0.15) * twi * pow(sunAz, 4.0) * (1.0 - alt) * 0.9;
    float sd = max(dot(d, normalize(uSunDirL)), 0.0);
    c += vec3(1.0, 0.85, 0.6) * pow(sd, 64.0) * smoothstep(-0.1, 0.05, uSunAlt);
    frag = vec4(c, 1.0);
}
"""

    // ------------------------------------------------------------------ lines & points
    val LINE_VS = H + """
layout(location=0) in vec3 aPos;
layout(location=1) in vec4 aColor;
uniform mat4 uMvp;
out vec4 vColor;
void main() { vColor = aColor; gl_Position = uMvp * vec4(aPos, 1.0); }
"""
    val LINE_FS = H + """
in vec4 vColor;
uniform float uAlpha;
out vec4 frag;
void main() { frag = vec4(vColor.rgb * vColor.a * uAlpha, vColor.a * uAlpha); }
"""
    val STAR_VS = H + """
layout(location=0) in vec3 aPos;
layout(location=1) in vec4 aColor;
uniform mat4 uMvp;
uniform float uPointScale;
uniform float uTime;
out vec4 vColor;
out float vSize;
void main() {
    vec4 p = uMvp * vec4(aPos, 1.0);
    gl_Position = p.xyww;
    float tw = 0.9 + 0.1 * sin(uTime * 3.0 + aPos.x * 91.0 + aPos.y * 57.0);
    vSize = max(aColor.a * uPointScale, 2.0);
    gl_PointSize = vSize;
    vColor = vec4(aColor.rgb, tw);
}
"""
    val STAR_FS = H + """
in vec4 vColor;
in float vSize;
uniform float uFade;
out vec4 frag;
// v13.1.2: a crisp anti-aliased ~1.4 px core for every star (sharp points) plus a soft glow whose radius follows the point size,
// i.e. the star's flux (magnitude-scaled); the twinkle only modulates brightness, never the size (no shimmering edges)
void main() {
    vec2 c = gl_PointCoord * 2.0 - 1.0;
    float r = length(c) * vSize * 0.5;
    if (r > vSize * 0.5) discard;
    float core = clamp(1.4 - r, 0.0, 1.0);
    float g = exp(-pow(r / max(vSize * 0.2, 0.8), 2.0)) * 0.6;
    float a = max(core, g) * uFade * vColor.a;
    frag = vec4(vColor.rgb * a, a);
}
"""

    // ------------------------------------------------------------------ post processing (bloom)
    val FULLSCREEN_VS = H + """
out vec2 vUv;
void main() {
    vec2 p = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
    vUv = p;
    gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
}
"""
    val BRIGHT_FS = H + """
in vec2 vUv;
uniform sampler2D uTex;
uniform float uThreshold;
out vec4 frag;
void main() {
    vec3 c = texture(uTex, vUv).rgb;
    float l = max(c.r, max(c.g, c.b));
    float k = smoothstep(uThreshold, uThreshold + 0.25, l);
    frag = vec4(c * k, 1.0);
}
"""
    val BLUR_FS = H + """
in vec2 vUv;
uniform sampler2D uTex;
uniform vec2 uDir;
out vec4 frag;
void main() {
    vec3 s = texture(uTex, vUv).rgb * 0.227027;
    s += texture(uTex, vUv + uDir * 1.3846).rgb * 0.316216;
    s += texture(uTex, vUv - uDir * 1.3846).rgb * 0.316216;
    s += texture(uTex, vUv + uDir * 3.2308).rgb * 0.070270;
    s += texture(uTex, vUv - uDir * 3.2308).rgb * 0.070270;
    frag = vec4(s, 1.0);
}
"""
    val COMPOSITE_FS = H + """
in vec2 vUv;
uniform sampler2D uTex;
uniform sampler2D uBloom;
uniform float uBloomStrength;
uniform float uVignette;
out vec4 frag;
void main() {
    vec3 c = texture(uTex, vUv).rgb + texture(uBloom, vUv).rgb * uBloomStrength;
    vec2 q = vUv - 0.5;
    c *= 1.0 - uVignette * dot(q, q) * 1.6;
    frag = vec4(c, 1.0);
}
"""

    /** All (name, stage, source) triples — used by the shader validator. */
    val all: List<Triple<String, String, String>> get() = listOf(
        Triple("planet.vert", "vertex", PLANET_VS), Triple("planet.frag", "fragment", PLANET_FS), Triple("atmo.frag", "fragment", ATMO_FS),
        Triple("sun.frag", "fragment", SUN_FS), Triple("billboard.vert", "vertex", BILLBOARD_VS), Triple("billboard.frag", "fragment", BILLBOARD_FS),
        Triple("ring.vert", "vertex", RING_VS), Triple("ring.frag", "fragment", RING_FS), Triple("sky.vert", "vertex", SKY_VS), Triple("sky.frag", "fragment", SKY_FS),
        Triple("dome.frag", "fragment", DOME_FS), Triple("line.vert", "vertex", LINE_VS), Triple("line.frag", "fragment", LINE_FS),
        Triple("star.vert", "vertex", STAR_VS), Triple("star.frag", "fragment", STAR_FS), Triple("fullscreen.vert", "vertex", FULLSCREEN_VS),
        Triple("bright.frag", "fragment", BRIGHT_FS), Triple("blur.frag", "fragment", BLUR_FS), Triple("composite.frag", "fragment", COMPOSITE_FS))
}
