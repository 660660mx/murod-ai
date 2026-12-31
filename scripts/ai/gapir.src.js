/* Tabiiy oʻzbekcha ovoz (ishchi oqim). Gapiring by Gapi (https://gapi.uz): kodi MIT, modeli CC BY 4.0, Kyutai Pocket TTS asosida. Fayllar bir marta yuklanadi, keyin internetsiz ishlaydi */
import { Gapiring } from "gapiring"; import * as ort from "onnxruntime-web/wasm";
const F = self.fetch.bind(self), SUM = {}; let tts = null, ac = null, B = "", pace = 0;
const xesh = async (b) => [...new Uint8Array(await crypto.subtle.digest("SHA-256", b))].map((x) => x.toString(16).padStart(2, "0")).join("");
/* model fayllari: avval telefon xotirasi, keyin internet; har biri belgisi bilan tekshiriladi */
self.fetch = async (u, o) => { u = String(u.url || u); if (!B || !u.startsWith(B)) return F(u, o); const c = await caches.open("go108-ai"), h = await c.match(u); if (h) return h; const r = await F(u); if (!r.ok) throw Error("model " + r.status); const n = +r.headers.get("content-length") || 0, P = []; let g = 0; for (const q = r.body.getReader(); ;) { const { done, value } = await q.read(); if (done) break; P.push(value); g += value.length; self.postMessage({ t: "yuk", b: value.length }); } const b = new Uint8Array(await new Blob(P).arrayBuffer()), k = u.slice(B.length); if (SUM[k] && (await xesh(b)) !== SUM[k]) throw Error("fayl buzilgan: " + k); await c.put(u, new Response(b)); return new Response(b, { headers: { "content-length": String(g) } }); };
self.onmessage = async ({ data: d }) => {
  try {
    if (d.t === "ochish") { B = d.baza; Object.assign(SUM, d.sum || {}); ort.env.wasm.wasmPaths = d.wasm; tts = await Gapiring.load({ base: B, threads: d.oqim || 1 }); const t0 = performance.now(); let n = 0; for await (const c of tts.stream("Salom, yaxshimisiz bugun?", { voice: "m1", manner: "calm" })) n += c.length; pace = (performance.now() - t0) / 1000 / (n / 24000); postMessage({ t: "tayyor", pace }); }
    else if (d.t === "ayt") { ac?.abort(); const me = ac = new AbortController(), t0 = performance.now(); let n = 0; for await (const c of tts.stream(d.x, { voice: d.ovoz || "m1", role: d.role || "assistant", manner: d.manner || "warm", seed: d.seed || 7, signal: me.signal, pause: .22 })) { if (me.signal.aborted) return; n += c.length; postMessage({ t: "ovoz", id: d.id, a: c }, [c.buffer]); await new Promise((r) => setTimeout(r)); } if (!me.signal.aborted) { pace = pace * .5 + .5 * (performance.now() - t0) / 1000 / (n / 24000); postMessage({ t: "tugadi", id: d.id, pace }); } }
    else if (d.t === "jim") ac?.abort();
  } catch (e) { postMessage({ t: "xato", id: d.id, x: String(e?.message || e) }); }
};
