/* Ovoz egasini tanish: gapdan 256 sonli "ovoz izi" chiqaradi. Hammasi telefonning oʻzida.
   Model: WeSpeaker ResNet34-LM (Apache 2.0), int8. Kirish: 80 mel, Kaldi usulida. */
importScripts('ort.js');
ort.env.wasm.wasmPaths = new URL('./', location.href).href; ort.env.wasm.numThreads = 1;
const N = 512, W = 400, H = 160, M = 80, mel = f => 1127 * Math.log(1 + f / 700), win = Float64Array.from({ length: W }, (_, i) => .54 - .46 * Math.cos(2 * Math.PI * i / (W - 1)));
const B = (() => { const a = mel(20), d = (mel(8000) - a) / (M + 1), o = []; for (let m = 0; m < M; m++) { const l = a + m * d, c = l + d, r = c + d, w = []; for (let k = 0; k < N / 2; k++) { const x = mel(k * 16000 / N); if (x > l && x < r) w.push([k, x <= c ? (x - l) / d : (r - x) / d]); } o.push(w); } return o; })();
const C = Float64Array.from({ length: N / 2 }, (_, i) => Math.cos(2 * Math.PI * i / N)), S = Float64Array.from({ length: N / 2 }, (_, i) => Math.sin(2 * Math.PI * i / N));
function fft(re, im) { for (let i = 1, j = 0; i < N; i++) { let b = N >> 1; for (; j & b; b >>= 1) j ^= b; j ^= b; if (i < j) { [re[i], re[j]] = [re[j], re[i]]; [im[i], im[j]] = [im[j], im[i]]; } } for (let s = 2; s <= N; s <<= 1) { const h = s >> 1, q = N / s; for (let i = 0; i < N; i += s) for (let k = 0; k < h; k++) { const c = C[k * q], z = -S[k * q], a = i + k, b = a + h, x = re[b] * c - im[b] * z, y = re[b] * z + im[b] * c; re[b] = re[a] - x; im[b] = im[a] - y; re[a] += x; im[a] += y; } } }
function fbank(x) {
  const T = Math.floor((x.length - W) / H) + 1; if (T < 20) return null; const o = new Float32Array(T * M), re = new Float64Array(N), im = new Float64Array(N);
  for (let t = 0; t < T; t++) { let mu = 0; for (let i = 0; i < W; i++) mu += x[t * H + i]; mu /= W; re.fill(0); im.fill(0); for (let i = 0; i < W; i++) re[i] = (x[t * H + i] - mu) * 32768; for (let i = W - 1; i > 0; i--) re[i] -= .97 * re[i - 1]; re[0] -= .97 * re[0]; for (let i = 0; i < W; i++) re[i] *= win[i]; fft(re, im); for (let m = 0; m < M; m++) { let e = 0; for (const [k, w] of B[m]) e += w * (re[k] * re[k] + im[k] * im[k]); o[t * M + m] = Math.log(Math.max(e, 1.1920929e-7)); } }
  for (let m = 0; m < M; m++) { let s = 0; for (let t = 0; t < T; t++) s += o[t * M + m]; s /= T; for (let t = 0; t < T; t++) o[t * M + m] -= s; } return { o, T };
}
let ses; const load = () => ses ||= ort.InferenceSession.create('spk.onnx', { executionProviders: ['wasm'] });
onmessage = async e => { const { id, x } = e.data; try { const s = await load(); if (!x) return postMessage({ id, ok: 1 }); const f = fbank(x); if (!f) return postMessage({ id }); const r = await s.run({ [s.inputNames[0]]: new ort.Tensor('float32', f.o, [1, f.T, M]) }), v = r[s.outputNames[0]].data; let n = 0; for (const q of v) n += q * q; n = Math.sqrt(n) || 1; postMessage({ id, v: Float32Array.from(v, q => q / n) }); } catch (y) { postMessage({ id, err: String(y) }); } };
