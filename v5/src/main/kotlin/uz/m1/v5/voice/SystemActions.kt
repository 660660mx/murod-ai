package uz.m1.v5.voice

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import uz.m1.v5.kernel.voice.uvi.Candidate
import uz.m1.v5.kernel.voice.uvi.Calc
import uz.m1.v5.kernel.voice.uvi.Num
import uz.m1.v5.kernel.voice.uvi.TimeParse

/**
 * Telefon tizimi amallari (Pegasus "sys.*" buyruqlari). Faqat Android ruxsat bergan yo'llar:
 * ochiq intentlar, tizim panellari, media tugmalari; ekran bilan ishlash — [PegasusAccessibility] orqali.
 * Har amal foydalanuvchiga aytiladigan qisqa javob qaytaradi. Imkon bo'lmasa — sababini aytadi.
 */
class SystemActions(private val ctx: Context) {
    private val audio get() = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val prefs get() = ctx.getSharedPreferences("pegasus_notes", 0)

    /** Ilova nomi → paket (ishga tushiriladigan ilovalar). Pegasus slotlari uchun. */
    fun installedApps(): Map<String, String> {
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val out = LinkedHashMap<String, String>()
        for (r in pm.queryIntentActivities(i, 0)) {
            val label = r.loadLabel(pm)?.toString()?.trim().orEmpty()
            if (label.isNotEmpty()) out[label] = r.activityInfo.packageName
        }
        // Keng tarqalgan o'zbekcha/ruscha nomlar.
        fun alias(name: String, vararg pkgs: String) { pkgs.firstOrNull { p -> out.values.contains(p) }?.let { out[name] = it } }
        alias("telegram", "org.telegram.messenger", "org.telegram.plus", "org.thunderdog.challegram")
        alias("yutub", "com.google.android.youtube"); alias("youtube", "com.google.android.youtube")
        alias("insta", "com.instagram.android"); alias("vatsap", "com.whatsapp"); alias("whatsapp", "com.whatsapp")
        alias("xarita", "com.google.android.apps.maps", "ru.yandex.yandexmaps", "ru.dublgis.dgismobile")
        alias("yandeks taksi", "ru.yandex.taxi", "com.yandex.go.taxi"); alias("klik", "air.com.ssdsoftwaresolutions.clickuz", "uz.click.evo")
        alias("payme", "uz.dida.payme"); alias("pley market", "com.android.vending"); alias("play market", "com.android.vending")
        alias("xrom", "com.android.chrome"); alias("chrome", "com.android.chrome")
        return out
    }

    /** Kontakt ismi → raqam (ruxsat bo'lsa). */
    fun contacts(): Map<String, String> {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return emptyMap()
        val out = LinkedHashMap<String, String>()
        runCatching {
            ctx.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null, null)?.use { c ->
                while (c.moveToNext() && out.size < 3000) {
                    val n = c.getString(0) ?: continue; val p = c.getString(1) ?: continue
                    out.putIfAbsent(n, p)
                }
            }
        }
        return out
    }

    private fun start(i: Intent): Boolean = try {
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (_: ActivityNotFoundException) { false } catch (_: SecurityException) { false }

    fun run(c: Candidate, acc: PegasusAccessibility?): String {
        val a = c.def.action
        val slot = c.slotText.trim()
        fun needAcc(): String = "Buning uchun \"Maxsus imkoniyatlar\"da Pegasus'ni yoqing. Pegasus markazida \"Yoqish\" tugmasi bor."
        if (a.startsWith("sys.nav.") || a.startsWith("sys.screen.") || a.startsWith("sys.cursor.") ||
            a.startsWith("sys.labels.") || a == "sys.grid.show" || a.startsWith("sys.edit.")) {
            return acc?.run(c) ?: needAcc()
        }
        return when (a) {
            // ---------- Qurilma ----------
            "sys.torch.on", "sys.torch.off" -> torch(a.endsWith("on"))
            "sys.volume.max" -> { val m = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC); audio.setStreamVolume(AudioManager.STREAM_MUSIC, m, AudioManager.FLAG_SHOW_UI); "Ovoz eng balandda." }
            "sys.volume.set" -> { val p = (c.number ?: 50).coerceIn(0, 100); val m = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC); audio.setStreamVolume(AudioManager.STREAM_MUSIC, m * p / 100, AudioManager.FLAG_SHOW_UI); "Ovoz $p foiz." }
            "VOLUME_UP" -> { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI); "Ovoz balandlatildi." }
            "VOLUME_DOWN" -> { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI); "Ovoz pasaytirildi." }
            "MUTE" -> { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI); "Ovoz o'chirildi." }
            "sys.ringer.vibrate" -> { runCatching { audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE }; "Tebranish rejimi." }
            "sys.ringer.normal" -> { runCatching { audio.ringerMode = AudioManager.RINGER_MODE_NORMAL }; "Qo'ng'iroq ovozi yoqildi." }
            "sys.ringer.silent" -> {
                val nm = ctx.getSystemService(NotificationManager::class.java)
                if (!nm.isNotificationPolicyAccessGranted) { start(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); "Avval \"Bezovta qilmang\" ruxsatini bering." }
                else { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY); "Bezovta qilmang rejimi yoqildi." }
            }
            "sys.panel.volume" -> { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI); "Ovoz paneli." }
            "sys.panel.wifi" -> panel(Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS, "Wi-Fi paneli. Android ilovaga Wi-Fi'ni o'zi yoqishga ruxsat bermaydi, bir bosing.")
            "sys.panel.internet" -> panel(Settings.Panel.ACTION_INTERNET_CONNECTIVITY, Settings.ACTION_WIRELESS_SETTINGS, "Internet paneli.")
            "sys.panel.nfc" -> panel(Settings.Panel.ACTION_NFC, Settings.ACTION_NFC_SETTINGS, "NFC paneli.")
            "sys.panel.bluetooth" -> if (start(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))) "Bluetooth sozlamasi." else "Ochilmadi."
            "sys.brightness.up", "sys.brightness.down", "sys.brightness.set" -> brightness(a, c.number)
            "sys.rotate.toggle" -> if (!Settings.System.canWrite(ctx)) askWrite() else {
                val on = Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
                Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (on) 0 else 1)
                if (on) "Avtoburilish o'chirildi." else "Avtoburilish yoqildi."
            }
            "sys.settings" -> settings(c.def.arg, c.def.title)

            // ---------- Ma'lumot ----------
            "sys.info.battery" -> {
                val bm = ctx.getSystemService(BatteryManager::class.java)
                val p = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                "Batareya $p foiz" + if (bm.isCharging) ", quvvatlanmoqda." else "."
            }
            "sys.info.network" -> {
                val cm = ctx.getSystemService(ConnectivityManager::class.java)
                val cap = cm.getNetworkCapabilities(cm.activeNetwork)
                when {
                    cap == null -> "Internet yo'q."
                    cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi orqali ulangan."
                    cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobil internet orqali ulangan."
                    else -> "Internet bor."
                }
            }
            "sys.info.storage" -> {
                val s = StatFs(ctx.filesDir.absolutePath)
                "Bo'sh joy ${"%.1f".format(s.availableBytes / 1e9).replace('.', ',')} gigabayt, jami ${(s.totalBytes / 1e9).toInt()}."
            }
            "sys.info.day" -> uz.m1.v5.kernel.voice.Replies.date()
            "sys.weather" -> { web("https://www.google.com/search?q=" + Uri.encode("ob-havo")); "Ob-havoni ochdim." }
            "calc" -> Calc.eval(slot)?.let { "Javob: ${Num.say(it)}." } ?: "Hisoblay olmadim. Masalan: \"12 ga 7 ni qo'sh\"."

            // ---------- Ilovalar ----------
            "sys.app.open" -> c.slotValue?.let { pkg ->
                val i = ctx.packageManager.getLaunchIntentForPackage(pkg)
                if (i != null && start(i)) "${appName(pkg)} ochildi." else "Ochib bo'lmadi."
            } ?: "\"$slot\" degan ilova topilmadi."
            "sys.app.info" -> c.slotValue?.let { start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", it, null))); "${appName(it)} sozlamalari." } ?: "Ilova topilmadi."
            "sys.app.uninstall" -> c.slotValue?.let { start(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", it, null))); "O'chirish oynasi ochildi, tasdiqlang." } ?: "Ilova topilmadi."
            "sys.app.store" -> { if (!start(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + Uri.encode(slot))))) web("https://play.google.com/store/search?q=" + Uri.encode(slot)); "Do'konda qidiryapman: $slot." }
            "sys.app.camera" -> ok(start(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)), "Kamera ochildi.")
            "sys.app.video" -> ok(start(Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA)), "Video kamera ochildi.")
            "sys.app.gallery" -> ok(start(Intent(Intent.ACTION_VIEW).setType("image/*")) || start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY)), "Galereya.")
            "sys.app.contacts" -> ok(start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS)), "Kontaktlar.")
            "sys.app.dialer" -> ok(start(Intent(Intent.ACTION_DIAL)), "Raqam terish.")
            "sys.app.messages" -> ok(start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)), "Xabarlar.")
            "sys.app.calendar" -> ok(start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)), "Kalendar.")
            "sys.app.calculator" -> ok(start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)), "Kalkulyator.")
            "sys.app.clock" -> ok(start(Intent(AlarmClock.ACTION_SHOW_ALARMS)), "Budilniklar.")
            "sys.app.files" -> ok(start(Intent(Intent.ACTION_VIEW).setType("resource/folder")) || start(Intent(Intent.ACTION_GET_CONTENT).setType("*/*")), "Fayllar.")
            "sys.app.email" -> ok(start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL)), "Pochta.")
            "sys.app.music" -> {
                val i = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).putExtra(android.app.SearchManager.QUERY, slot)
                    .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                if (start(i)) "Qo'yyapman: $slot." else { web("https://m.youtube.com/results?search_query=" + Uri.encode(slot)); "YouTube'da: $slot." }
            }
            "sys.app.youtube" -> { web("https://m.youtube.com/results?search_query=" + Uri.encode(slot)); "YouTube'da qidiryapman: $slot." }

            // ---------- Aloqa ----------
            "sys.call.contact" -> c.slotValue?.let { start(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(it)))); "$slot raqami terildi, yashil tugmani bosing." }
                ?: if (contacts().isEmpty()) "Kontaktlarga ruxsat bering: Pegasus markazida \"Kontaktlar\"." else "\"$slot\" kontaktlarda topilmadi."
            "sys.call.number" -> { val num = slot.filter { it.isDigit() || it == '+' }.ifEmpty { c.number?.toString().orEmpty() }
                start(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num"))); "$num terildi." }
            "sys.sms.contact" -> c.slotValue?.let { start(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(it)))); "$slot uchun xabar oynasi ochildi." } ?: "Kontakt topilmadi."
            "sys.share.text" -> { start(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, slot), "Ulashish")); "Kimga yuborasiz?" }

            // ---------- Vaqt ----------
            "sys.alarm.set" -> TimeParse.clock(slot)?.let { t ->
                val ok = start(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, t.hour).putExtra(AlarmClock.EXTRA_MINUTES, t.minute)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, true).putExtra(AlarmClock.EXTRA_MESSAGE, "Pegasus"))
                if (ok) "Budilnik soat %d:%02d ga qo'yildi.".format(t.hour, t.minute) else "Soat ilovasi topilmadi."
            } ?: "Qaysi soatga? Masalan: \"soat 7 ga budilnik qo'y\"."
            "sys.timer.set" -> TimeParse.duration(slot)?.let { s ->
                val ok = start(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, s).putExtra(AlarmClock.EXTRA_SKIP_UI, true).putExtra(AlarmClock.EXTRA_MESSAGE, "Pegasus"))
                if (ok) "Taymer ${humanDuration(s)} ga qo'yildi." else "Soat ilovasi topilmadi."
            } ?: "Qancha vaqtga? Masalan: \"10 daqiqaga taymer\"."
            "sys.reminder.set" -> reminder(slot)
            "sys.reminder.list", "sys.note.read" -> notes(a == "sys.reminder.list")
            "sys.note.add" -> { addNote("q", slot); "Yozib qo'ydim: $slot." }
            "sys.calendar.add" -> { start(Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE, slot)); "Kalendarga qo'shish oynasi." }

            // ---------- Xarita ----------
            "sys.map.search" -> { start(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(slot)))) || web("https://www.openstreetmap.org/search?query=" + Uri.encode(slot)); "Xaritada: $slot." }
            "sys.map.navigate" -> {
                val ok = start(Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(slot)))) ||
                    start(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(slot))))
                if (ok) "$slot ga yo'l." else { web("https://www.openstreetmap.org/search?query=" + Uri.encode(slot)); "Xarita ilovasi yo'q, saytda ochdim." }
            }
            "sys.map.nearby" -> { start(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(slot)))); "Yaqin atrofdagi: $slot." }
            "sys.map.where" -> { start(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?z=17"))); "Xaritada joylashuvingiz." }

            else -> "Bu buyruq hali bajarilmaydi."
        }
    }

    private fun ok(b: Boolean, s: String) = if (b) s else "Telefonda bunga mos ilova topilmadi."

    private fun web(url: String): Boolean = start(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    private fun appName(pkg: String) = runCatching { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)

    private fun panel(action: String, fallback: String, msg: String): String {
        val ok = if (Build.VERSION.SDK_INT >= 29) start(Intent(action)) else false
        return if (ok || start(Intent(fallback))) msg else "Ochib bo'lmadi."
    }

    private fun torch(on: Boolean): String {
        val cm = ctx.getSystemService(CameraManager::class.java)
        val id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            ?: return "Bu telefonda chiroq yo'q."
        return try { cm.setTorchMode(id, on); if (on) "Chiroq yondi." else "Chiroq o'chdi." }
        catch (e: Exception) { "Chiroq band (kamera ishlayapti)." }
    }

    private fun askWrite(): String {
        start(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + ctx.packageName)))
        return "Bir marta \"Tizim sozlamalarini o'zgartirish\" ruxsatini bering, keyin yana ayting."
    }

    private fun brightness(a: String, n: Int?): String {
        if (!Settings.System.canWrite(ctx)) return askWrite()
        val cr = ctx.contentResolver
        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        val cur = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128)
        val v = when (a) {
            "sys.brightness.up" -> (cur + 50).coerceAtMost(255)
            "sys.brightness.down" -> (cur - 50).coerceAtLeast(5)
            else -> ((n ?: 50).coerceIn(1, 100) * 255 / 100)
        }
        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, v)
        return "Yorqinlik ${v * 100 / 255} foiz."
    }

    private fun settings(key: String, title: String): String {
        val action = when (key) {
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Intent.ACTION_POWER_USAGE_SUMMARY
            "storage" -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
            "apps" -> Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS
            "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            "security" -> Settings.ACTION_SECURITY_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "language" -> Settings.ACTION_LOCALE_SETTINGS
            "date" -> Settings.ACTION_DATE_SETTINGS
            "developer" -> Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
            "about" -> Settings.ACTION_DEVICE_INFO_SETTINGS
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "data" -> Settings.ACTION_DATA_ROAMING_SETTINGS
            "airplane" -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
            "notifications" -> Settings.ACTION_APP_NOTIFICATION_SETTINGS
            "privacy" -> Settings.ACTION_PRIVACY_SETTINGS
            "accounts" -> Settings.ACTION_SYNC_SETTINGS
            "hotspot" -> "android.settings.TETHER_SETTINGS"
            "vpn" -> Settings.ACTION_VPN_SETTINGS
            "cast" -> Settings.ACTION_CAST_SETTINGS
            "keyboard" -> Settings.ACTION_INPUT_METHOD_SETTINGS
            "dnd" -> Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS
            "night" -> Settings.ACTION_DISPLAY_SETTINGS
            "usage" -> "android.settings.USAGE_ACCESS_SETTINGS"
            "sync" -> Settings.ACTION_SYNC_SETTINGS
            "print" -> Settings.ACTION_PRINT_SETTINGS
            "overlay" -> Settings.ACTION_MANAGE_OVERLAY_PERMISSION
            else -> Settings.ACTION_SETTINGS
        }
        val i = Intent(action)
        if (key == "notifications") i.putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
        return if (start(i) || start(Intent(Settings.ACTION_SETTINGS))) "$title." else "Sozlamalar ochilmadi."
    }

    private fun reminder(text: String): String {
        val secs = TimeParse.duration(text)
        val what = TimeParse.reminderText(text).ifBlank { "eslatma" }
        if (secs != null && secs > 0) {
            addNote("e", "$what (${humanDuration(secs)} dan keyin)")
            val ok = start(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, secs)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true).putExtra(AlarmClock.EXTRA_MESSAGE, what))
            return if (ok) "${humanDuration(secs)} dan keyin eslataman: $what." else "Soat ilovasi topilmadi."
        }
        TimeParse.clock(text)?.let { t ->
            addNote("e", "$what (soat %d:%02d)".format(t.hour, t.minute))
            val ok = start(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, t.hour).putExtra(AlarmClock.EXTRA_MINUTES, t.minute)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true).putExtra(AlarmClock.EXTRA_MESSAGE, what))
            return if (ok) "Soat %d:%02d da eslataman: %s.".format(t.hour, t.minute, what) else "Soat ilovasi topilmadi."
        }
        addNote("e", what)
        return "Yozib qo'ydim: $what. Vaqtini aytsangiz, signal ham qo'yaman."
    }

    private fun addNote(kind: String, text: String) {
        val arr = prefs.getStringSet("list", emptySet())!!.toMutableSet()
        arr += "${System.currentTimeMillis()}|$kind|$text"
        prefs.edit().putStringSet("list", arr).apply()
    }

    private fun notes(reminders: Boolean): String {
        val items = prefs.getStringSet("list", emptySet())!!.mapNotNull { s ->
            val p = s.split('|', limit = 3); if (p.size < 3) null else Triple(p[0].toLongOrNull() ?: 0L, p[1], p[2])
        }.filter { it.second == (if (reminders) "e" else "q") }.sortedByDescending { it.first }.take(5)
        if (items.isEmpty()) return if (reminders) "Eslatmalar yo'q." else "Qaydlar yo'q."
        return items.joinToString(". ") { it.third } + "."
    }

    fun humanDuration(s: Int): String {
        val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
        return listOfNotNull(h.takeIf { it > 0 }?.let { "$it soat" }, m.takeIf { it > 0 }?.let { "$it daqiqa" }, sec.takeIf { it > 0 }?.let { "$it soniya" })
            .joinToString(" ").ifEmpty { "0 soniya" }
    }

    /** Media tugmasi (boshqa ilova ochiq bo'lganda pauza/davom/keyingi). */
    fun mediaKey(code: Int): Boolean {
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        return true
    }
}
