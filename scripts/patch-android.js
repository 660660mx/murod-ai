/* Android loyihasini sozlash: ruxsatlar, versiya, imzo, havolalar, YouTube'dan «Ulashish», bildirishnoma */
const fs = require('fs'), M = 'android/app/src/main/', m = M + 'AndroidManifest.xml', b = 'android/app/build.gradle', cfg = JSON.parse(fs.readFileSync('capacitor.config.json')), admin = cfg.appId.endsWith('.admin'), n = (parseInt(process.env.BUILD_NUMBER || '1', 10) || 1) + (parseInt(process.env.VERSION_OFFSET || '0', 10) || 0);
let x = fs.readFileSync(m, 'utf8');
for (const p of admin ? ['CAMERA', 'RECORD_AUDIO', 'MODIFY_AUDIO_SETTINGS'] : ['CAMERA', 'RECORD_AUDIO', 'MODIFY_AUDIO_SETTINGS', 'VIBRATE', 'POST_NOTIFICATIONS', 'FOREGROUND_SERVICE', 'FOREGROUND_SERVICE_MICROPHONE']) if (!x.includes('permission.' + p + '"')) x = x.replace('</manifest>', `    <uses-permission android:name="android.permission.${p}" />\n</manifest>`);
if (!x.includes('android.hardware.camera')) x = x.replace('</manifest>', '    <uses-feature android:name="android.hardware.camera" android:required="false" />\n    <uses-feature android:name="android.hardware.microphone" android:required="false" />\n</manifest>');
if (!x.includes('android:screenOrientation')) x = x.replace('android:name=".MainActivity"', 'android:name=".MainActivity"\n            android:screenOrientation="portrait"');
const host = (process.env.SERVER_URL || '').trim().replace(/^https:\/\//, '').replace(/\/$/, ''), view = d => `    <intent-filter${d.includes('https') ? ' android:autoVerify="true"' : ''}>\n                <action android:name="android.intent.action.VIEW" />\n                <category android:name="android.intent.category.DEFAULT" />\n                <category android:name="android.intent.category.BROWSABLE" />\n                ${d}\n            </intent-filter>\n        `;
if (!admin && host && !x.includes('android:pathPrefix="/j/"')) x = x.replace('</activity>', view(`<data android:scheme="https" android:host="${host}" android:pathPrefix="/j/" />\n                <data android:scheme="https" android:host="${host}" android:pathPrefix="/g/" />\n                <data android:scheme="https" android:host="${host}" android:pathPrefix="/r/" />`) + '</activity>');
if (!admin && !x.includes('android.intent.action.SEND')) {
  x = x.replace('</activity>', `    <intent-filter android:label="108 (101) Card club">\n                <action android:name="android.intent.action.SEND" />\n                <category android:name="android.intent.category.DEFAULT" />\n                <data android:mimeType="text/plain" />\n            </intent-filter>\n        </activity>`);
  const f = M + 'java/' + cfg.appId.replace(/\./g, '/') + '/MainActivity.java'; if (!fs.existsSync(f)) throw Error('MainActivity topilmadi: ' + f);
  fs.writeFileSync(f, fs.readFileSync('scripts/MainActivity.java', 'utf8').replace('PACKAGE', cfg.appId));
  for (const k of ['Go108', 'CallService']) fs.writeFileSync(f.replace('MainActivity', k), fs.readFileSync(`scripts/${k}.java`, 'utf8').replace('PACKAGE', cfg.appId));
  x = x.replace('</application>', '    <service android:name=".CallService" android:exported="false" android:foregroundServiceType="microphone" />\n    </application>');
}
if (admin) { const f = M + 'java/' + cfg.appId.replace(/\./g, '/') + '/MainActivity.java'; if (!fs.existsSync(f)) throw Error('MainActivity topilmadi: ' + f); fs.writeFileSync(f, fs.readFileSync('scripts/AdminMain.java', 'utf8').replace('PACKAGE', cfg.appId)); fs.writeFileSync(f.replace('MainActivity', 'AdminSave'), fs.readFileSync('scripts/AdminSave.java', 'utf8').replace('PACKAGE', cfg.appId)); }
/* reklama yoʻq: kutubxonalar qoʻshgan reklama ruxsatlari olib tashlanadi */
if (!x.includes('permission.AD_ID"')) { if (!x.includes('xmlns:tools')) x = x.replace('<manifest ', '<manifest xmlns:tools="http://schemas.android.com/tools" '); for (const p of ['com.google.android.gms.permission.AD_ID', 'android.permission.ACCESS_ADSERVICES_ATTRIBUTION', 'android.permission.ACCESS_ADSERVICES_AD_ID', 'android.permission.ACCESS_ADSERVICES_CUSTOM_AUDIENCE', 'android.permission.ACCESS_ADSERVICES_TOPICS']) x = x.replace('</manifest>', `    <uses-permission android:name="${p}" tools:node="remove" />\n</manifest>`); }
x = x.replace('android:allowBackup="true"', 'android:allowBackup="false"'); fs.writeFileSync(m, x);
/* Firebase: google-services.json matni muhit oʻzgaruvchisidan */
if (!admin && process.env.GOOGLE_SERVICES_JSON) {
  let j = process.env.GOOGLE_SERVICES_JSON.trim(); if (!j.startsWith('{')) j = Buffer.from(j, 'base64').toString(); const o = JSON.parse(j); if (!o.client?.some(c => c.client_info?.android_client_info?.package_name === cfg.appId)) throw Error('GOOGLE_SERVICES_JSON ichida ' + cfg.appId + ' yoʻq'); fs.writeFileSync('android/app/google-services.json', j); console.log('Firebase ulandi');
}
let g = fs.readFileSync(b, 'utf8'); g = g.replace(/versionCode \d+/, 'versionCode ' + n).replace(/versionName "[^"]*"/, `versionName "1.5.${n}"`);
if (process.env.GO108_KEYSTORE && process.env.GO108_KEYSTORE_PASSWORD && !g.includes('signingConfigs')) {
  fs.writeFileSync('android/app/go108.jks', Buffer.from(process.env.GO108_KEYSTORE.replace(/\s/g, ''), 'base64'));
  g = g.replace(/(\n\s*release \{)/, '$1\n            signingConfig signingConfigs.go108').replace('    buildTypes {', `    signingConfigs {\n        go108 {\n            storeFile file('go108.jks')\n            storePassword System.getenv('GO108_KEYSTORE_PASSWORD')\n            keyAlias 'go108'\n            keyPassword System.getenv('GO108_KEYSTORE_PASSWORD')\n        }\n    }\n    buildTypes {\n        debug {\n            signingConfig signingConfigs.go108\n        }`); console.log('imzo: doimiy kalit');
} else console.log('imzo: vaqtinchalik (GO108_KEYSTORE yoʻq)');
fs.writeFileSync(b, g); console.log(cfg.appId, 'versiya', n);
