/* 2.1, 3-bosqich: botlar bilan suhbat (bepul Workers AI). Ulanmasa yoki miqdor tugasa, telefondagi tayyor gaplar ishlaydi */
import { str } from './util.js';
import '../../www/js/gap.js';
import '../../www/js/odam.js';
const DAY = 864e5, E = e => { throw { err: e }; }, GP = globalThis.GAP, LN = { uz: 'Uzbek (Latin script, informal "sen")', ru: 'Russian (informal)', en: 'English', ko: 'Korean', de: 'German' };
export const CH = {
  jasur: 'Jasur, 28, cheerful joker who loves tea houses and teasing friends kindly', malika: 'Malika, 26, bright and curious, loves music and stories', karim: 'Karim aka, 45, calm wise mentor, speaks in short proverbs', dilfuza: 'Dilfuza opa, 38, warm librarian, caring like an elder sister', bekzod: 'Bekzod, 24, energetic sportsman, short punchy sentences', kamola: 'Kamola, 33, cool strategist, precise and a little ironic'
};
const MOOD = ['xotirjam', 'xursand', 'kulib', 'gam', 'jahl', 'hayrat', 'jiddiy', 'shubha'];
const sys = (c, l, d) => `You are ${/^p\d+$/.test(c) && globalThis.ODAM.ai(+c.slice(1)) || CH[c] || CH.jasur}. You are an AI character (a bot) inside the card game "108 (101) Card club", talking by voice with a player during or between games. If asked whether you are human, say honestly that you are a bot. Reply ONLY in ${LN[l] || LN.uz}, one or two short spoken sentences, max 28 words, natural, warm, sometimes joking, no lists, no emoji, no markdown. React to what the player just said; sometimes ask a question back; use what you remember. Never ask for passwords, money, addresses or codes; never promise real money. If the player sounds in danger or very sad, be kind, drop the jokes and suggest talking to someone close or a specialist. No politics, no sexual content.\n${d.f ? `You remember about the player: ${d.f}\n` : ''}${d.m ? `The camera shows the player looks: ${d.m}\n` : ''}${d.g ? `Game now: ${d.g}\n` : ''}End with one tag for your facial expression: [${MOOD.join('|')}].`;
export function v23Install(Hub, API) {
  const P = Hub.prototype, pull = r => { const m = /\[?\b(xotirjam|xursand|kulib|gam|jahl|hayrat|jiddiy|shubha)\b\]?\s*$/i.exec(r); return { x: str((m ? r.slice(0, m.index) : r).replace(/\[[^\]]*\]?/g, '').replace(/[*_#`]/g, ''), 400), m: m ? m[1].toLowerCase() : 'xotirjam' }; };
  API.suh = async function (u, d) {
    const x = str(d.x, 400), l = LN[d.l] ? d.l : 'uz'; if (!x) E('boʻsh'); const c = this.c22(); if (!c.ai) return { no: 1 }; try { this.limit('suh' + u.id, 120, DAY); this.limit('suhm' + u.id, 12, 6e4); } catch { return { no: 1 }; }
    const h = (Array.isArray(d.h) ? d.h : []).slice(-10).map(m => ({ role: m.a ? 'assistant' : 'user', content: str(m.x, 300) })).filter(m => m.content), r = await this.ai([{ role: 'system', content: sys(String(d.c), l, { f: str(d.f, 400), m: str(d.m, 60), g: str(d.g, 200) }) }, ...h, { role: 'user', content: x }], 110, .8); if (!r) return { no: 1 }; const z = pull(r); return z.x ? z : { no: 1 };
  };
  /* stol suhbatida: botga yozilgan oddiy gapga maʼnoli javob */
  P.botTalk = async function (uid, x, nm, g) { const u = this.user(uid); if (!u || !this.c22().ai) return ''; try { this.limit('suh' + uid, 120, DAY); } catch { return ''; } const r = await this.ai([{ role: 'system', content: sys('p' + nm.p, u.lang || 'uz', { g }).replace('You are an AI', `In the game you are called "${str(nm.n, 30)}". You are an AI`) }, { role: 'user', content: str(x, 200) }], 90, .8); return r ? str(pull(r).x, 160) : ''; };
}
export const smart = x => ['r_any', 'r_ask', 'r_how', 'r_name'].includes(GP.intent(x));
