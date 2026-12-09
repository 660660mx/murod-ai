# Murod AI — Offline-first gibrid AI (Android)

Kotlin + Jetpack Compose (Material 3) ilovasi. Asosiy g'oya: **internet bo'lmasa ham ishlaydi** (telefon ichidagi LLM),
internet bo'lsa — ixtiyoriy onlayn provayder bilan kuchaytiriladi.

## Hozirgi holat (v0.2.0)

| Bo'lim | Imkoniyatlar |
|---|---|
| **Chat** | Bir nechta suhbat (yon menyu), streaming, to'xtatish, kod bloklari + nusxalash, javobni ovoz chiqarib o'qish |
| **Xotira** | "eslab qol: ...", "mening ismim ...", "men ... ishlayman" kabi faktlarni avtomatik o'rganadi; mosini har savolga qo'shadi; ko'rish/tahrirlash/o'chirish/eksport |
| **Ovoz** | Qo'lsiz ovozli suhbat (STT → AI → TTS → yana tinglash), kamera rasmini kontekst sifatida qo'shish |
| **Tarjimon** | Matn va ovoz, 9 til, ikki tomonlama suhbat rejimi, tarjimani o'qib berish |
| **Studiya · Ko'rish/OCR** | Kamera yoki galereyadan: matnni o'qish (ML Kit, offlayn), obyektlarni aniqlash, AI tasvirlashi, tarjima, xulosa |
| **Studiya · Foto** | 7 filtr, yorqinlik/kontrast/to'yinganlik, aylantirish, ko'zgu, rasmga yozuv, galereyaga saqlash |
| **Studiya · GIF/Video** | Rasmlardan animatsion GIF (o'z kodlovchimiz) va MP4 video (MediaCodec H.264) |
| **Lab** | HTML/CSS/JS muharriri (qator raqamlari), xavfsiz WebView sandbox'da ishga tushirish, konsol, JS REPL, shablonlar (Ilon o'yini, vazifalar, kalkulyator), AI bilan ilova/o'yin yaratish va xatolarni tuzatish, saqlash, ZIP eksport |
| **Modellar** | LiteRT-LM (.litertlm) import, SHA-256, GPU→CPU fallback; onlayn OpenAI-mos provayder (ixtiyoriy) |
| **Tizim** | RAM, batareya, harorat, internet, protsessor monitoringi; resurs bosimida onlaynga o'tish |

**Hozircha yo'q (halol):** noldan rasm/video yaratuvchi diffuziya AI, AI bilan jonli video konferensiya
(o'rniga ovozli suhbat + kamera rasmi), GGUF/llama.cpp, Python bajarish, kirill OCR.

**Tekshiruv:** 35 ta unit-test (marshrutlash, intent, SSE, prompt, xotira, Lab, GIF kodlovchi — GIF fayl qayta o'qib
tekshiriladi). UI va Android kodi Compose 1.8 + Android 16 API'lariga qarshi kompilyatsiya qilib tekshirilgan.
To'liq APK build Codemagic'da.

## Model haqida muhim

Model fayllari (1–5 GB) **APK ichiga joylanmaydi** va GitHub'ga yuklanmaydi (`.gitignore`).
Ilovani o'rnatgach: Hugging Face'dagi `litert-community` sahifasidan `.litertlm` model yuklab oling
(masalan Gemma 3n E2B/E4B yoki yangiroq Gemma `.litertlm` varianti; ba'zilari litsenziyani qabul qilishni talab qiladi),
so'ng ilovada **Modellar → Model import qilish** tugmasini bosing.

---

## 1-qadam: GitHub'ga yuklash

1. https://github.com/new — yangi repo yarating, nomi masalan `murod-ai` (Private bo'lishi mumkin). README qo'shmang.
2. Kompyuterda (Git o'rnatilgan bo'lsa) zip'ni oching va papka ichida:
   ```bash
   git init
   git add .
   git commit -m "Murod AI v0.1.0"
   git branch -M main
   git remote add origin https://github.com/<LOGIN>/murod-ai.git
   git push -u origin main
   ```
   **Faqat telefon bo'lsa:** GitHub sahifasida *Add file → Upload files* orqali barcha fayl va papkalarni yuklang
   (`gradle/wrapper/gradle-wrapper.jar` fayli ham albatta yuklanishi kerak).

## 2-qadam: Codemagic'da APK olish

1. https://codemagic.io ga kiring → **Sign up with GitHub**.
2. **Add application** → GitHub → `murod-ai` repo'ni tanlang → loyiha turi: **Android** (yoki "Other").
3. Codemagic `codemagic.yaml` faylini o'zi topadi. **Start new build** → workflow: **Murod AI - Debug APK (LiteRT-LM bilan)**.
4. Build tugagach (≈5–10 daqiqa) **Artifacts** bo'limidan `app-debug.apk` ni yuklab oling.
5. Telefonda APK'ni oching → "Noma'lum manbalardan o'rnatish"ga ruxsat bering → o'rnating.

Har safar `main` branch'ga push qilsangiz, Codemagic avtomatik yangi APK yasaydi.

### Agar build xato bersa
- **LiteRT-LM bilan bog'liq xato** (masalan `com.google.ai.edge.litertlm` topilmadi yoki Kotlin versiya xatosi):
  **Murod AI - Debug APK (faqat onlayn, zaxira)** workflow'ini ishga tushiring — ilova lokal runtime'siz yig'iladi.
  Yoki `gradle.properties` da `murod.litert=false` qiling. Xato log'ini menga yuboring — tuzataman.
- Muvaffaqiyatli build log'ida "LiteRT-LM aniq versiyasi" qadamidagi versiyani `gradle/libs.versions.toml` dagi
  `litertlm = "latest.release"` o'rniga yozib qo'ying (takrorlanadigan build uchun).

## Loyiha tuzilishi

```
app/src/main/java/com/murodai/app/
├── ai/runtime/        LlmRuntime API (umumiy shartnoma)
├── ai/provider/       Onlayn OpenAI-mos provayder + SSE parser
├── ai/orchestrator/   IntentDetector, RoutingPolicy, AiOrchestrator
├── ai/model/          ModelManager (import, SHA-256, atomik o'rnatish)
├── core/security/     SecretStore (Android Keystore AES-GCM)
├── core/settings/     DataStore sozlamalari
├── core/system/       DeviceMonitor (RAM, batareya, harorat, tarmoq)
├── data/              Chat tarixi (lokal JSON)
└── ui/                Compose ekranlar: Chat, Modellar, Holat, Sozlamalar
app/src/litert/        LiteRT-LM adapteri (murod.litert=true)
app/src/nolitert/      Lokal runtime'siz variant (murod.litert=false)
```

Lokal tekshirish (Android Studio yoki SDK bor kompyuterda): `./gradlew testDebugUnitTest assembleDebug`
