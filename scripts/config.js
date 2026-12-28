/* Yigʻishdan oldin: node scripts/config.js [game|admin]. Muhit: SERVER_URL, GOOGLE_CLIENT_ID, BUILD_NUMBER */
const GID = '172845900450-jl22hquf418ivmtphbh9kurli874a2v4.apps.googleusercontent.com';   // sir emas: Google kirish raqami
const fs = require('fs'), app = process.argv[2] || 'game', url = (process.env.SERVER_URL || '').trim().replace(/\/$/, ''), n = (parseInt(process.env.BUILD_NUMBER || '1', 10) || 1) + (parseInt(process.env.VERSION_OFFSET || '0', 10) || 0);
if (url && !/^https:\/\/[a-z0-9.-]+$/i.test(url)) { console.error('SERVER_URL xato: https://go108.ISM.workers.dev koʻrinishida boʻlsin'); process.exit(1); }
if (!url) console.warn(app === 'admin' ? 'DIQQAT: SERVER_URL yoʻq, admin panel ishlamaydi' : 'DIQQAT: SERVER_URL yoʻq, faqat mashq oʻyini ishlaydi');
const out = app === 'admin' ? 'dist-admin' : 'dist'; fs.cpSync(app === 'admin' ? 'admin' : 'www', out, { recursive: true });
if (app === 'admin') { fs.cpSync('admin-assets', 'assets', { recursive: true }); for (const f of ['catalog', 'rtc', 'engine', 'bot', 'book']) fs.copyFileSync(`www/js/${f}.js`, `${out}/${f}.js`); fs.writeFileSync(out + '/config.js', `self.GO108 = { server: ${JSON.stringify(url)} };\n`); }
else fs.writeFileSync(out + '/js/config.js', `self.GO108 = { server: ${JSON.stringify(url)}, google: ${JSON.stringify(process.env.GOOGLE_CLIENT_ID || GID)}, push: ${!!process.env.GOOGLE_SERVICES_JSON}, build: ${n} };\n`);
fs.writeFileSync('capacitor.config.json', JSON.stringify({ appId: app === 'admin' ? 'uz.go108.admin' : 'uz.go108.app', appName: app === 'admin' ? '108 (101) Card club admin' : '108 (101) Card club', webDir: out, backgroundColor: app === 'admin' ? '#16302e' : '#082c2a' }, null, 2) + '\n');
console.log(app, 'tayyor, server:', url || 'yoʻq', 'versiya:', n);
