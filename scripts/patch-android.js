const fs = require('fs'), m = 'android/app/src/main/AndroidManifest.xml', b = 'android/app/build.gradle';
let x = fs.readFileSync(m, 'utf8');
if (!x.includes('android.permission.VIBRATE')) x = x.replace('</manifest>', '    <uses-permission android:name="android.permission.VIBRATE" />\n</manifest>');
if (!x.includes('android:screenOrientation')) x = x.replace('android:name=".MainActivity"', 'android:name=".MainActivity"\n            android:screenOrientation="portrait"');
fs.writeFileSync(m, x);
let g = fs.readFileSync(b, 'utf8'); const n = parseInt(process.env.BUILD_NUMBER || '1', 10) || 1;
g = g.replace(/versionCode \d+/, 'versionCode ' + n).replace(/versionName "[^"]*"/, 'versionName "0.1.' + n + '"'); fs.writeFileSync(b, g);
console.log('manifest va versiya tayyor:', n);
