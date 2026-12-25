// Fonni telefonning o'zida kesadi: xonangiz raqibga hech qachon yuborilmaydi. Chiqish: chapda rangli odam, o'ngda uning niqobi.
let seg = null, last = 0, W = 0, H = 0, prev = null, small = null, sbs = null;
self.onmessage = async ({ data: m }) => {
  if (m.type === 'init') { try { const v = await import('/vendor/mediapipe/vision_bundle.mjs'), f = await v.FilesetResolver.forVisionTasks('/vendor/mediapipe/wasm', true); seg = await v.ImageSegmenter.createFromOptions(f, { baseOptions: { modelAssetPath: '/vendor/mediapipe/selfie_segmentation.tflite', delegate: m.delegate }, runningMode: 'VIDEO', outputConfidenceMasks: true, outputCategoryMask: false }); self.postMessage({ type: 'ready' }); } catch (e) { self.postMessage({ type: 'failed', error: String(e && e.message || e) }); } return; }
  if (m.type !== 'frame') return; const b = m.bitmap;
  try {
    const t0 = performance.now(); if (b.width !== W || b.height !== H) { W = b.width; H = b.height; small = new OffscreenCanvas(W, H).getContext('2d', { willReadFrequently: true }); sbs = new OffscreenCanvas(W * 2, H); prev = null; }
    last = Math.max(last + 1, Math.round(m.t)); let A = null, mw = 0, mh = 0; seg.segmentForVideo(b, last, (r) => { const q = r.confidenceMasks[0]; mw = q.width; mh = q.height; A = q.getAsFloat32Array().slice(); }); if (!A || mw !== W || mh !== H) throw new Error('niqob');
    if (prev) for (let i = 0; i < A.length; i++) A[i] = prev[i] + (A[i] - prev[i]) * 0.65; prev = A; // chetlar titramasin
    let top = -1, area = 0, hx = 0, hn = 0, cx = 0, cn = 0; for (let y = 0; y < H; y += 2) { let n = 0, sx = 0; for (let x = 0; x < W; x += 2) if (A[y * W + x] > 0.5) { n++; sx += x; } area += n; if (top < 0 && n > W * 0.02) top = y; if (top >= 0 && y < top + H * 0.2) { hx += sx; hn += n; } cx += sx; cn += n; }
    const out = { type: 'result', t: m.t, ms: 0, top: top < 0 ? 0 : top / H, head: hn ? hx / hn / W : 0.5, cx: cn ? cx / cn / W : 0.5, area: area * 4 / (W * H), asp: W / H };
    if (m.video) { small.drawImage(b, 0, 0); const I = small.getImageData(0, 0, W, H), M = new ImageData(W, H), d = I.data, e = M.data; for (let i = 0, j = 0; i < A.length; i++, j += 4) { const a = A[i]; if (a < 0.14) d[j] = d[j + 1] = d[j + 2] = 70; const v = a < 0.25 ? 0 : a > 0.8 ? 255 : (a - 0.25) / 0.55 * 255; e[j] = e[j + 1] = e[j + 2] = v; e[j + 3] = 255; } const g = sbs.getContext('2d'); g.putImageData(I, 0, 0); g.putImageData(M, W, 0); out.frame = sbs.transferToImageBitmap(); }
    out.ms = performance.now() - t0; self.postMessage(out, out.frame ? [out.frame] : []);
  } catch (e) { self.postMessage({ type: 'error', error: String(e && e.message || e) }); } finally { b.close(); }
};
