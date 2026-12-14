# MUROD BUILD ULTIMATE X — 1-bosqich: texnik audit

Sana: 2026-12-14 · Asos: `murod-ai` reposi, `main` (d026fb7, Murod AI 1.0) · Ish shoxobchasi: `build-ultimate-x`

## 1. Nima tekshirildi

60 ta Kotlin fayl (~6 900 qator), Gradle/Codemagic sozlamalari, `llama` NDK moduli, 5 ta test fayli (58 test), hujjatlar.
Mavjud funksiyalarning hech biri o'chirilmadi — Build X ular ustiga qurilmoqda.

## 2. Ishlayotgan qismlar (qayta ishlatiladi)

| Modul | Holati | Build X'da roli |
|---|---|---|
| `engine/` EngineHub, RemoteEngine (kalitlar puli, SSE), LlamaEngine (GGUF), LiteRtEngine | Ishlaydi, Codemagic'da yig'iladi | Lokal model + eski chat yo'li saqlanadi |
| `core/SecretStore` (Keystore AES-256-GCM) | Ishlaydi | Model markazi kalitlari shu yerda |
| `core/DeviceMonitor` (RAM, heap, batareya, harorat, tarmoq) | Haqiqiy o'lchov | Dashboard telemetriyasi asosi |
| `agent/` AgentRunner, 13 asbob, AgentProfiles | Ishlaydi | Kelajakda Agent Factory asosi |
| `knowledge/` SQLite FTS, RSS o'rganish | Ishlaydi | Tadqiqot / loyiha xotirasi asosi |
| `lab/` HTML/CSS/JS loyihalar, sandbox, ZIP eksport | Ishlaydi | Web Studio va Preview asosi |
| `ui/screens/BrowserScreen` (WebView) | Oddiy brauzer | AI Agent Browser shu yerdan kengayadi |

## 3. Aniqlangan kamchiliklar (master prompt talablariga nisbatan)

1. **Provayderlar faqat OpenAI-mos formatda.** Anthropic va Gemini OpenAI-shlyuz orqali ulangan, maxsus HTTP API qo'shib bo'lmaydi. → *Tuzatildi*: `buildx/ai` — 4 protokol adapteri (OpenAI, Anthropic Messages, Gemini generateContent, maxsus shablon).
2. **Model imkoniyatlari profili yo'q** — router faqat "lokal yoki onlayn" tanlaydi. → *Tuzatildi*: `ModelProfile` + `ModelRouter` (imkoniyat + o'lchangan muvaffaqiyat/kechikish).
3. **Chaqiriqlar o'lchanmaydi** (kechikish, token, xato, zaxira). → *Tuzatildi*: `ModelStats`, circuit breaker.
4. **Yagona hodisalar tizimi yo'q** — xatolar faqat `lastError` matnida. → *Tuzatildi*: `EventBus` (sirlarni avtomatik yashiradi).
5. **Vazifalar holati va dalil yo'q.** → *Tuzatildi*: `TaskLedger` (11 holat, dalilsiz "Tasdiqlandi" taqiqlangan, og'irlikli progress).
6. **Crash qayd etilmaydi.** → *Tuzatildi*: `CrashRecorder`.
7. **Jonli dashboard yo'q.** → *Tuzatildi*: «Boshqaruv markazi» ekrani.
8. Qo'lda DI (`AppGraph`) — hozircha yetarli; Hilt'ga o'tish keyingi bosqichda (risk: katta refaktor).
9. Lokal (127.0.0.1) AI serverlarga ulanib bo'lmasdi — cleartext butunlay yopiq edi. → *Tuzatildi*: faqat `127.0.0.1`/`localhost` uchun ruxsat (Termux'dagi Ollama).

## 4. Muhit cheklovlari (halol)

- Bu sessiyada Android SDK yo'q va tarmoq yopiq: to'liq APK bu yerda yig'ilmaydi. Sof Kotlin yadro (hodisalar, daftar,
  adapterlar, router, skorlar, tavsiyalar) Kotlin 2.0 kompilyatori bilan kompilyatsiya qilindi va **25 ta yangi test o'tdi**.
  Android/Compose qismlari (dashboard, model markazi, telemetriya) **Codemagic build'ida tekshiriladi**.
- Android 8+ `/proc/stat`'ni yopgan: umumiy CPU yuklanishi o'lchanmaydi, faqat ilova jarayonining CPU ulushi ko'rsatiladi.
- Brauzer agenti, build/test markazi metrikalari hali ulanmagan — dashboard ularni «Mavjud emas» deb ko'rsatadi.
