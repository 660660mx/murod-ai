// Qo'lni topish alohida oqimda ishlaydi: o'yin rasmi hech qachon kutib qolmaydi
let task = null, last = 0;
self.onmessage = async ({ data: m }) => {
  if (m.type === 'init') {
    try { const v = await import('/vendor/mediapipe/vision_bundle.mjs'), f = await v.FilesetResolver.forVisionTasks('/vendor/mediapipe/wasm', true); task = await v.HandLandmarker.createFromOptions(f, { baseOptions: { modelAssetPath: '/vendor/mediapipe/hand_landmarker.task', delegate: m.delegate }, runningMode: 'VIDEO', numHands: 1, minHandDetectionConfidence: 0.35, minHandPresenceConfidence: 0.4, minTrackingConfidence: 0.4 }); const c = new OffscreenCanvas(64, 64); c.getContext('2d').fillRect(0, 0, 64, 64); task.detectForVideo(c, ++last); self.postMessage({ type: 'ready', delegate: m.delegate }); } catch (e) { self.postMessage({ type: 'failed', error: String(e && e.message || e) }); } return;
  }
  if (m.type !== 'frame') return;
  try { const a = performance.now(); last = Math.max(last + 1, Math.round(m.t)); const r = task.detectForVideo(m.bitmap, last), h = r.handedness ?? r.handednesses ?? []; self.postMessage({ type: 'result', t: m.t, w: m.bitmap.width, h: m.bitmap.height, ms: performance.now() - a, lm: r.landmarks?.[0]?.map((q) => [q.x, q.y, q.z]) ?? null, wl: r.worldLandmarks?.[0]?.map((q) => [q.x, q.y, q.z]) ?? null, side: h[0]?.[0]?.categoryName, score: h[0]?.[0]?.score ?? 0 }); } catch (e) { self.postMessage({ type: 'error', error: String(e && e.message || e) }); } finally { m.bitmap.close(); }
};
