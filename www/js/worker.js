/* Kuchli bot alohida oqimda oʻylaydi: ekran qotmaydi */
importScripts('engine.js', 'bot.js', 'book.js', 'tahlil.js');
onmessage = e => { const { id, g, i, skill, ms, lv, an } = e.data; if (an) { let r = null; try { r = TAHLIL.analyze(an.x, an.tl); } catch (z) { console.warn(z); } return postMessage({ id, r }); } const x = E108.Game.load(g); postMessage({ id, m: lv != null ? BOT108.level(x, i, lv) : BOT108.choose(x, i, skill, Math.random, ms, 4000) }); };
