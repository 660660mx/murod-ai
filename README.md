# Murod AI — Offline-first gibrid AI (Android)

Kotlin + Jetpack Compose (Material 3) ilovasi. Asosiy g'oya: **internet bo'lmasa ham ishlaydi** (telefon ichidagi LLM),
internet bo'lsa — ixtiyoriy onlayn provayder bilan kuchaytiriladi.

## Hozirgi holat (v0.1.0 — MVP)

| Qism | Holat |
|---|---|
| Chat UI (streaming, to'xtatish, tarix saqlash) | ✅ yozilgan |
| Umumiy `LlmRuntime` API | ✅ |
| LiteRT-LM lokal runtime (`.litertlm`, CPU/GPU, GPU→CPU fallback) | ✅ yozilgan, qurilmada sinalishi kerak |
| llama.cpp (GGUF) runtime | ⏳ 2-bosqich (NDK/JNI) |
| Model menejeri (import, SHA-256, atomik o'rnatish, joy tekshiruvi, o'chirish) | ✅ |
| Onlayn provayder (OpenAI-mos API, streaming SSE) | ✅ |
| Orkestrator (intent → marshrut: lokal/onlayn, resurs bosimi) | ✅ + unit-testlar |
| API kalitni Android Keystore bilan shifrlash | ✅ |
| Tizim monitori (RAM, batareya, harorat, internet, SoC) | ✅ |
| Ovoz, OCR, kamera tarjimon, xotira grafi, Code Studio | ⏳ keyingi bosqichlar (`docs/ROADMAP.md`) |

> NPU (Hexagon) tezlatish **e'lon qilinmaydi**: u qurilmada sinovdan o'tmaguncha.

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
