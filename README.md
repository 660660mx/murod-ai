# Murod AI 1.0 — offlayn + onlayn super agent (Android)

Kotlin + Jetpack Compose (Material 3). v1.0 noldan yangi arxitekturada qayta yozilgan.

## Imkoniyatlar

| Bo'lim | Nima qiladi |
|---|---|
| **🧠 Super agent** | Asboblar bilan ishlovchi agent: internetdan qidiradi, sahifa o'qiydi, bilim bazasidan foydalanadi, boshqa AI'lardan so'raydi, hisoblaydi, ekranda chizadi, yangi agent yaratadi. Bir nechta suhbat, ovozli kiritish |
| **📚 Avto-o'rganish** | Har 6 soatda (internet bo'lsa) RSS yangiliklar va kuzatilayotgan mavzularni o'qib, ichki bazaga (SQLite FTS) saqlaydi; agent o'qigan foydali sahifalar ham saqlanadi. Offlaynda ham shu bilimdan foydalanadi |
| **⚡ AI'lar** | Offlayn: **GGUF (llama.cpp)** va **LiteRT-LM** modellari — fayldan, URL'dan yoki katalogdan o'rnatish, SHA-256. Onlayn: OpenAI, Gemini, Claude, OpenRouter, Groq, DeepSeek, Mistral, Together yoki istalgan OpenAI-mos API. Har biriga **bir nechta kalit** (limit tugasa avtomatik keyingisi) |
| **🤖 Agentlar** | O'z mutaxassis agentlaringiz: xarakter, asboblar, qaysi AI ishlatishi. Agent o'zi ham chat orqali yangi agent yarata oladi |
| **🌐 Brauzer** | Ichki brauzer: sahifani AI'ga tushuntirtirish, faktlarni ajratish, bilim bazasiga "o'rgatish". Agent ham sizga sahifa ochib beradi |
| **🖥 AI ekrani** | AI fikrini so'zsiz — rang, harakat, SVG, animatsiya, mini-o'yin bilan ko'rsatadi. Siz kayfiyat tanlaysiz — AI so'zsiz javob beradi |
| **🇬🇧 English ustoz** | Daraja testi (A1–C2), darajaga moslashgan ovozli suhbat, xatolarni tuzatish, shaxsiy darslar, so'z kartochkalari (SM-2 takrorlash), XP/streak, AI baholash va darajani yangilash |
| **🎲 O'yinlar** | X-O (3 daraja, yengilmas minimax), AI o'yin ustasi: yangi o'yin ixtiro qilish, 20 savol, topishmoq, so'z zanjiri, viktorina, interaktiv hikoya, inglizcha so'z o'yini, AI yasagan HTML o'yinlar |
| **🎙 Ovoz va tarjimon** | Qo'lsiz ovozli suhbat (STT → agent → TTS), kamera rasmi kontekst sifatida, 9 tilli tarjimon |
| **🎨 Studiya** | OCR va obyekt aniqlash (ML Kit, offlayn), foto muharrir, GIF va MP4 yaratish |
| **🧪 Laboratoriya** | HTML/CSS/JS muharrir, sandbox'da ishga tushirish, konsol, JS REPL, AI bilan ilova/o'yin yaratish va tuzatish, ZIP eksport |

## MUROD BUILD ULTIMATE X (1-bosqich, `build-ultimate-x` shoxobchasi)

- **📊 Boshqaruv markazi** — jonli dashboard: 5 ta alohida skor (formula va dalil bilan), dalilli AI tavsiyalar,
  vazifalar daftari, «Tizimni tekshirish», RAM/heap/CPU/xotira/harorat, AI chaqiriqlari statistikasi, hodisalar jurnali.
- **🧬 Model markazi** — istalgan provayder: OpenAI-mos, Anthropic, Gemini, Ollama/llama.cpp (127.0.0.1), maxsus HTTP shablon.
  Imkoniyat profili, «Ulanishni sinash», vazifa bo'yicha avtomatik model tanlash va zaxira.
- **🎯 AI buyruq markazi** — ovoz yoki matn: «… yarat», «… qidir», «GitHub'dan … ko'chir», «barcha AI'lardan so'ra», «build qil».
  Reja → bajarish → statik tekshiruv → o'z-o'zini tuzatish → natija. Rejimlar: Tezkor, Professional, Avtonom, Avval tadqiqot.
- **📁 Loyihalar** — fayllar va tahrir, jonli ko'rish (konsol bilan), versiyalar/rollback, diff, talablar matritsasi,
  GitHub'ga yuklash, ZIP, birlashtirish, PWA / Capacitor / Flutter / Godot to'plamlari.
- **🌍 Internet va tadqiqot** — bir vaqtda ko'p qidiruv tizimi, sahifalarni o'qib AI javob (manbalar bilan), haqiqiy brauzerda
  Google/Bing/Yandex/AI saytlari, brauzer agenti (xavfli amallar faqat tasdiq bilan).
- **🏗 Build markazi** — Codemagic API: build boshlash, holat, APK/IPA yuklab olish — telefondan.
- To'liq spetsifikatsiya: `docs/OMEGA_MASTER_PROMPT.md`
- Audit: `docs/BUILD_X_AUDIT.md` · Reja va holat matritsasi: `docs/BUILD_X_ROADMAP.md`

## Arxitektura

```
ui/ (Compose)  ──  ChatController / TutorController
      │
agent/  AgentRunner ── ToolProtocol ── BuiltinTools (13 asbob) ── AgentProfiles
      │
engine/ EngineHub ── LlamaEngine (GGUF, :llama NDK modul) · LiteRtEngine · RemoteEngine (kalitlar puli)
      │
knowledge/ KnowledgeDb (SQLite FTS4) · WebAccess (qidiruv, o'qish, RSS) · Learner (WorkManager)
tutor/ · games/ · voice/ · vision/ · media/ · lab/
```

Yangi model formati = `LocalEngine` adapteri. Yangi imkoniyat = `Tool`. Yangi provayder = sozlamada URL + kalit.

## APK olish (Codemagic)

1. Kodni GitHub'ga yuklang (main).
2. Codemagic → murod-ai → **Start new build** → `murod-ai-full`.
   Avval to'liq variant yig'iladi; xato bo'lsa o'zi zaxiraga o'tadi (GGUF + API, keyin faqat API),
   shuning uchun APK baribir chiqadi. Xatolar build log'ining oxirida qisqa ko'rinadi.
   `murod-ai-lite` — eng tez, faqat onlayn AI.
3. Artifacts'dan `app-debug.apk` ni yuklab o'rnating.

Build bayroqlari: `-Pmurod.llama=false`, `-Pmurod.litert=false`.

## Halol cheklovlar

- Model fayllari (1–5 GB) APK ichida emas — ilova ichidan yuklab olinadi yoki fayldan o'rnatiladi.
- API kalitlarni foydalanuvchi o'zi kiritadi; ilova kalitlarni hech qayerdan "olmaydi".
- Noldan rasm/video yaratuvchi diffuziya modeli va jonli AI video-qo'ng'iroq yo'q.
- Kichik lokal modellar asboblarni katta onlayn modellarchalik aniq ishlatmaydi; agent shunga mos qilib qurilgan.

## Tekshiruv

58 ta unit-test (marshrutlash, asbob protokoli, kalkulyator, matn/xotira, veb-parserlar, SSE, transkript,
agent prompti, so'zsiz ifoda xavfsizligi, URL, daraja testi, SM-2, ustoz teglari, X-O minimax).
Butun Kotlin kodi Android 16 API + Compose'ga qarshi kompilyatsiya qilib tekshirilgan. llama.cpp C++ qismi va to'liq APK
faqat Codemagic'da build qilinadi.
