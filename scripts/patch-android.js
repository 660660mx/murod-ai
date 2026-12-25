/* Android loyihasini sozlash: ruxsatlar, versiya, imzo, taklif havolasi */
const fs = require('fs'), m = 'android/app/src/main/AndroidManifest.xml', b = 'android/app/build.gradle', cfg = JSON.parse(fs.readFileSync('capacitor.config.json')), admin = cfg.appId.endsWith('.admin'), n = parseInt(process.env.BUILD_NUMBER || '1', 10) || 1;
let x = fs.readFileSync(m, 'utf8');
for (const p of admin ? [] : ['CAMERA', 'RECORD_AUDIO', 'MODIFY_AUDIO_SETTINGS', 'VIBRATE']) if (!x.includes('permission.' + p + '"')) x = x.replace('</manifest>', `    <uses-permission android:name="android.permission.${p}" />\n</manifest>`);
if (!admin && !x.includes('android.hardware.camera')) x = x.replace('</manifest>', '    <uses-feature android:name="android.hardware.camera" android:required="false" />\n    <uses-feature android:name="android.hardware.microphone" android:required="false" />\n</manifest>');
if (!x.includes('android:screenOrientation')) x = x.replace('android:name=".MainActivity"', 'android:name=".MainActivity"\n            android:screenOrientation="portrait"');
const host = (process.env.SERVER_URL || '').trim().replace(/^https:\/\//, '').replace(/\/$/, '');
if (!admin && host && !x.includes('android:pathPrefix="/j/"')) x = x.replace('</activity>', `    <intent-filter>\n                <action android:name="android.intent.action.VIEW" />\n                <category android:name="android.intent.category.DEFAULT" />\n                <category android:name="android.intent.category.BROWSABLE" />\n                <data android:scheme="https" android:host="${host}" android:pathPrefix="/j/" />\n            </intent-filter>\n        </activity>`);
x = x.replace('android:allowBackup="true"', 'android:allowBackup="false"'); fs.writeFileSync(m, x);
let g = fs.readFileSync(b, 'utf8'); g = g.replace(/versionCode \d+/, 'versionCode ' + n).replace(/versionName "[^"]*"/, `versionName "1.0.${n}"`);
if (process.env.GO108_KEYSTORE && process.env.GO108_KEYSTORE_PASSWORD && !g.includes('signingConfigs')) {
  fs.writeFileSync('android/app/go108.jks', Buffer.from(process.env.GO108_KEYSTORE.replace(/\s/g, ''), 'base64'));
  g = g.replace(/(\n\s*release \{)/, '$1\n            signingConfig signingConfigs.go108').replace('    buildTypes {', `    signingConfigs {\n        go108 {\n            storeFile file('go108.jks')\n            storePassword System.getenv('GO108_KEYSTORE_PASSWORD')\n            keyAlias 'go108'\n            keyPassword System.getenv('GO108_KEYSTORE_PASSWORD')\n        }\n    }\n    buildTypes {\n        debug {\n            signingConfig signingConfigs.go108\n        }`); console.log('imzo: doimiy kalit');
} else console.log('imzo: vaqtinchalik (GO108_KEYSTORE yoʻq)');
fs.writeFileSync(b, g); console.log(cfg.appId, 'versiya', n);
