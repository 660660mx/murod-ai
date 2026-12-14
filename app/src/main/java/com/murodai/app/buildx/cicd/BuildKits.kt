package com.murodai.app.buildx.cicd

import org.json.JSONArray
import org.json.JSONObject

data class CmArtifact(val name: String, val url: String, val sizeBytes: Long, val type: String)
data class CmBuild(val id: String, val status: String, val workflowId: String, val branch: String, val artifacts: List<CmArtifact>, val startedAt: String?, val finishedAt: String?) {
    val finished get() = status in setOf("finished", "failed", "canceled", "timeout", "skipped", "warning")
    val succeeded get() = status == "finished"
}
data class CmApp(val id: String, val name: String)

/** Codemagic REST API javoblari (https://api.codemagic.io) — sof funksiyalar. */
object CodemagicJson {
    fun startBody(appId: String, workflowId: String, branch: String): String =
        JSONObject().put("appId", appId).put("workflowId", workflowId).put("branch", branch).toString()

    fun buildId(json: String): String = JSONObject(json).optString("buildId").ifBlank { throw IllegalStateException("buildId yo'q: ${json.take(200)}") }

    fun build(json: String): CmBuild {
        val root = JSONObject(json)
        val b = root.optJSONObject("build") ?: root
        val arts = (b.optJSONArray("artefacts") ?: b.optJSONArray("artifacts") ?: JSONArray()).let { a ->
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
                CmArtifact(it.optString("name"), it.optString("url"), it.optLong("size"), it.optString("type"))
            }
        }
        return CmBuild(
            b.optString("_id").ifBlank { b.optString("id") }, b.optString("status"), b.optString("workflowId"),
            b.optString("branch"), arts, b.optString("startedAt").takeIf { it.isNotBlank() && it != "null" },
            b.optString("finishedAt").takeIf { it.isNotBlank() && it != "null" },
        )
    }

    fun apps(json: String): List<CmApp> {
        val a = JSONObject(json).optJSONArray("applications") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { CmApp(it.optString("_id"), it.optString("appName")) }
    }

    fun statusTitle(s: String) = when (s) {
        "queued" -> "Navbatda"; "preparing" -> "Tayyorlanmoqda"; "fetching" -> "Kod olinmoqda"; "building" -> "Yig'ilmoqda"
        "testing" -> "Sinovda"; "publishing" -> "Nashr qilinmoqda"; "finishing" -> "Yakunlanmoqda"; "finished" -> "✅ Muvaffaqiyatli"
        "failed" -> "❌ Xato"; "canceled" -> "Bekor qilindi"; "timeout" -> "Vaqt tugadi"; else -> s
    }
}

/**
 * Loyiha turiga mos build fayllari generatori. Codemagic bepul tarifi faqat mac_mini_m2'da ishlaydi;
 * macOS'da BSD sed bor — skriptlar Node'da yoziladi.
 */
object BuildKits {
    fun slugId(name: String) = name.lowercase().replace(Regex("[^a-z0-9]"), "").take(30).ifBlank { "app" }

    /** Veb/PWA → Android APK (Capacitor 6). www/ ichidagi sayt ilova bo'ladi. */
    fun capacitor(appName: String, branch: String, webDir: String = "www"): Map<String, String> {
        val id = slugId(appName)
        val pkg = JSONObject().put("name", id).put("version", "1.0.0").put("private", true)
            .put("scripts", JSONObject().put("build", "echo web ready"))
            .put("dependencies", JSONObject().put("@capacitor/core", "^6.1.0").put("@capacitor/android", "^6.1.0").put("@capacitor/app", "^6.0.0"))
            .put("devDependencies", JSONObject().put("@capacitor/cli", "^6.1.0"))
        val cap = JSONObject().put("appId", "uz.murod.$id").put("appName", appName).put("webDir", webDir)
        val yaml = """
workflows:
  android-apk:
    name: $appName — Android APK
    max_build_duration: 60
    instance_type: mac_mini_m2
    environment:
      node: 20
      java: 17
    triggering:
      events:
        - push
      branch_patterns:
        - pattern: $branch
          include: true
    scripts:
      - name: Paketlar
        script: npm install
      - name: Android platforma
        script: |
          if [ ! -d android ]; then npx cap add android; fi
          npx cap sync android
      - name: APK
        script: |
          cd android && chmod +x gradlew && ./gradlew assembleDebug
          cp app/build/outputs/apk/debug/app-debug.apk "app/build/outputs/apk/debug/$id-${'$'}{BUILD_NUMBER:-1}.apk"
    artifacts:
      - android/app/build/outputs/apk/debug/$id-*.apk
""".trimStart()
        return mapOf(
            "package.json" to pkg.toString(2),
            "capacitor.config.json" to cap.toString(2),
            "codemagic.yaml" to yaml,
            ".gitignore" to "node_modules/\nandroid/\n*.apk\n",
        )
    }

    /**
     * Flutter → Android APK + iOS. iOS: imzosiz (--no-codesign) build faqat kod kompilyatsiyasini tekshiradi;
     * iPhone'ga o'rnatish/TestFlight uchun Apple Developer hisobi va Codemagic'da imzolash sozlamasi shart.
     */
    fun flutter(appName: String, branch: String): Map<String, String> = mapOf(
        "codemagic.yaml" to """
workflows:
  flutter-android:
    name: $appName — Flutter APK
    instance_type: mac_mini_m2
    max_build_duration: 60
    environment:
      flutter: stable
    triggering:
      events:
        - push
      branch_patterns:
        - pattern: $branch
          include: true
    scripts:
      - flutter pub get
      - flutter build apk --debug
    artifacts:
      - build/app/outputs/flutter-apk/*.apk
  flutter-ios-check:
    name: $appName — iOS (imzosiz tekshiruv)
    instance_type: mac_mini_m2
    max_build_duration: 60
    environment:
      flutter: stable
      xcode: latest
    scripts:
      - flutter pub get
      - flutter build ios --release --no-codesign
    artifacts:
      - build/ios/iphoneos/*.app
""".trimStart(),
    )

    /** Har qanday index.html'ni iPhone/Android'ga o'rnatiladigan PWA'ga aylantiradi (Mac kerak emas). */
    fun pwa(appName: String, indexHtml: String, files: List<String>, themeColor: String = "#4f46e5"): Map<String, String> {
        val manifest = JSONObject().put("name", appName).put("short_name", appName.take(12)).put("start_url", "./").put("scope", "./")
            .put("display", "standalone").put("background_color", "#0b1020").put("theme_color", themeColor)
            .put("icons", JSONArray().put(JSONObject().put("src", "icon.svg").put("sizes", "any").put("type", "image/svg+xml").put("purpose", "any maskable")))
        val cacheList = (listOf("./", "index.html", "manifest.webmanifest", "icon.svg") + files.filter { f ->
            f != "sw.js" && !f.contains('/') && f.substringAfterLast('.') in setOf("html", "css", "js", "svg", "png", "jpg", "webp", "json", "woff2")
        }).distinct()
        val sw = """
const CACHE = '${slugId(appName)}-v' + ${System.currentTimeMillis() / 1000};
const ASSETS = ${JSONArray(cacheList)};
self.addEventListener('install', e => { e.waitUntil(caches.open(CACHE).then(c => c.addAll(ASSETS)).then(() => self.skipWaiting())); });
self.addEventListener('activate', e => { e.waitUntil(caches.keys().then(ks => Promise.all(ks.filter(k => k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim())); });
self.addEventListener('fetch', e => {
  if (e.request.method !== 'GET') return;
  e.respondWith(caches.match(e.request).then(r => r || fetch(e.request).then(resp => {
    const copy = resp.clone(); if (resp.ok && new URL(e.request.url).origin === location.origin) caches.open(CACHE).then(c => c.put(e.request, copy)); return resp;
  }).catch(() => caches.match('index.html'))));
});
""".trimStart()
        val icon = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512"><rect width="512" height="512" rx="112" fill="$themeColor"/><text x="256" y="330" font-size="260" text-anchor="middle" fill="#fff" font-family="sans-serif" font-weight="700">${appName.take(1).uppercase()}</text></svg>"""
        return mapOf(
            "manifest.webmanifest" to manifest.toString(2),
            "sw.js" to sw,
            "icon.svg" to icon,
            "index.html" to injectPwa(indexHtml, appName, themeColor),
        )
    }

    fun injectPwa(html: String, appName: String, themeColor: String): String {
        if (html.contains("manifest.webmanifest")) return html
        val head = """
<link rel="manifest" href="manifest.webmanifest">
<meta name="theme-color" content="$themeColor">
<meta name="apple-mobile-web-app-capable" content="yes">
<meta name="apple-mobile-web-app-title" content="$appName">
<link rel="apple-touch-icon" href="icon.svg">
"""
        val reg = "\n<script>if('serviceWorker' in navigator){navigator.serviceWorker.register('sw.js');}</script>\n"
        var out = if (Regex("(?i)</head>").containsMatchIn(html)) html.replaceFirst(Regex("(?i)</head>"), Regex.escapeReplacement(head + "</head>")) else head + html
        out = if (Regex("(?i)</body>").containsMatchIn(out)) out.replaceFirst(Regex("(?i)</body>"), Regex.escapeReplacement("$reg</body>")) else out + reg
        return out
    }

    /** Godot 4 boshlang'ich 2D loyihasi: telefondagi Godot muharririda ochiladi va eksport qilinadi. */
    fun godot(appName: String): Map<String, String> = mapOf(
        "project.godot" to """
; Godot 4 loyiha fayli
config_version=5

[application]
config/name="$appName"
run/main_scene="res://main.tscn"
config/features=PackedStringArray("4.3", "Mobile")

[display]
window/size/viewport_width=720
window/size/viewport_height=1280
window/stretch/mode="canvas_items"
window/handheld/orientation=1

[input_devices]
pointing/emulate_touch_from_mouse=true

[rendering]
renderer/rendering_method="mobile"
""".trimStart(),
        "main.tscn" to """
[gd_scene load_steps=2 format=3]

[ext_resource type="Script" path="res://scripts/main.gd" id="1"]

[node name="Main" type="Node2D"]
script = ExtResource("1")
""".trimStart(),
        "scripts/main.gd" to """
extends Node2D
## Boshlang'ich sahna: ekranga tegilgan joyga to'p uchadi. AI bu faylni o'yin mantig'i bilan almashtiradi.

var ball := Vector2(360, 640)
var target := Vector2(360, 640)

func _unhandled_input(event: InputEvent) -> void:
	if event is InputEventScreenTouch and event.pressed:
		target = event.position

func _process(delta: float) -> void:
	ball = ball.lerp(target, clamp(delta * 6.0, 0.0, 1.0))
	queue_redraw()

func _draw() -> void:
	draw_rect(Rect2(Vector2.ZERO, get_viewport_rect().size), Color("0b1020"))
	draw_circle(ball, 40.0, Color("6366f1"))
""".trimStart(),
        "README.md" to "# $appName\n\nGodot 4 loyihasi. Telefonda: Godot Editor (Android) → Import → shu papkadagi project.godot.\n",
    )
}
