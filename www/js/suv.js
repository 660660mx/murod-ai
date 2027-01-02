/* 2.8: bosh sahifa katakchalari tiniq suv ostida. Bitta WebGL kanvas: suv mayin qimirlaydi, belgi va bayroq sinib koʻrinadi, bosilgan joydan soʻnuvchi toʻlqin tarqaladi, katakchalar orasida rang-barang chiziq oqadi.
   WebGL boʻlmasa yoki animatsiya oʻchirilgan boʻlsa — oddiy rangli katakchalar qoladi. */
(function () {
'use strict';
const V = document.querySelector('#view'), S = STORE, MAXR = 6; if (!V) return;
let cv = null, gl = null, pr, U = {}, T = [], R = [], raf = 0, last = 0, bad = false, W = 0, H = 0, K = 1, slow = 0, t0 = performance.now(), dirty = true, full = true, band = [0, 0]; const TX = new Map();
const VS = 'attribute vec2 a;uniform vec2 R;uniform vec4 B;varying vec2 p;void main(){p=B.xy+a*B.zw;gl_Position=vec4(p.x/R.x*2.-1.,1.-p.y/R.y*2.,0.,1.);}';
const FS = `precision highp float;varying vec2 p;uniform vec2 R;uniform vec4 B,C;uniform float t,f,wd;uniform vec3 g1,g2,gb;uniform sampler2D I;uniform vec4 q[${MAXR}];
vec2 toq(vec2 s){vec2 n=vec2(0.);
 n+=vec2(.83,.55)*cos(dot(s,vec2(.83,.55))*.062+t*1.15)*.55;n+=vec2(-.42,.91)*cos(dot(s,vec2(-.42,.91))*.085-t*1.5+1.7)*.42;
 n+=vec2(.96,-.28)*cos(dot(s,vec2(.96,-.28))*.041+t*.8+sin(s.y*.03+t*.5))*.5;n+=vec2(.12,-.99)*cos(dot(s,vec2(.12,-.99))*.14+t*2.1+sin(s.x*.05))*.2;return n;}
vec2 halqa(vec2 s,out float cr){vec2 n=vec2(0.);cr=0.;for(int i=0;i<${MAXR};i++){vec4 r=q[i];if(r.w<=0.)continue;vec2 d=s-r.xy;float l=length(d)+.01,x=l-r.z*230.,e=exp(-x*x/1900.)*exp(-r.z*1.25)*r.w*smoothstep(0.,.06,r.z);float w=sin(x*.155);n+=d/l*w*e;cr+=w*e;}return n;}
float kaus(vec2 s){vec2 u=mod(s*.047,6.2831)-250.,i=u;float c=1.;for(int n=0;n<4;n++){float k=t*.55*(1.-(3.5/float(n+1)));i=u+vec2(cos(k-i.x)+sin(k+i.y),sin(k-i.y)+cos(k+i.x));c+=1./length(vec2(u.x/(sin(i.x+k)/.005),u.y/(cos(i.y+k)/.005)));}c/=4.;c=1.17-pow(c,1.4);return pow(abs(c),7.);}
vec4 bel(vec2 s){vec2 u=(s-C.xy)/C.zw;if(u.x<0.||u.y<0.||u.x>1.||u.y>1.)return vec4(0.);return texture2D(I,u);}
void main(){float cr;vec2 n0=toq(p),hq=halqa(p,cr),n=n0+hq*5.2;vec2 s=p+n0*2.1+hq*6.;vec2 u=(s-B.xy)/B.zw;
 float y=clamp(u.y,0.,1.);vec3 ost=mix(mix(gb,g2,.62),gb*1.25+g2*.1,smoothstep(0.,1.,y));ost+=g1*.16*exp(-pow((u.x-.5)*2.,2.)-y*4.);vec3 c=ost;
 if(f>.5){float X=u.x,a=.35+X*.65,ph=X*7.5-t*3.1,w=sin(ph)*.045*a;vec3 b=texture2D(I,vec2(clamp(X,.002,.998),clamp(.04+(u.y+w)*.92,.002,.998))).rgb;c=b*(.82+cos(ph)*.24*a);c=mix(c,c*vec3(.55,.72,.8),.28*smoothstep(.55,1.,y));}
 else{float k=bel(s-vec2(2.,7.)).a*.5+bel(s-vec2(5.,9.)).a*.25+bel(s-vec2(-1.,10.)).a*.25;c*=1.-.42*k;}
 float ka=min(kaus(p+n*3.),1.3);c+=mix(g1,vec3(1.),.55)*ka*(f>.5?.28:.36);
 if(f<.5){vec4 b=bel(s);vec3 bc=b.a>.004?b.rgb/max(b.a,.004):b.rgb;bc*=1.+ka*.22;c=mix(c,bc,b.a);}
 vec3 N=normalize(vec3(-n*.34,1.));float sp=pow(max(dot(N,normalize(vec3(-.38,-.55,.95))),0.),90.);c+=vec3(1.,.99,.94)*sp*.34;c+=vec3(.75,.95,1.)*max(cr,0.)*.5;c*=1.+max(min(cr,0.),-1.)*.38;
 c=mix(c,c*.5,smoothstep(.56,.98,(p.y-B.y)/B.w)*(wd>.5?.25:f>.5?.35:.62));
 vec2 e=min(p-B.xy,B.xy+B.zw-p);float d=min(e.x,e.y),o=(p.x+p.y*1.3)*.0052-t*.16;vec3 rb=.55+.45*cos(6.2831*(o+vec3(0.,.33,.67)));float yu=.62+.38*sin((p.x-p.y)*.021+t*2.2);c=mix(c,rb*1.12*yu+.12,(1.-smoothstep(.7,1.5,d))*.95);c+=rb*exp(-d*.55)*.16;
 gl_FragColor=vec4(c,1.);}`;
const hex = s => { const m = /^#(..)(..)(..)$/.exec(s.trim()); return m ? m.slice(1).map(x => parseInt(x, 16) / 255) : [.1, .3, .28]; };
const anim = () => S.set.anim !== false && !matchMedia('(prefers-reduced-motion:reduce)').matches;
/* Oʻzbekiston bayrogʻi: 500:250, oq ichida qizil hoshiyalar, yarim oy va 12 yulduz */
function bayroq() { const h = 256, c = document.createElement('canvas'); c.width = c.height = h; const g = c.getContext('2d'); g.fillStyle = '#0099b5'; g.fillRect(0, 0, h, h * .32); g.fillStyle = '#ce1126'; g.fillRect(0, h * .32, h, h * .36); g.fillStyle = '#fff'; g.fillRect(0, h * .345, h, h * .31); g.fillStyle = '#1eb53a'; g.fillRect(0, h * .68, h, h * .32);
  g.fillStyle = '#fff'; g.beginPath(); g.arc(46, 42, 27, 0, 7); g.fill(); g.fillStyle = '#0099b5'; g.beginPath(); g.arc(56, 42, 27, 0, 7); g.fill(); g.fillStyle = '#fff'; const st = (x, y) => { g.beginPath(); for (let i = 0; i < 10; i++) { const r = i % 2 ? 3.4 : 8.2, a = -Math.PI / 2 + i * Math.PI / 5; g.lineTo(x + Math.cos(a) * r, y + Math.sin(a) * r); } g.fill(); }; [[2, 3, 4], [1, 2, 3, 4], [0, 1, 2, 3, 4]].forEach((L, r) => L.forEach(i => st(104 + i * 25, 18 + r * 24))); return c; }
function tex(src) { const x = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, x); gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, true); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, src); for (const [a, b] of [[gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, a, b); return x; }
/* belgilar jonli qoladi: ImageDecoder bilan kadrma-kadr (Android WebView 94+), boʻlmasa birinchi kadr */
const bosh = () => { const c = document.createElement('canvas'); c.width = c.height = 2; return c; };
function belgi(k, im) {
  let o = TX.get(k); if (o) return o; o = { x: tex(bosh()), i: 0, n: 1, at: 0 }; TX.set(k, o);
  const qoy = s => { if (!gl) return; gl.bindTexture(gl.TEXTURE_2D, o.x); gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, true); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, s); full = true; };
  (async () => { const q = new Image(); q.src = im.src; await q.decode(); qoy(q); o.ok = 1; yor(); if (!self.ImageDecoder || /_0\.webp/.test(im.src)) return; const r = await fetch(im.src), d = new ImageDecoder({ data: await r.arrayBuffer(), type: 'image/webp' }); await d.tracks.ready; o.n = d.tracks.selectedTrack.frameCount; o.d = d; o.qoy = qoy; })().catch(() => { });
  return o;
}
function kadr(o, now) { if (!o.d || o.n < 2 || o.b || now < o.at) return; o.b = 1; o.d.decode({ frameIndex: o.i }).then(({ image: f }) => { const ms = (f.duration || 60000) / 1000; try { o.qoy(f); } finally { f.close(); } o.at = performance.now() + Math.max(50, ms); o.i = (o.i + 1) % o.n; o.b = 0; }).catch(() => { o.d = null; }); }
function yarat() {
  cv = document.createElement('canvas'); cv.id = 'suv'; cv.setAttribute('aria-hidden', 'true'); gl = cv.getContext('webgl', { alpha: true, antialias: false, depth: false, preserveDrawingBuffer: true, powerPreference: 'low-power' }); if (!gl) { bad = true; cv = null; return false; }
  const sh = (k, s) => { const x = gl.createShader(k); gl.shaderSource(x, s); gl.compileShader(x); if (!gl.getShaderParameter(x, gl.COMPILE_STATUS)) throw Error(gl.getShaderInfoLog(x)); return x; };
  try { pr = gl.createProgram(); gl.attachShader(pr, sh(gl.VERTEX_SHADER, VS)); gl.attachShader(pr, sh(gl.FRAGMENT_SHADER, FS)); gl.linkProgram(pr); if (!gl.getProgramParameter(pr, gl.LINK_STATUS)) throw Error(gl.getProgramInfoLog(pr)); } catch (e) { console.warn('suv', e?.message); bad = true; gl = null; cv = null; return false; }
  gl.useProgram(pr); gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer()); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([0, 0, 1, 0, 0, 1, 1, 1]), gl.STATIC_DRAW); gl.enableVertexAttribArray(0); gl.bindAttribLocation(pr, 0, 'a'); gl.linkProgram(pr); gl.useProgram(pr); gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0); U = {}; for (const k of ['R', 'B', 'C', 't', 'f', 'wd', 'g1', 'g2', 'gb', 'I', 'q']) U[k] = gl.getUniformLocation(pr, k); TX.clear();
  cv.addEventListener('webglcontextlost', e => { e.preventDefault(); V.classList.remove('suvli'); gl = null; cv?.remove(); cv = null; TX.clear(); setTimeout(() => { dirty = true; yor(); }, 1500); }); return true;
}
/* katakchalar joyini oʻlchash */
function olch() {
  dirty = false; const L = [...V.querySelectorAll('.gl,.qkx')].filter(e => e.offsetWidth); if (!L.length || APP.page !== 'home' || bad || S.set.anim === false && !gl && !WebGLRenderingContext) { T = []; V.classList.remove('suvli'); cv?.remove(); return; }
  if (!gl && !yarat()) return; if (cv.parentNode !== V) V.prepend(cv); V.classList.add('suvli'); const v0 = V.getBoundingClientRect(), sy = V.scrollTop, O = L.map(e => [e, e.getBoundingClientRect()]), top = Math.min(...O.map(o => o[1].top)) - v0.top + sy, bot = Math.max(...O.map(o => o[1].bottom)) - v0.top + sy; W = V.clientWidth; H = Math.ceil(bot - top); const mx = gl.getParameter(gl.MAX_TEXTURE_SIZE), k = Math.min(K === 1 ? Math.min(2, devicePixelRatio || 1) : K, mx / H, mx / W);
  cv.style.cssText = `top:${top}px;width:${W}px;height:${H}px`; const w = Math.round(W * k), h = Math.round(H * k); if (cv.width !== w || cv.height !== h) { cv.width = w; cv.height = h; } T = O.map(([e, r]) => { const s = getComputedStyle(e), im = e.querySelector('.i3'), ir = !e.matches('.qkx') && im?.getBoundingClientRect(); return { e, x: r.left - v0.left, y: r.top - v0.top + sy - top, w: r.width, h: r.height, g: ['--g1', '--g2', '--gb'].map(q => hex(s.getPropertyValue(q))), ic: ir ? [ir.left - v0.left, ir.top - v0.top + sy - top, ir.width, ir.height] : [0, 0, 1, 1], k: e.matches('.g-kampS') ? 'bayroq' : ir ? im.getAttribute('src') : '', im, wd: r.width > W * .8 ? 1 : 0 }; }); V._suvTop = top; full = true;
}
const korinadi = () => T.length && cv?.isConnected && !document.hidden && APP.page === 'home' && !TABLE.open && !document.querySelector('#bc:not(.min),#call:not(.min):not([hidden])') && document.querySelector('#dlg')?.hidden !== false;
function chiz(now) {
  raf = 0; if (dirty) olch(); if (!gl || !korinadi()) return; const A = anim(); if (A) raf = requestAnimationFrame(chiz); for (const r of R) r.a = (now - r.t) / 1000; R = R.filter(r => r.a < 2.6); const tez = R.length || now - (V._tgt || 0) < 300; if (!full && now - last < (tez ? 15 : 32)) return; const dt = now - last; last = now;
  /* sekin telefonda oʻlcham oʻzi kichrayadi */
  if (A && dt > 75 && dt < 400) { if (++slow > 24) { slow = 0; const c = cv.width / W; if (c > .8) { K = Math.max(.75, c * .72); dirty = true; } } } else if (slow) slow--;
  const k = cv.height / H, y0 = V.scrollTop - V._suvTop - 40, y1 = y0 + V.clientHeight + 80; gl.viewport(0, 0, cv.width, cv.height); gl.uniform2f(U.R, W, H); gl.uniform1f(U.t, A ? (now - t0) / 1000 % 3600 : 3.2); const q = new Float32Array(MAXR * 4); R.slice(-MAXR).forEach((r, i) => q.set([r.x, r.y, Math.max(0, r.a || 0), r.s], i * 4)); gl.uniform4fv(U.q, q); gl.uniform1i(U.I, 0);
  for (const o of T) { if (!full && (o.y > y1 || o.y + o.h < y0)) continue; let x = null; if (o.k === 'bayroq') { x = TX.get(o.k) || { x: tex(bayroq()) }; TX.set(o.k, x); } else { x = o.k ? belgi(o.k, o.im) : TX.get('') || { x: tex(bosh()) }; if (!o.k) TX.set('', x); if (A && o.k) kadr(x, now); } gl.bindTexture(gl.TEXTURE_2D, x.x); gl.uniform4f(U.B, o.x, o.y, o.w, o.h); gl.uniform4f(U.C, ...o.ic); gl.uniform1f(U.f, o.k === 'bayroq' ? 1 : 0); gl.uniform1f(U.wd, o.wd); gl.uniform3fv(U.g1, o.g[0]); gl.uniform3fv(U.g2, o.g[1]); gl.uniform3fv(U.gb, o.g[2]); gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4); } void k; full = false;
}
const yor = () => { if (!raf) raf = requestAnimationFrame(chiz); };
const tolqin = (x, y, s = 1) => { if (!T.length || !anim()) return; const v = V.getBoundingClientRect(); R.push({ x: x - v.left, y: y - v.top + V.scrollTop - V._suvTop, t: performance.now(), s }); if (R.length > MAXR) R.shift(); yor(); };
let sx = 0, sy = 0; V.addEventListener('pointerdown', e => { V._tgt = performance.now(); sx = e.clientX; sy = e.clientY; tolqin(sx, sy); }, { passive: true }); V.addEventListener('pointermove', e => { if (Math.hypot(e.clientX - sx, e.clientY - sy) > 42) { sx = e.clientX; sy = e.clientY; tolqin(sx, sy, .4); } }, { passive: true });
/* bosilganda toʻlqin koʻrinib ulgursin: sahifa 0,17 soniyadan keyin ochiladi */
let otk = null; document.addEventListener('click', e => { const b = e.target.closest?.('#view.suvli .gl,#view.suvli .qk2'); if (!b || !e.isTrusted || !anim()) return; e.preventDefault(); e.stopImmediatePropagation(); if (otk) return; const n = e.target.isConnected ? e.target : b; otk = setTimeout(() => { otk = null; if (n.isConnected) n.click(); else if (b.isConnected) b.click(); }, 170); }, true);
const yang = () => { dirty = true; yor(); }; new MutationObserver(L => { if (L.some(m => [...m.addedNodes, ...m.removedNodes].some(n => n !== cv))) yang(); }).observe(V, { childList: true, subtree: true }); new ResizeObserver(yang).observe(V); document.fonts?.ready.then(yang); document.addEventListener('visibilitychange', yor); V.addEventListener('load', yang, true); setInterval(() => { if (!raf) yor(); }, 700);
self.SUV = { tolqin, yang, get n() { return T.length; }, get cv() { return cv; }, get r() { return R.length; } }; yang();
})();
