/* Qoʻl modeli: MediaPipe Hand Landmarker (Apache 2.0). Hammasi telefonda ishlaydi, surat hech qayerga ketmaydi */
let task = null, last = 0;
self.onmessage = async ({ data: m }) => {
  if (m.type === 'init') {
    try {
      const v = await import('./vision_bundle.mjs'), wasm = URL.createObjectURL(new Blob([m.wasm], { type: 'application/wasm' }));
      task = await v.HandLandmarker.createFromOptions({ wasmLoaderPath: new URL('./vision_wasm_module_internal.js', self.location.href).href, wasmBinaryPath: wasm }, { baseOptions: { modelAssetBuffer: new Uint8Array(m.model), delegate: m.delegate }, runningMode: 'VIDEO', numHands: 1, minHandDetectionConfidence: .5, minHandPresenceConfidence: .5, minTrackingConfidence: .5 });
      const c = new OffscreenCanvas(64, 64); c.getContext('2d').fillRect(0, 0, 64, 64); task.detectForVideo(c, ++last); URL.revokeObjectURL(wasm); self.postMessage({ type: 'ready', delegate: m.delegate });
    } catch (e) { self.postMessage({ type: 'failed', error: String(e?.message ?? e) }); } return;
  }
  if (m.type !== 'frame') return;
  try {
    const a = performance.now(); last = Math.max(last + 1, Math.round(m.t)); const r = task.detectForVideo(m.bitmap, last), H = r.handedness ?? r.handednesses ?? [], q = p => [p.x, p.y, p.z];
    self.postMessage({ type: 'result', t: m.t, w: m.bitmap.width, h: m.bitmap.height, ms: performance.now() - a, hands: (r.landmarks ?? []).map((lm, i) => ({ side: H[i]?.[0]?.categoryName === 'Left' ? 'Left' : 'Right', score: H[i]?.[0]?.score ?? 0, lm: lm.map(q), world: r.worldLandmarks[i].map(q) })) });
  } catch (e) { self.postMessage({ type: 'error', error: String(e?.message ?? e) }); } finally { m.bitmap.close(); }
};
