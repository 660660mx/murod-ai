// Raqibning haqiqiy tasviri stol ortida: fonsiz, haqiqiy bo'yi o'lchamida, ozgina bo'rtma hajm bilan
import * as THREE from 'three';
const clamp = (v, a, b) => (v < a ? a : v > b ? b : v), damp = (a, b, k, dt) => a + (b - a) * (1 - Math.exp(-k * dt));
export class VideoPerson {
  constructor(scene) {
    this.u = { t: { value: null }, a: { value: 0 }, tint: { value: new THREE.Color(1.0, 0.985, 0.96) } }; this.mesh = new THREE.Mesh(new THREE.PlaneGeometry(1, 1, 40, 52), new THREE.ShaderMaterial({ uniforms: this.u, transparent: true, depthWrite: false, side: THREE.DoubleSide,
      vertexShader: 'uniform sampler2D t; varying vec2 u; float q(vec2 p){ return texture2D(t,vec2(.5+clamp(p.x,.01,.99)*.5,p.y)).r; } void main(){ u=uv; float m=0.; for(int i=0;i<8;i++){ float a=float(i)*.785; m+=q(uv+vec2(cos(a),sin(a))*.045)+q(uv+vec2(cos(a),sin(a))*.02); } m/=16.; vec3 p=position; p.z+=.13*sqrt(m)*smoothstep(0.,.1,uv.y); gl_Position=projectionMatrix*modelViewMatrix*vec4(p,1.); }',
      fragmentShader: `uniform sampler2D t; uniform float a; uniform vec3 tint; varying vec2 u; void main(){ float x=clamp(u.x,.006,.994)*.5; float m=texture2D(t,vec2(.5+x,u.y)).r; float k=smoothstep(.30,.72,m)*a*smoothstep(0.,.05,u.y)*smoothstep(0.,.02,u.x)*smoothstep(1.,.98,u.x); if(k<.01) discard; vec3 c=pow(texture2D(t,vec2(x,u.y)).rgb,vec3(2.2)); c*=tint*mix(.78,1.06,smoothstep(.1,.9,u.y)); gl_FragColor=vec4(c,k);
        #include <colorspace_fragment>
      }` })); this.mesh.renderOrder = 1; this.mesh.visible = false; this.mesh.frustumCulled = false; scene.add(this.mesh); this.H = 1.15; this.x = 0; this.y = 0; this.x0 = 0; this.vis = 0;
  }
  /** src: video yoki canvas, m: odam va qo'lning rasmdagi joyi, p: raketka joyi */
  update(dt, src, m, p) {
    const on = !!(src && m); this.vis = damp(this.vis, on ? 1 : 0, 7, dt); this.u.a.value = this.vis; this.mesh.visible = this.vis > 0.02 && !!this.u.t.value; if (!on) return this.vis;
    if (this.src !== src) { this.u.t.value?.dispose(); const t = src instanceof HTMLVideoElement ? new THREE.VideoTexture(src) : new THREE.CanvasTexture(src); t.colorSpace = THREE.NoColorSpace; t.generateMipmaps = false; t.minFilter = t.magFilter = THREE.LinearFilter; this.u.t.value = t; this.src = src; this.sz = 0; } const t = this.u.t.value, z = (src.videoWidth || src.width) * 10000 + (src.videoHeight || src.height); if (this.sz && this.sz !== z) { this.src = null; return this.update(dt, src, m, p); } this.sz = z; if (!(src instanceof HTMLVideoElement)) t.needsUpdate = true;
    // rasm balandligi necha metr: kaftning haqiqiy o'lchamidan hisoblanadi, tana kaftdan ~35 sm orqada
    const want = clamp(m.h ? m.h + 0.34 : this.H, 0.85, 2.3); this.H = damp(this.H, want, 0.8, dt); let H = this.H; const free = 1 - m.top; if (0.02 + H * free < 0.66) H = 0.78 / free; const head = Math.min(0.99, 0.02 + H * free), W = H * m.asp; let top = head + m.top * H;
    if (m.hx !== null && m.hx !== undefined) { this.hx = m.hx; this.hy = m.hy; this.hT = 0; } else this.hT = (this.hT ?? 9) + dt; const has = this.hx !== undefined && this.hT < 1.5; // bir lahza ko'rinmay qolgan qo'l uchun tana sakramasin
    this.x = damp(this.x, has ? clamp(p.x - (this.hx - 0.5) * W, -1.6, 1.6) : clamp(p.x, -1.2, 1.2) * 0.8, has ? 13 : 4, dt); this.y = damp(this.y, has ? clamp(p.y - 0.10 - (top - this.hy * H), -0.3, 0.14) : 0, has ? 10 : 3, dt); top += this.y;
    this.top = damp(this.top ?? top, top, 14, dt); this.mesh.scale.set(W, H, 1); this.mesh.position.set(this.x, this.top - H / 2, -2.0); this.bodyX = this.x + (m.cx - 0.5) * W; this.waist = this.top - H + 0.13; return this.vis;
  }
}
