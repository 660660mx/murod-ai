/* Qoʻl modeli: MediaPipe Hand Landmarker (Apache 2.0). Hammasi telefonda ishlaydi, surat hech qayerga ketmaydi */
let task = null, last = 0, face = false;
self.onmessage = async ({ data: m }) => {
  if (m.type === 'init') {
    try {
      const v = await import('./vision_bundle.mjs'), wasm = URL.createObjectURL(new Blob([m.wasm], { type: 'application/wasm' }));
      const K = m.face ? v.FaceLandmarker : v.HandLandmarker; face = !!m.face; task = await K.createFromOptions({ wasmLoaderPath: new URL('./vision_wasm_module_internal.js', self.location.href).href, wasmBinaryPath: wasm }, { baseOptions: { modelAssetBuffer: new Uint8Array(m.model), delegate: m.delegate }, runningMode: 'VIDEO', ...(m.face ? { numFaces: 3, outputFaceBlendshapes: true } : {}), numHands: 1, minHandDetectionConfidence: .5, minHandPresenceConfidence: .5, minTrackingConfidence: .5 });
      const c = new OffscreenCanvas(64, 64); c.getContext('2d').fillRect(0, 0, 64, 64); task.detectForVideo(c, ++last); URL.revokeObjectURL(wasm); self.postMessage({ type: 'ready', delegate: m.delegate });
    } catch (e) { self.postMessage({ type: 'failed', error: String(e?.message ?? e) }); } return;
  }
  if (m.type !== 'frame') return;
  try {
    const a = performance.now(); last = Math.max(last + 1, Math.round(m.t)); const r = task.detectForVideo(m.bitmap, last); if (face) return self.postMessage({ type: 'face', t: m.t, faces: (r.faceLandmarks ?? []).map((lm, i) => { const c = r.faceBlendshapes?.[i]?.categories ?? [], g = n => c.find(x => x.categoryName === n)?.score ?? 0, X = lm.map(p => p.x), l = Math.min(...X), h = Math.max(...X), Y = lm.map(p => p.y); return { smile: (g('mouthSmileLeft') + g('mouthSmileRight')) / 2, frown: (g('browDownLeft') + g('browDownRight')) / 2, sad: (g('mouthFrownLeft') + g('mouthFrownRight')) / 2 + g('browInnerUp') * .3, wow: g('jawOpen') * .5 + g('browOuterUpLeft') * .5, jaw: g('jawOpen'), shut: (g('eyeBlinkLeft') + g('eyeBlinkRight')) / 2, turn: (lm[1].x - (l + h) / 2) / Math.max(.01, h - l), x: (l + h) / 2, y: (Math.min(...Y) + Math.max(...Y)) / 2, w: h - l }; }).sort((a, b) => b.w - a.w) }); const H = r.handedness ?? r.handednesses ?? [], q = p => [p.x, p.y, p.z];
    self.postMessage({ type: 'result', t: m.t, w: m.bitmap.width, h: m.bitmap.height, ms: performance.now() - a, hands: (r.landmarks ?? []).map((lm, i) => ({ side: H[i]?.[0]?.categoryName === 'Left' ? 'Left' : 'Right', score: H[i]?.[0]?.score ?? 0, lm: lm.map(q), world: r.worldLandmarks[i].map(q) })) });
  } catch (e) { self.postMessage({ type: 'error', error: String(e?.message ?? e) }); } finally { m.bitmap.close(); }
};
