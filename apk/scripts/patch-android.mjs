// "npx cap add android" dan keyin: ruxsatlar, to'liq ekran, havolalar, doimiy imzo, versiya
import { readFileSync as r, writeFileSync as w, copyFileSync } from "node:fs";
const host = new URL(JSON.parse(r("sozlama.json", "utf8")).server).host, n = process.env.BUILD_NUMBER || "1", M = "android/app/src/main/";
const alm = (f, L) => { let s = r(f, "utf8"); for (const [a, b] of L) { if (!a.test(s)) throw new Error(f + ": topilmadi " + a); s = s.replace(a, b); } w(f, s); };
w(M + "java/uz/murod/stoltennisi/MainActivity.java", `package uz.murod.stoltennisi;

import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams p = getWindow().getAttributes();
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(p);
        }
        getBridge().getWebView().getSettings().setMediaPlaybackRequiresUserGesture(false);
        toliqEkran();
    }

    @Override
    public void onWindowFocusChanged(boolean bor) {
        super.onWindowFocusChanged(bor);
        if (bor) toliqEkran();
    }

    private void toliqEkran() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }
}
`);
copyFileSync("kalit/debug.keystore", "android/app/debug.keystore"); // bir xil imzo: yangi APK eskisining ustiga o'rnatiladi
alm("android/variables.gradle", [[/minSdkVersion\s*=\s*\d+/, "minSdkVersion = 24"]]);
alm("android/app/build.gradle", [[/versionCode \d+/, "versionCode " + n], [/versionName "[^"]*"/, `versionName "1.0.${n}"`],
  [/\n\s*buildTypes \{/, `\n    signingConfigs {\n        debug {\n            storeFile file("debug.keystore")\n            storePassword "android"\n            keyAlias "androiddebugkey"\n            keyPassword "android"\n        }\n    }$&`]]);
const U = (p) => `    <uses-permission android:name="android.permission.${p}" />\n`;
alm(M + "AndroidManifest.xml", [[/<application/, '<application\n        android:largeHeap="true"'], [/android:allowBackup="true"/, 'android:allowBackup="false"'],
  [/<\/intent-filter>/, `$&\n            <intent-filter android:autoVerify="true">\n                <action android:name="android.intent.action.VIEW" />\n                <category android:name="android.intent.category.DEFAULT" />\n                <category android:name="android.intent.category.BROWSABLE" />\n                <data android:scheme="https" android:host="${host}" />\n            </intent-filter>`],
  [/<\/manifest>/, ["CAMERA", "VIBRATE", "ACCESS_NETWORK_STATE"].map(U).join("") + '    <uses-feature android:name="android.hardware.camera" android:required="false" />\n    <uses-feature android:name="android.hardware.camera.front" android:required="false" />\n$&']]);
console.log("Android sozlandi, versiya 1.0." + n + ", havola " + host);
