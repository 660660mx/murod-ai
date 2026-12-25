'use strict';
// Hisoblarni saqlash. Uch qavat: xotira, disk (data/), va ixtiyoriy Upstash Redis (bepul, UPSTASH_REDIS_REST_URL va _TOKEN berilsa).
// Bepul serverda disk o'chib ketishi mumkin: shuning uchun har o'yinchida server imzolagan nusxa ham turadi va hisob undan tiklanadi.
const fs = require('fs'), path = require('path'), crypto = require('crypto');
const DIR = process.env.DATA_DIR || path.join(__dirname, '..', 'data'), FILE = path.join(DIR, 'hisoblar.json'), SEC = path.join(DIR, 'kalit.txt');
const URL_ = process.env.UPSTASH_REDIS_REST_URL, TOK = process.env.UPSTASH_REDIS_REST_TOKEN;
class Store {
  constructor() { this.acc = new Map(); this.user = new Map(); this.dirty = new Set(); this.timer = null; try { fs.mkdirSync(DIR, { recursive: true }); } catch {} this.secret = process.env.SECRET || this.fileSecret(); }
  fileSecret() { try { return fs.readFileSync(SEC, 'utf8').trim(); } catch { const s = crypto.randomBytes(32).toString('hex'); try { fs.writeFileSync(SEC, s, { mode: 0o600 }); } catch {} return s; } }
  async load() { let list = []; try { list = JSON.parse(fs.readFileSync(FILE, 'utf8')); } catch {} for (const a of list) this.put(a, false); if (URL_ && TOK) try { let cur = '0'; do { const r = await this.redis(['HSCAN', 'hisob', cur, 'COUNT', '200']); cur = String(r[0]); for (let i = 1; i < r[1].length; i += 2) this.put(JSON.parse(r[1][i]), false); } while (cur !== '0'); } catch (e) { console.error('Redis o\'qilmadi:', e.message); } }
  async redis(cmd) { const r = await fetch(URL_, { method: 'POST', headers: { Authorization: `Bearer ${TOK}` }, body: JSON.stringify(cmd) }), j = await r.json(); if (j.error) throw new Error(j.error); return j.result; }
  put(a, save = true) { const old = this.acc.get(a.id); if (old && old.user !== a.user) this.user.delete(old.user); this.acc.set(a.id, a); this.user.set(a.user, a.id); if (save) this.save(a); }
  save(a) { this.dirty.add(a.id); if (!this.timer) { this.timer = setTimeout(() => this.flush(), 3000); this.timer.unref?.(); } }
  flush() { clearTimeout(this.timer); this.timer = null; const ids = [...this.dirty]; this.dirty.clear(); if (!ids.length) return; try { fs.writeFileSync(FILE + '.yangi', JSON.stringify([...this.acc.values()])); fs.renameSync(FILE + '.yangi', FILE); } catch {} if (URL_ && TOK) { const c = ['HSET', 'hisob']; for (const id of ids) { const a = this.acc.get(id); if (a) c.push(id, JSON.stringify(a)); } this.redis(c).catch((e) => { console.error('Redis yozilmadi:', e.message); ids.forEach((i) => this.dirty.add(i)); }); } }
  byUser(u) { return this.acc.get(this.user.get(String(u || '').toLowerCase().replace(/^@/, ''))); }
  sign(s) { return crypto.createHmac('sha256', this.secret).update(s).digest('base64url'); }
  seal(a) { const s = Buffer.from(JSON.stringify(a)).toString('base64url'); return s + '.' + this.sign(s); }
  open(t) { try { const [s, g] = String(t).split('.'), w = this.sign(s); if (!g || g.length !== w.length || !crypto.timingSafeEqual(Buffer.from(g), Buffer.from(w))) return null; const a = JSON.parse(Buffer.from(s, 'base64url').toString()); return a && a.id && a.hash ? a : null; } catch { return null; } }
}
module.exports = { Store };
