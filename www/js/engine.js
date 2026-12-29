/* 108 (101) Card club — qoidalar dvigateli. Ekranga bogʻliq emas: telefon ham, keyin server ham shu faylni ishlatadi.
   Karta: butun son. tur = 0♠ 1♥ 2♣ 3♦, daraja = 0:6 1:7 2:8 3:9 4:10 5:J 6:Q 7:K 8:A */
(function (root) {
'use strict';
const R6 = 0, R7 = 1, R8 = 2, R10 = 4, RQ = 6, RK = 7, RA = 8;
const suitOf = c => Math.floor((c % 36) / 9), rankOf = c => c % 9;
const isKS = c => rankOf(c) === RK && suitOf(c) === 0;
const PTS = [6, 7, 8, 0, 10, 2, 3, 4, 11];
const K36 = '0123456789abcdefghijklmnopqrstuvwxyz';
const pointsOf = c => (rankOf(c) === RQ && suitOf(c) === 0 ? 4 : PTS[rankOf(c)]);
const sum = h => h.reduce((a, c) => a + pointsOf(c), 0);
/* ---- Karta vazifalari. [tur, soni]. 0 oddiy; 1 keyingi oʻyinchi oladi va navbati oʻtadi; 2 jarima yigʻiladi (ustiga yursa boʻladi); 3 yopiladi (yana yuradi);
   4 tur soʻraladi, hamma kartaga tushadi; 5 yoʻnalish oʻzgaradi; 6 keyingisi sakratiladi; 7 yana yuradi. Asosiy qoida shu jadval, oʻyinchilar bitta oʻyin uchun oʻzgartira oladi (o.rl) ---- */
const DF = [[1, 1], [2, 2], [3, 0], [0, 0], [5, 0], [0, 0], [4, 0], [0, 0], [6, 0]], DK = [2, 4];
const RL0 = { c: DF, ks: DK, pt: PTS, q4: 1, st: 1, op: 1, say: 1, un: 2, ey: 1, fo: 2, du: 0, qb: 1, s8: 1, ms: 1 }, int = (v, a, b, d) => { v = Math.floor(+v); return v >= a && v <= b ? v : d; };
/* Kelgan qoidani tozalaydi. Asosiysi bilan bir xil boʻlsa undefined qaytadi */
function rules(j) {
  if (!j || typeof j !== 'object') return undefined; const e = (x, d) => { if (!Array.isArray(x)) return d; const k = int(x[0], 0, 7, d[0]); return [k, k === 1 ? int(x[1], 0, 8, 1) : k === 2 ? int(x[1], 1, 8, 2) : 0]; };
  const o = { c: DF.map((d, i) => e(j.c?.[i], d)), ks: j.ks === null ? null : e(j.ks, DK), pt: PTS.map((d, i) => int(j.pt?.[i], 0, 35, d)), q4: j.q4 === 0 ? 0 : 1 }; for (const [k, a] of [['st', 1], ['op', 1], ['say', 1], ['un', 8], ['ey', 8], ['fo', 8], ['du', 1], ['qb', 1], ['s8', 1], ['ms', 1]]) o[k] = int(j[k], 0, a, RL0[k]);
  return JSON.stringify(o) === JSON.stringify(RL0) ? undefined : o;
}
/* Eng kam pachka: hammaga karta, 1 ta ochiq karta va ozgina zaxira */
const minPacks = (n, deal) => Math.ceil((n * deal + 1 + Math.max(6, Math.ceil(n * 1.5))) / 36);

function shuffle(a, rnd) { for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(rnd() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; } return a; }

class Game {
  constructor(opts, players, rnd = Math.random) {
    this.o = Object.assign({ deal: 5, packs: 1, mode: 'single', teams: 0 }, opts); { const z = rules(this.o.rl); if (z) this.o.rl = z; else delete this.o.rl; }
    this.rnd = rnd;
    this.p = players.map((x, i) => Object.assign({}, x, { hand: [], unit: this.o.teams ? i % this.o.teams : i }));
    const units = this.o.teams || players.length;
    this.score = Array(units).fill(0); this.out = Array(units).fill(false);
    this.round = 0; this.starter = Math.floor(rnd() * players.length); this.ev = []; this.rc = ''; this.tl = ''; this.tq = 0;
    this.deal();
  }
  static load(json, rnd = Math.random) { const g = Object.create(Game.prototype); Object.assign(g, json); g.rnd = rnd; g.ev = []; return g; }
  toJSON() { const o = Object.assign({}, this); delete o.rnd; delete o.ev; return o; }
  /* Qisqa yozuv: aralashgan taxta va har bir harakat. Shundan butun oʻyinni qayta tiklasa boʻladi (js/book.js) */
  note(x) { if (this.rc !== undefined && !this.nr && this.ev && this.rc.length < 60000) { this.rc += x; if (this.tl !== undefined && !'!~*(/'.includes(x[0]) && !x.includes(':')) { this.tl += (this.tq > 0 ? Math.min(35999, Math.round(this.tq / 100)).toString(36) : '') + ','; this.tq = 0; } } }
  /* karta vazifasi, ochkosi, tur soʻraydimi */
  fx(c) { const z = this.o.rl; return isKS(c) && (!z || z.ks) ? z ? z.ks : DK : (z ? z.c : DF)[rankOf(c)]; }
  w(c) { return this.fx(c)[0] === 4; }
  pt(c) { const z = this.o.rl; return z ? rankOf(c) === RQ && suitOf(c) === 0 && z.q4 ? 4 : z.pt[rankOf(c)] : pointsOf(c); }
  sum(h) { return h.reduce((a, c) => a + this.pt(c), 0); }
  rl(k) { return (this.o.rl || RL0)[k]; }
  pk(c) { return isKS(c) && (!this.o.rl || this.o.rl.ks) ? 13 : rankOf(c) === R7 ? 7 : 100 + rankOf(c); }
  shuf(a) { return shuffle(a, this.rnd); }
  ord(a) { let s = ''; for (const c of a) s += K36[c % 36]; return s; }
  emit(t, d) { if (this.ev) this.ev.push(Object.assign({ t }, d)); }
  active(i) { return !this.out[this.p[i].unit]; }
  get nActive() { let n = 0; for (let i = 0; i < this.p.length; i++) if (this.active(i)) n++; return n; }
  next(i = this.turn) { const n = this.p.length; do { i = (i + this.dir + n) % n; } while (!this.active(i)); return i; }
  get top() { return this.pile[this.pile.length - 1]; }
  get suit() { return this.wild ?? suitOf(this.top); }

  deal() {
    this.round++; this.dir = 1; this.wild = null; this.pend = null; this.cover = false; this.drew = false;
    this.mk = null; this.p.forEach(q => { q.no = null; });
    this.unsaid = null; this.said = null; this.stuck = 0; this.coverN = 0; if (this.o.rl) this.rm = 0; this.mv = (this.mv || 0) + 1; this.phase = 'play'; this.result = null;
    this.deck = this.shuf(Array.from({ length: this.o.packs * 36 }, (_, i) => i));
    this.note((this.round > 1 ? '/' : '') + K36[this.starter % 36] + (this.starter > 35 ? K36[Math.floor(this.starter / 36)].toUpperCase() : '') + ':' + this.ord(this.deck) + ':');
    this.p.forEach((q, i) => { q.hand = this.active(i) ? this.deck.splice(-this.o.deal) : []; });
    this.pile = [this.deck.pop()];
    this.turn = this.starter; if (!this.active(this.turn)) this.turn = this.next(this.turn);
    this.starter = this.next(this.turn);
    this.emit('deal', { first: this.turn });
    const c = this.top, [k, m] = this.fx(c), f = this.turn; if (!this.rl('op')) return;    // ochilgan karta birinchi oʻyinchiga taʼsir qiladi
    if (k === 1) { this.take(f, m, 'six'); this.emit('skip', { i: f }); this.turn = this.next(f); }
    else if (k === 6) { this.emit('skip', { i: f }); this.turn = this.next(f); }
    else if (k === 2) this.pend = { k: this.pk(c), n: m };
    else if (k === 3) this.cover = true;
    else if (k === 5 && this.nActive > 2) { this.dir = -1; this.emit('dir', {}); }
  }
  take(i, n, why) {
    const got = [];
    while (got.length < n) {
      if (!this.deck.length) {
        if (this.pile.length < 2) break;
        const top = this.pile.pop(); this.deck = this.shuf(this.pile); this.pile = [top]; { const z = this.nr; this.nr = 0; this.note('(' + this.ord(this.deck) + ')'); this.nr = z; } this.emit('shuffle', {});
      }
      const c = this.deck.pop(); this.p[i].hand.push(c); got.push(c);
    }
    if (got.length) { const q = this.p[i]; if (q.no) q.no.u += got.length; q.tk = (q.tk || 0) + got.length; q.mx = Math.max(q.mx || this.o.deal, q.hand.length); if (why === 'draw' || why === 'cover') q.dr = (q.dr || 0) + 1; if (why === 'unsaid') q.uns = 1; this.emit('take', { i, cards: got, why }); }
    return got;
  }
  legal(c) {
    if (this.pend) return this.rl('st') ? this.pk(c) === this.pend.k : false;
    return this.w(c) || rankOf(c) === rankOf(this.top) && this.wild === null || suitOf(c) === this.suit;
  }
  legalCards(i = this.turn) { return this.p[i].hand.filter(c => this.legal(c)); }
  /* Shu karta yurilsa navbat kimga oʻtadi. -1: keyingi oʻyinchi bemalol tugata olmaydi (7, qora qirol, dama) */
  after(i, c) {
    const k = this.fx(c)[0], two = this.nActive === 2; if (k === 3 || k === 7) return i; if (k === 2 || k === 4) return -1;
    if (k === 1 || k === 6) return this.next(this.next(i)); if (k === 5 && !two) { this.dir = -this.dir; const x = this.next(i); this.dir = -this.dir; return x; } return this.next(i);
  }
  /* Bitta kartasi qolgan raqib (j shu holatda navbat olsa tugatib qoʻyishi mumkin) */
  one(i, j) { return j >= 0 && j !== i && this.p[j].hand.length === 1 && this.p[j].unit !== this.p[i].unit && this.unsaid !== j; }
  /* «1 ta qoldi»ni oʻtkazib yuborish: toʻxtatadigan karta bor edi yoki yerdan olib koʻrmadi. c === null: pas yoki jarima olish */
  slip(i, c, L = this.legalCards(i)) {
    const x = c === null ? this.next(i) : this.after(i, c), q = this.p[i], one = (this.one(i, x) || c !== null && this.one(i, this.next(i))) && q.hand.length > 1;
    if (!one) return; if (!this.one(i, x)) { q.st = (q.st || 0) + 1; return; }                 // toʻxtatdi: aqlli yurish
    const safe = L.some(k => k !== c && !this.one(i, this.after(i, k))); if (safe || !this.drew && !this.pend && !this.cover) return { i, x, h: safe ? 1 : 0 };
    q.sd = (q.sd || 0) + 1;                                                                     // yerdan olib koʻrdi: hammasini qildi
  }
  /* Navbatidan tashqari yurish, olish yoki pas: 1 ta jarima karta, karta qoʻlda qoladi */
  early(i) {
    if (this.phase !== 'play' || !this.active(i) || i === this.turn) return false; this.note('~' + i.toString(36) + ';');
    this.p[i].fl = (this.p[i].fl || 0) + 1; if (this.unsaid === i) this.unsaid = null; if (this.said === i) this.said = null; this.take(i, this.rl('ey'), 'early'); return true;
  }
  /* «1 ta qoldi»: 2 ta karta bilan oʻz navbatida (yurishdan oldin) yoki yurib boʻlib 1 ta qolganda. Yolgʻon boʻlsa: oʻz navbatida +2, navbatsiz +1 */
  say(i) {
    if (this.phase !== 'play' || !this.active(i)) return false; if (this.said === i || this.pre === i && i === this.turn && this.p[i].hand.length === 2) return true; this.note('!' + i.toString(36) + ';');
    if (i === this.turn && this.p[i].hand.length === 2 && this.legalCards(i).length) { if (this.pre !== i) { this.pre = i; this.emit('say', { i }); } return true; }
    if (this.p[i].hand.length !== 1) { this.emit('false', { i }); if (i === this.turn) this.foul(i, 'false'); else { this.p[i].fl = (this.p[i].fl || 0) + 1; this.take(i, this.rl('ey'), 'false'); } return false; }
    if (this.unsaid === i) this.unsaid = null; if (this.said === i) return true;
    this.said = i; this.emit('say', { i }); return true;
  }
  checkSaid(actor) {                            // boshqa oʻyinchi harakat qilsa, aytmagan jarima oladi
    const u = this.unsaid;
    if (u !== null && u !== actor) { this.unsaid = null; this.take(u, this.rl('un'), 'unsaid'); }
  }
  /* Oʻz navbatida xato: 2 ta jarima (yigʻilgan jarima boʻlsa, u ham) va navbat oʻtadi */
  foul(i, why) {
    this.p[i].fl = (this.p[i].fl || 0) + 1;
    if (this.cover) { this.checkSaid(i); if (this.unsaid === i) this.unsaid = null; this.take(i, this.rl('fo'), why); return; }   // 8 ni kim yurgan boʻlsa, oʻsha yopadi: navbat oʻtmaydi
    this.checkSaid(i); if (this.unsaid === i) this.unsaid = null;
    const n = this.pend ? this.pend.n : 0; this.pend = null; this.take(i, this.rl('fo') + n, why); this.emit('skip', { i }); this.go();
  }
  /* Vaqt tugadi: jarima boʻlsa oladi. 8 yopilmagan boʻlsa, mos karta chiqquncha (15 tagacha) oladi va 8 yopiladi */
  timeout(i) {
    if (this.phase !== 'play' || i !== this.turn) return { err: 'turn' }; this.note('*'); this.nr = 1; const r = this.late(i); this.nr = 0; return r;
  }
  late(i) {
    this.checkSaid(i); this.emit('time', { i }); this.mk = this.cover ? null : this.slip(i, null) || null;
    if (this.pend) { const n = this.pend.n; this.pend = null; this.take(i, n, 'pend'); } else if (this.cover) return this.closeEight(i);
    this.go(); return { ok: 1 };
  }
  closeEight(i) {
    for (let k = 0; k < 40 && this.phase === 'play' && this.turn === i && this.cover; k++) {
      const L = this.legalCards(i); if (!L.length) { const r = this.draw(i); if (r.err) { this.go(); break; } continue; }
      if (this.p[i].hand.length === 1) this.unsaid = null;
      this.play(i, L.reduce((a, b) => { const z = x => this.w(x) || this.fx(x)[0] === 3 ? 0 : 1 + this.pt(x); return z(b) > z(a) ? b : a; }));
    }
    return { ok: 1 };
  }
  /* Tugma istalgan payt bosiladi. Navbatsiz: +1. Oʻz navbatida qoidaga xilof: +2 */
  act(i, a, c, suit) {
    if (this.phase !== 'play' || !this.active(i)) return { err: 'turn' };
    if (a === 'say') return this.say(i) ? { ok: 1 } : { err: 'false' };
    if (a === 'play' && !this.p[i].hand.includes(c)) return { err: 'card' };
    if (i !== this.turn) { this.early(i); return { err: 'early' }; }
    const r = a === 'play' ? this.play(i, c, suit) : a === 'draw' ? this.draw(i) : this.pass(i);
    if (r.err === 'drew' || r.err === 'pass') { this.foul(i, 'wrong'); return { err: 'illegal' }; }
    return r;
  }
  play(i, c, suit) {
    if (this.phase !== 'play' || i !== this.turn) return { err: 'turn' };
    const ms = this.mk, h = this.p[i].hand, k = h.indexOf(c); if (k < 0) return { err: 'card' }; if (this.w(c) && suit == null) suit = this.legal(c) && h.length > 1 ? this.bestSuitX(i, c) : 0; this.note(K36[c % 36] + (this.w(c) ? 'ABCD'[suit] : ''));
    this.checkSaid(i);
    if (!this.legal(c)) {
      this.emit('wrong', { i, c }); this.foul(i, 'wrong');
      return { err: 'illegal' };
    }
    if (h.length === 1 && this.unsaid === i) {  // aytmasdan oxirgi kartani yurdi
      this.emit('late', { i, c }); this.foul(i, 'unsaid'); return { err: 'unsaid' };
    }
    this.mk = this.slip(i, c) || null; this.mv++; { const q = this.p[i], n = q.ct ||= Array(12).fill(0), s = suitOf(c); q.tn = (q.tn || 0) + 1; n[rankOf(c)]++; if (isKS(c)) n[9]++; n[s % 2 ? 11 : 10]++; } h.splice(k, 1); this.pile.push(c); this.said = null; this.unsaid = null;
    const [r, m] = this.fx(c);
    this.wild = null; this.cover = false; this.drew = false; this.stuck = 0; this.coverN = 0;
    if (r === 4) this.wild = suit ?? this.bestSuit(i);
    this.emit('play', { i, c, suit: this.wild });
    if (h.length === 1) { if (this.pre === i || !this.rl('say')) this.said = i; else this.unsaid = i; } this.pre = null;
    const last = h.length === 0, two = this.nActive === 2;
    if (r === 2) this.pend = { k: this.pk(c), n: (this.pend ? this.pend.n : 0) + m };
    if (r === 5 && !two) { this.dir = -this.dir; this.emit('dir', {}); }
    if (last && r !== 3 && !(r === 6 && two)) {
      const nx = this.next();
      if (r === 1) this.take(nx, m, 'six');
      if (this.pend) { this.take(nx, this.pend.n, 'pend'); this.pend = null; }
      this.endRound(i, c, ms); return { ok: 1, end: 1 };
    }
    if (this.o.rl && ++this.rm > 200 + this.nActive * 40) { this.cover = false; this.pend = null; this.wild = null; return this.go(), { ok: 1 }; }
    if (r === 3) { this.cover = true; this.emit('cover', { i }); }
    else if (r === 7) { }
    else if (r === 1) { const nx = this.next(); this.take(nx, m, 'six'); this.emit('skip', { i: nx }); this.turn = this.next(nx); }
    else if (r === 6) { const nx = this.next(); this.emit('skip', { i: nx }); this.turn = this.next(nx); }
    else this.turn = this.next();
    return { ok: 1 };
  }
  draw(i) {
    if (this.phase !== 'play' || i !== this.turn) return { err: 'turn' }; this.note('.');
    if (this.pend) {
      this.checkSaid(i); this.mk = this.slip(i, null) || null;
      const n = this.pend.n; this.pend = null; this.take(i, n, 'pend'); this.emit('skip', { i }); this.go(); return { ok: 1 };
    }
    if (this.cover ? this.coverN >= 15 : this.drew) return { err: 'drew' };
    this.checkSaid(i); if (this.unsaid === i) this.unsaid = null; this.mk = null;
    const g = this.take(i, 1, this.cover ? 'cover' : 'draw');   // mos kartasi boʻlsa ham olishi mumkin
    for (let k = 1; this.rl('du') && !this.cover && g.length && k < 15 && !this.legalCards(i).length; k++) if (!this.take(i, 1, 'draw').length) break;
    this.stuck = g.length ? 0 : this.stuck + 1;
    if (this.cover) { this.coverN = g.length ? this.coverN + 1 : 15; if (this.coverN >= 15 && !this.legalCards(i).length) { this.emit('pass', { i }); this.go(); return { ok: 1, pass: 1 }; } return { ok: 1 }; }
    this.drew = true;
    if (!this.legalCards(i).length) { this.slip(i, null); this.lack(i); this.emit('pass', { i }); this.go(); return { ok: 1, pass: 1 }; }
    return { ok: 1 };
  }
  /* Yerdan olib ham yura olmadi: qoʻlida shu tur, shu daraja va dama yoʻqligi hammaga maʼlum */
  lack(i) { const q = this.p[i], o = q.no && !q.no.u ? q.no : { s: 0, r: 0, u: 0 }; o.s |= 1 << this.suit; for (let k = 0; k < 9; k++) if ((this.o.rl ? this.o.rl.c : DF)[k][0] === 4) o.r |= 1 << k; if (this.wild === null) o.r |= 1 << rankOf(this.top); q.no = o; }
  pass(i) {
    if (this.phase === 'play' && i === this.turn) this.note(',');
    if (this.phase !== 'play' || i !== this.turn || !this.drew || this.cover || this.pend) return { err: 'pass' };
    this.checkSaid(i); this.mk = this.slip(i, null) || null; this.emit('pass', { i }); this.go(); return { ok: 1 };
  }
  go() {
    this.mv++; this.pre = null;
    this.drew = false; this.cover = false; this.coverN = 0;
    if (this.stuck > this.nActive * 2 || this.o.rl && ++this.rm > 160 + this.nActive * 40) {        // hech kim yura olmaydi (yoki oʻzgargan qoida bilan oʻyin choʻzilib ketdi): eng kam ochkoli yutadi
      let b = -1; this.p.forEach((q, i) => { if (this.active(i) && (b < 0 || this.sum(q.hand) < this.sum(this.p[b].hand))) b = i; });
      return this.endRound(b, null);
    }
    this.turn = this.next();
  }
  /* Oʻyinchi koʻradigan holat: boshqalarning kartasi faqat soni bilan */
  view(i) {
    return { i, o: this.o, round: this.round, phase: this.phase, dir: this.dir, turn: this.turn, wild: this.wild, pend: this.pend, cover: this.cover, drew: this.drew, deck: this.deck.length, pile: this.pile.slice(-4),
      hand: i >= 0 ? this.p[i].hand.slice() : [], p: this.p.map(q => ({ n: q.hand.length, u: q.unit, out: this.out[q.unit] })), score: this.score, result: this.result, act: this.nActive, said: this.said };
  }
  evFor(i) { return (this.ev || []).map(e => e.t === 'take' && e.i !== i ? { t: 'take', i: e.i, n: e.cards.length, why: e.why } : e); }
  bestSuit(i) { const n = [0, 0, 0, 0]; for (const c of this.p[i].hand) if (!this.w(c)) n[suitOf(c)] += 1 + this.pt(c) / 40; return n.indexOf(Math.max(...n)); }
  bestSuitX(i, c) { const n = [0, 0, 0, 0]; for (const x of this.p[i].hand) if (x !== c && !this.w(x)) n[suitOf(x)] += 1 + this.pt(x) / 40; return n.indexOf(Math.max(...n)); }
  static settle(s) { return s === 108 ? 0 : s === 107 ? 54 : s; }
  endRound(w, c, ms = null) {
    const wu = this.p[w].unit, U = this.score.length, add = Array(U).fill(0), before = this.score.slice(), note = Array(U).fill(null);
    this.p.forEach((q, i) => { if (this.active(i) && q.unit !== wu) add[q.unit] += this.sum(q.hand); });
    /* Xato yurib raqibga yutqazib bergan: boshqalarning eng katta bittadan kartasi unga oʻtadi */
    let mist = null; if (ms && this.rl('ms') && ms.x === w && this.active(ms.i)) {
      const u = this.p[ms.i].unit, x = []; this.p[ms.i].ms = (this.p[ms.i].ms || 0) + 1; { const z = this.p[ms.i].gv ||= {}; z[w] = (z[w] || 0) + (ms.h ? 3 : 1); }
      this.p.forEach((q, i) => { if (!this.active(i) || q.unit === wu || q.unit === u || !q.hand.length) return; const k = q.hand.reduce((a, b) => this.pt(b) > this.pt(a) ? b : a), n = this.pt(k); if (n) { add[q.unit] -= n; add[u] += n; x.push([i, k]); } });
      mist = { i: ms.i, x, n: x.reduce((a, y) => a + this.pt(y[1]), 0) };
    }
    if (c !== null && rankOf(c) === RQ && this.rl('qb') && this.score[wu] !== 0) add[wu] = suitOf(c) === 0 ? -40 : -20;
    const wasOut = this.out.slice();
    for (let u = 0; u < U; u++) if (!wasOut[u]) {
      const raw = this.score[u] + add[u], s = this.rl('s8') ? Game.settle(raw) : raw; if (s !== raw) note[u] = raw; this.score[u] = s;
      if (this.o.mode === '108' && s > 108) this.out[u] = true;
    }
    const left = this.out.map((o, u) => o ? -1 : u).filter(u => u >= 0);
    const over = this.o.mode === 'single' || left.length < 2;
    this.phase = over ? 'over' : 'roundEnd'; this.unsaid = null; this.cover = false;
    this.result = { winner: w, unit: wu, card: c, add, before, note, wasOut, mist, over, champion: over ? (this.o.mode === 'single' ? wu : left[0]) : null };
    this.emit('end', this.result);
  }
}
const api = { rules, RL0, Game, K36, suitOf, rankOf, pointsOf, isKS, sum, minPacks, shuffle, R6, R7, R8, R10, RQ, RK, RA };
if (typeof module !== 'undefined') module.exports = api; root.E108 = api;
})(typeof self !== 'undefined' ? self : globalThis);
