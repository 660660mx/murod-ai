// Oʻzbekcha matn -> labda koʻrinadigan tovush guruhlari. b, p, m labda bir xil, shuning uchun bitta guruhda turadi.
export const GURUH = ["jim", "a", "o", "oʻ", "u", "i", "e", "b p m", "f v", "s z", "sh ch j", "t d n l", "r", "k g q x h", "y"];
const U = new Set([1, 2, 3, 4, 5, 6]);
const H = { a: 1, o: 2, O: 3, u: 4, i: 5, e: 6, b: 7, p: 7, m: 7, f: 8, v: 8, w: 8, s: 9, z: 9, S: 10, C: 10, j: 10, t: 11, d: 11, n: 11, l: 11, r: 12, k: 13, g: 13, q: 13, G: 13, x: 13, h: 13, N: 13, c: 13, y: 14 };
const KIR = { а: "a", б: "b", в: "v", г: "g", д: "d", е: "e", ё: "yo", ж: "j", з: "z", и: "i", й: "y", к: "k", л: "l", м: "m", н: "n", о: "o", п: "p", р: "r", с: "s", т: "t", у: "u", ф: "f", х: "x", ц: "s", ч: "C", ш: "S", щ: "S", ъ: "", ы: "i", ь: "", э: "e", ю: "yu", я: "ya", ў: "O", қ: "q", ғ: "G", ҳ: "h", ө: "O", ү: "u", ә: "a" };
/** Bir xil soʻz har doim bir xil yozilsin: apostroflar, katta harf, tinish belgilari */
export const tozaSoz = (s) => s.toLowerCase().replace(/[\u02BB\u02BC\u2018\u2019`´']/g, "ʻ").replace(/[^\p{L}ʻ-]/gu, "").replace(/^-+|-+$/g, "");
/** soʻz -> [{ g: guruh, d: nisbiy davomiylik }]; ketma-ket bir xil guruhlar birlashadi */
export function tovushlar(soz) {
  let t = tozaSoz(soz).replace(/[а-яёўқғҳөүә]/g, (c) => KIR[c] ?? "");
  t = t.replace(/oʻ/g, "O").replace(/gʻ/g, "G").replace(/sh/g, "S").replace(/ch/g, "C").replace(/ng(?![aeiouO])/g, "N").replace(/ʻ/g, "");
  const o = [];
  for (const c of t) { const g = H[c]; if (!g) continue; const d = U.has(g) ? 1.35 : 0.95; const l = o[o.length - 1]; if (l && l.g === g) l.d += d * 0.45; else o.push({ g, d }); }
  // oʻzbekchada urgʻu oxirgi unliga tushadi, u choʻziqroq
  for (let i = o.length - 1; i >= 0; i--) if (U.has(o[i].g)) { o[i].d *= 1.25; break; }
  return o;
}
/** Oʻrtacha gapirishda soʻz necha soniya davom etadi */
export const kutilganVaqt = (T) => T.reduce((a, x) => a + x.d, 0) * 0.075;
