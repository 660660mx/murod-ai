# Arxitektura (v1.0.0)

```
MainActivity → MurodRoot (navigatsiya, pastki panel) → ekranlar
                  │
AppGraph (qo'lda DI, Application darajasida)
  ├─ ChatController / TutorController  — holat ekran almashganda ham saqlanadi
  ├─ AgentRunner ── AgentPrompt (persona + xotira + bilim + asboblar)
  │     └─ ToolProtocol (```tool {json}``` yoki <tool>…</tool>) → BuiltinTools (13 ta)
  ├─ EngineHub ── RoutingRules (sof funksiya)
  │     ├─ LlamaEngine (GGUF, :llama modul, llama.cpp JNI)   [src/llama | src/nollama]
  │     ├─ LiteRtEngine (.litertlm, GPU→CPU)                   [src/litert | src/nolitert]
  │     └─ RemoteEngine (OpenAI-mos SSE, kalitlar puli, 401/403/429/5xx da keyingi kalit)
  ├─ KnowledgeDb (SQLite + FTS4: hujjatlar, xotira faktlari, RSS, mavzular)
  ├─ WebAccess (DuckDuckGo HTML → Wikipedia zaxira, Jsoup o'qish, RSS/Atom) + Learner (WorkManager, 6 soat)
  ├─ TutorStore (CEFR, XP, streak, xatolar, SM-2 kartochkalar)
  └─ Speaker (TTS), SpeechInput (STT), VisionAnalyzer (ML Kit), Lab, Media
```

## Agent tsikli
1. Tizim prompti: persona + agent roli + sana + foydalanuvchi faktlari + bilim bazasidagi mos parchalar + asboblar ro'yxati.
2. Model javob beradi. Javobda asbob bloki bo'lsa — asbob bajariladi (90 s timeout), natija "ASBOB NATIJASI" bo'lib qaytadi.
3. Bir xil chaqiriq takrorlanmaydi; `agentMaxSteps` dan keyin asboblarsiz yakuniy javob so'raladi.

## Qarorlar
- **Holatsiz dvigatel shartnomasi** `generate(messages)`: lokal va onlayn AI bir xil interfeysda, agent ularni almashtirib ishlata oladi (`ask_ai`).
- **Native kod alohida modulda** (`:llama`) va bayroq bilan o'chiriladi — C++ build muammo bersa ham ilova yig'iladi.
- **AI yozgan HTML** faqat WebView sandbox'da: JS bor, lekin fayl/kontent ruxsati va JS-ko'prik yo'q; tashqi havolalar bloklanadi.
- **So'zsiz ifoda** (`express`) — kichik model ham faqat {mood, colors, energy} berib animatsiya chiqaradi; ranglar va matn tozalanadi.
- **Xavfsizlik**: faqat HTTPS, API kalitlar Keystore AES-256-GCM, `allowBackup=false`, kalitlar faqat o'z provayderiga yuboriladi.
