package uz.m1.core

/**
 * AIRTE X: kamera orqali haqiqiy dunyoni boshqacha ko'rish. Har uslub kamera tasvirining har pikseliga
 * GPU'da qo'llanadi: rasm hech qayerga yuborilmaydi va saqlanmaydi.
 * Bitta uslub matni ikki tilda ishlaydi: GLSL (ARCore foni) va AGSL (Android 13+ dagi oddiy kamera foni).
 */
object Reality {
    class Style(val name: String, val about: String, val moving: Boolean = false, /** Android 13 dan eski telefonlar uchun rang matritsasi (4×5) yoki null. */ val matrix: FloatArray? = null)

    val styles = listOf(
        Style("Tabiiy", "Kamera qanday ko‘rsa, shunday"),
        Style("Multfilm", "Tekis ranglar va qora chiziqlar"),
        Style("Neon", "Qorong‘ida porlayotgan qirralar"),
        Style("Tungi ko‘rish", "Yashil, yorqinlashtirilgan tasvir", moving = true, matrix = floatArrayOf(.3f, .9f, .2f, 0f, 0f, .6f, 1.8f, .4f, 0f, 10f, .1f, .4f, .1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)),
        Style("Issiqlik", "Yorug‘lik bo‘yicha issiqlik xaritasi ranglari"),
        Style("Eskiz", "Qalamda chizilgandek"),
        Style("Piksel", "Eski o‘yinlardek katakchalar"),
        Style("Kino", "Ko‘kish soyalar, iliq yorug‘lik", matrix = floatArrayOf(1.1f, .1f, -.1f, 0f, 8f, 0f, 1f, 0f, 0f, 0f, -.1f, .1f, 1.05f, 0f, 6f, 0f, 0f, 0f, 1f, 0f)),
        Style("Suv osti", "Chayqaluvchi moviy dunyo", moving = true, matrix = floatArrayOf(.35f, 0f, 0f, 0f, 0f, 0f, .8f, 0f, 0f, 12f, 0f, 0f, 1f, 0f, 30f, 0f, 0f, 0f, 1f, 0f)),
        Style("Retro", "Sepiya va qorayib boruvchi chetlar", matrix = floatArrayOf(.393f, .769f, .189f, 0f, 0f, .349f, .686f, .168f, 0f, 0f, .272f, .534f, .131f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)),
    )

    /** Ikkala tilga umumiy qism. [S] (P, o) — piksel siljishidagi rang, [Q] — katakchalangan rang. */
    private const val BODY = """
vec3 lookStyle(int s, vec2 P, vec2 UV, float T) {
  vec3 c = S(P, vec2(0.0));
  float l = dot(c, vec3(0.299, 0.587, 0.114));
  if (s == 0) return c;
  float e = 0.0;
  if (s == 1 || s == 2 || s == 5) {
    vec3 a = S(P, vec2(-1.5, 0.0)); vec3 b = S(P, vec2(1.5, 0.0)); vec3 d = S(P, vec2(0.0, -1.5)); vec3 f = S(P, vec2(0.0, 1.5));
    e = length(a - b) + length(d - f);
  }
  if (s == 1) { vec3 q = floor(c * 5.0) / 5.0 + 0.1; float g = dot(q, vec3(0.333)); q = clamp(g + (q - g) * 1.35, 0.0, 1.0); return q * (1.0 - smoothstep(0.22, 0.45, e)); }
  if (s == 2) { vec3 g = vec3(0.1, 0.9, 1.0) * smoothstep(0.10, 0.35, e) + vec3(1.0, 0.2, 0.8) * smoothstep(0.35, 0.75, e); return c * 0.10 + g * 1.4; }
  if (s == 3) { float n = fract(sin(dot(P + T * 60.0, vec2(12.9898, 78.233))) * 43758.5453); float v = smoothstep(0.05, 0.95, pow(l, 0.75)) * 1.25 + (n - 0.5) * 0.14; float r = length(UV - 0.5); return vec3(0.12, 1.0, 0.22) * v * (1.0 - 1.6 * r * r); }
  if (s == 4) { float h = clamp(l * 1.15, 0.0, 1.0); vec3 k = mix(vec3(0.05, 0.0, 0.25), vec3(0.6, 0.0, 0.6), smoothstep(0.0, 0.3, h)); k = mix(k, vec3(1.0, 0.15, 0.0), smoothstep(0.3, 0.6, h)); k = mix(k, vec3(1.0, 0.85, 0.1), smoothstep(0.6, 0.85, h)); return mix(k, vec3(1.0), smoothstep(0.88, 1.0, h)); }
  if (s == 5) { float k = 1.0 - smoothstep(0.05, 0.32, e); return vec3(0.97, 0.95, 0.90) * k * (0.85 + 0.15 * l); }
  if (s == 6) { vec3 q = Q(P, 10.0); return floor(q * 6.0 + 0.5) / 6.0; }
  if (s == 7) { vec3 t = mix(vec3(0.0, 0.32, 0.38), vec3(1.0, 0.62, 0.28), smoothstep(0.15, 0.85, l)); return mix(c, t * (l * 1.3 + 0.2), 0.55); }
  if (s == 8) { vec3 w = S(P, vec2(sin(P.y * 0.04 + T * 2.0) * 6.0, cos(P.x * 0.05 + T * 1.7) * 4.0)); return w * vec3(0.35, 0.8, 1.0) + vec3(0.0, 0.05, 0.12); }
  if (s == 9) { vec3 sp = vec3(dot(c, vec3(0.393, 0.769, 0.189)), dot(c, vec3(0.349, 0.686, 0.168)), dot(c, vec3(0.272, 0.534, 0.131))); float r = length(UV - 0.5); return sp * (1.0 - 1.4 * r * r); }
  return c;
}
"""

    /** ARCore foni uchun GLSL ES 3.0 fragment shader. */
    val GLSL = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision mediump float;
uniform samplerExternalOES uTex; uniform int uStyle; uniform vec2 uTexel; uniform float uTime;
in vec2 vUv; out vec4 outColor;
vec3 S(vec2 P, vec2 o) { return texture(uTex, vUv + o * uTexel).rgb; }
vec3 Q(vec2 P, float cell) { return texture(uTex, (floor(vUv / (uTexel * cell)) + 0.5) * uTexel * cell).rgb; }
$BODY
void main() { outColor = vec4(lookStyle(uStyle, vUv / uTexel, vUv, uTime), 1.0); }"""

    /** Android 13+ RuntimeShader (AGSL): `img` — kamera ko'rinishi. */
    val AGSL = """
uniform shader img; uniform int uStyle; uniform float2 uSize; uniform float uTime;
vec3 S(vec2 P, vec2 o) { return vec3(img.eval(P + o).rgb); }
vec3 Q(vec2 P, float cell) { return vec3(img.eval((floor(P / cell) + 0.5) * cell).rgb); }
$BODY
half4 main(float2 p) { return half4(half3(lookStyle(uStyle, p, p / uSize, uTime)), 1.0); }"""
}
