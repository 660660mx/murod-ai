/* Kuchli bot alohida oqimda oʻylaydi: ekran qotmaydi */
importScripts('engine.js', 'bot.js');
onmessage = e => { const { id, g, i, skill, ms } = e.data; const x = E108.Game.load(g); postMessage({ id, m: BOT108.choose(x, i, skill, Math.random, ms, 4000) }); };
