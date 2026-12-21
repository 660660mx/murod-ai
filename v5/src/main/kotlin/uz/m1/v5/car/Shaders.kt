package uz.m1.v5.car

object Shaders {
    const val WORLD_VS = """#version 300 es
layout(location=0) in vec3 aPos;
layout(location=1) in vec4 aNrmMat;
layout(location=2) in vec4 aCol;
layout(location=3) in vec2 aUv;
uniform mat4 uVP;
uniform mat4 uModel;
out vec3 vPos; out vec3 vN; out vec4 vCol; out vec2 vUv; flat out int vMat;
void main() {
  vec4 w = uModel * vec4(aPos, 1.0);
  vPos = w.xyz; vN = mat3(uModel) * aNrmMat.xyz; vCol = aCol; vUv = aUv;
  vMat = int(aNrmMat.w * 127.0 + 0.5);
  gl_Position = uVP * w;
}"""

    const val WORLD_FS = """#version 300 es
precision highp float;
in vec3 vPos; in vec3 vN; in vec4 vCol; in vec2 vUv; flat in int vMat;
out vec4 o;
uniform vec3 uSun; uniform vec3 uSunCol; uniform vec3 uSkyTop; uniform vec3 uSkyHor; uniform vec3 uCam; uniform vec3 uFogCol;
uniform vec3 uBody; uniform vec3 uHeadPos; uniform vec3 uHeadDir;
uniform float uFog; uniform float uWet; uniform float uNight; uniform float uHead; uniform float uBrake; uniform float uLamps;
float h21(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
void main() {
  vec3 n = normalize(vN);
  if (!gl_FrontFacing) n = -n;
  vec3 base = vCol.rgb; vec3 emis = vec3(0.0); float spec = 0.0;
  int m = vMat;
  if (m == 1) {
    float u = vUv.x; float v = vUv.y; float lanes = vCol.a * 4.0;
    base = vec3(vCol.r, vCol.g, vCol.r * 1.05) * (0.88 + 0.22 * h21(floor(vPos.xz * 2.0)));
    float dash = step(fract(v / 9.0), 0.5);
    float paint = 0.0;
    if (lanes > 0.5) paint += (1.0 - step(0.02, abs(u))) * (lanes > 1.5 ? 1.0 : dash);
    if (lanes > 1.5) paint += (1.0 - step(0.012, abs(abs(u) - 0.5))) * dash;
    paint += 1.0 - step(0.012, abs(abs(u) - 0.93));
    base = mix(base, vec3(0.86, 0.86, 0.82), clamp(paint, 0.0, 1.0) * 0.85);
    spec = 0.12 + uWet * 0.85;
  } else if (m == 2) {
    float fl = 3.2; float u = vUv.x; float h = vUv.y;
    vec2 cell = vec2(floor(u / 3.0), floor(h / fl));
    vec2 f = vec2(fract(u / 3.0), fract(h / fl));
    float win = step(0.22, f.x) * step(f.x, 0.78) * step(0.3, f.y) * step(f.y, 0.86);
    vec3 glass = vec3(0.16, 0.2, 0.26) + 0.3 * uSkyHor * (1.0 - uNight);
    base = mix(base, glass, win * 0.85);
    float lit = step(0.58, h21(cell + floor(vPos.xz * 0.07)));
    emis += win * lit * uNight * vec3(1.0, 0.8, 0.52) * 0.85;
    spec = win * 0.35;
  } else if (m == 4) {
    emis = base * (0.2 + uLamps * 1.6);
  } else if (m == 6) {
    base *= 0.9 + 0.15 * h21(floor(vPos.xz * 1.5)); spec = uWet * 0.45;
  } else if (m == 8) {
    base = uBody; spec = 0.55;
  } else if (m == 9) {
    spec = 0.9;
  } else if (m == 13) {
    base = uBody; spec = 0.04;
  } else if (m == 11) {
    emis = vec3(1.0, 0.97, 0.86) * (0.15 + uHead * 2.2);
  } else if (m == 12) {
    emis = vec3(1.0, 0.06, 0.04) * (0.2 + uHead * 0.6 + uBrake * 1.8);
  }
  float ndl = max(dot(n, uSun), 0.0);
  vec3 amb = mix(uSkyHor * 0.5, uSkyTop * 0.85, n.y * 0.5 + 0.5);
  vec3 col = base * (amb + uSunCol * ndl);
  // Kechasi ko'cha chiroqlari: yerga yaqin issiq yorug'lik
  col += base * vec3(1.0, 0.72, 0.42) * 0.22 * uLamps * exp(-max(vPos.y, 0.0) * 0.12);
  // Faralar
  if (uHead > 0.0) {
    vec3 L = vPos - uHeadPos; float dist = length(L); vec3 Ld = L / max(dist, 0.01);
    float cone = smoothstep(0.8, 0.94, dot(Ld, uHeadDir));
    col += base * vec3(1.0, 0.95, 0.85) * cone * 90.0 / (dist * dist + 6.0) * (0.35 + 0.65 * max(dot(n, -Ld), 0.0)) * uHead;
  }
  vec3 V = normalize(uCam - vPos);
  if (spec > 0.0) {
    vec3 R = reflect(-V, n);
    float fr = pow(1.0 - max(dot(n, V), 0.0), 3.0);
    vec3 env = mix(uSkyHor, uSkyTop, clamp(R.y, 0.0, 1.0));
    col = mix(col, env, spec * (0.06 + 0.6 * fr));
    col += uSunCol * pow(max(dot(R, uSun), 0.0), 60.0) * spec;
  }
  col += emis;
  float d = length(uCam - vPos);
  float fog = 1.0 - exp(-uFog * uFog * d * d);
  o = vec4(mix(col, uFogCol, fog), 1.0);
}"""

    const val SKY_VS = """#version 300 es
layout(location=0) in vec2 aP;
out vec2 vP;
void main() { vP = aP; gl_Position = vec4(aP, 0.9999, 1.0); }"""

    const val SKY_FS = """#version 300 es
precision highp float;
in vec2 vP; out vec4 o;
uniform mat4 uInvVP; uniform vec3 uCam; uniform vec3 uSun; uniform vec3 uSunCol; uniform vec3 uSkyTop; uniform vec3 uSkyHor; uniform vec3 uFogCol;
uniform float uNight; uniform float uCloud; uniform float uTime;
float h21(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p) { vec2 i = floor(p); vec2 f = fract(p); f = f * f * (3.0 - 2.0 * f);
  return mix(mix(h21(i), h21(i + vec2(1, 0)), f.x), mix(h21(i + vec2(0, 1)), h21(i + vec2(1, 1)), f.x), f.y); }
void main() {
  vec4 p = uInvVP * vec4(vP, 1.0, 1.0);
  vec3 d = normalize(p.xyz / p.w - uCam);
  float t = clamp(d.y, 0.0, 1.0);
  vec3 col = mix(uSkyHor, uSkyTop, pow(t, 0.45));
  float s = max(dot(d, uSun), 0.0);
  col += uSunCol * (pow(s, 900.0) * 4.0 + pow(s, 12.0) * 0.18) * (1.0 - uCloud * 0.8);
  if (uNight > 0.0 && d.y > 0.0) { vec2 c = floor(d.xz / (d.y + 0.3) * 260.0); col += vec3(step(0.9975, h21(c))) * uNight * (1.0 - uCloud); }
  if (uCloud > 0.0 && d.y > 0.02) {
    vec2 q = d.xz / d.y * 1.6 + vec2(uTime * 0.004, 0.0);
    float c = noise(q) * 0.55 + noise(q * 2.3) * 0.3 + noise(q * 5.1) * 0.15;
    c = smoothstep(0.55 - uCloud * 0.35, 0.95, c);
    col = mix(col, mix(uSkyHor, vec3(0.92), 0.5 + 0.5 * (1.0 - uNight)) * (0.35 + 0.65 * (1.0 - uNight)), c * 0.9 * smoothstep(0.02, 0.2, d.y));
  }
  col = mix(uFogCol, col, smoothstep(-0.02, 0.12, d.y));
  o = vec4(col, 1.0);
}"""

    const val FX_VS = """#version 300 es
layout(location=0) in vec4 aP;
uniform mat4 uVP; uniform vec3 uCam; uniform float uTime; uniform float uSnow; uniform vec3 uWind;
out float vA;
void main() {
  float box = 36.0;
  vec3 p = aP.xyz * box;
  float fall = uSnow > 0.5 ? 1.6 : 11.0;
  p.y -= uTime * fall; p.xz += uWind.xz * uTime;
  if (uSnow > 0.5) p.x += sin(uTime * 1.3 + aP.x * 40.0) * 0.6;
  p = mod(p - uCam + box * 0.5, box) + uCam - box * 0.5;
  if (aP.w > 0.5) p += vec3(uWind.x, fall, uWind.z) * 0.045;
  vec4 c = uVP * vec4(p, 1.0);
  gl_Position = c;
  gl_PointSize = uSnow > 0.5 ? clamp(90.0 / c.w, 1.5, 7.0) : 1.0;
  vA = clamp(1.0 - length(p - uCam) / (box * 0.5), 0.0, 1.0);
}"""

    const val FX_FS = """#version 300 es
precision mediump float;
in float vA; out vec4 o;
uniform float uSnow;
void main() {
  if (uSnow > 0.5) { vec2 c = gl_PointCoord - 0.5; if (dot(c, c) > 0.25) discard; o = vec4(1.0, 1.0, 1.0, 0.85 * vA); }
  else o = vec4(0.75, 0.8, 0.88, 0.35 * vA);
}"""

    /** Ekran va ko'zgular: tekstura (xarita yoki ko'zgudagi tasvir), [uFlip] — ko'zgu uchun gorizontal aylantirish. */
    const val TEX_VS = """#version 300 es
layout(location=0) in vec3 aPos;
layout(location=1) in vec2 aUv;
uniform mat4 uMVP;
out vec2 vUv;
void main() { vUv = aUv; gl_Position = uMVP * vec4(aPos, 1.0); }"""

    const val TEX_FS = """#version 300 es
precision mediump float;
in vec2 vUv; out vec4 o;
uniform sampler2D uTex; uniform float uFlip; uniform float uBright; uniform float uFlipV; uniform vec4 uSolid;
void main() {
  if (uSolid.a > 0.5) { o = vec4(uSolid.rgb, 1.0); return; }
  vec2 uv = vec2(uFlip > 0.5 ? 1.0 - vUv.x : vUv.x, uFlipV > 0.5 ? 1.0 - vUv.y : vUv.y);
  vec3 c = texture(uTex, uv).rgb * uBright;
  // Ekran/ko'zgu cheti biroz qoraygan
  vec2 e = min(vUv, 1.0 - vUv);
  c *= smoothstep(0.0, 0.035, min(e.x, e.y)) * 0.25 + 0.75;
  o = vec4(c, 1.0);
}"""
}
