#!/usr/bin/env bash
# Android loyihasiga bildirishnoma ruxsatlari va versiya raqamini qo‘shadi.
set -e
M=android/app/src/main/AndroidManifest.xml
add() {
  grep -q "$1" "$M" || sed -i "s#</manifest>#    <uses-permission android:name=\"$1\" />\n</manifest>#" "$M"
}
add android.permission.POST_NOTIFICATIONS
add android.permission.SCHEDULE_EXACT_ALARM
add android.permission.RECEIVE_BOOT_COMPLETED
add android.permission.VIBRATE
add android.permission.WAKE_LOCK

G=android/app/build.gradle
VC=${BUILD_NUMBER:-1}
sed -i "s/versionCode [0-9]*/versionCode $VC/" "$G"
sed -i "s/versionName \"[^\"]*\"/versionName \"2.0.$VC\"/" "$G"
echo "Ruxsatlar qo‘shildi, versiya 2.0.$VC"
