// Android loyihasiga bildirishnoma ruxsatlari va versiya raqamini qo'shadi (Mac va Linux'da ishlaydi).
const fs = require('fs');
const M = 'android/app/src/main/AndroidManifest.xml';
let m = fs.readFileSync(M, 'utf8');
['POST_NOTIFICATIONS','SCHEDULE_EXACT_ALARM','RECEIVE_BOOT_COMPLETED','VIBRATE','WAKE_LOCK'].forEach(p => {
  const s = `android.permission.${p}`;
  if (!m.includes(s)) m = m.replace('</manifest>', `    <uses-permission android:name="${s}" />\n</manifest>`);
});
fs.writeFileSync(M, m);
const G = 'android/app/build.gradle';
const vc = process.env.BUILD_NUMBER || '1';
let g = fs.readFileSync(G, 'utf8');
g = g.replace(/versionCode \d+/, `versionCode ${vc}`).replace(/versionName "[^"]*"/, `versionName "2.0.${vc}"`);
fs.writeFileSync(G, g);
console.log('Ruxsatlar qo\'shildi, versiya 2.0.' + vc);
