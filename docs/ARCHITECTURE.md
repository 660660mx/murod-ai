# Arxitektura (v0.1.0)

```
UI (Compose) → MainViewModel → AiOrchestrator
                                 ├─ IntentDetector (qoidaga asoslangan, LLM chaqirmaydi)
                                 ├─ DeviceMonitor → isStressed (RAM / harorat / batareya)
                                 ├─ RoutingPolicy (sof funksiya, unit-test)
                                 ├─ LlmRuntime (lokal)  ← LiteRtLmRuntime | (kelajak: LlamaCppRuntime, OnnxRuntime)
                                 └─ OpenAiCompatibleProvider (onlayn, SSE streaming)
```

## Marshrutlash qoidalari (RoutingPolicy)
1. Lokal model tayyor va onlayn afzal ko'rilmagan → **Lokal** (qurilma "stress"da bo'lsa va onlayn mumkin bo'lsa → Onlayn).
2. Onlayn mumkin (offline-only o'chiq + provayder sozlangan + internet bor) → **Onlayn**.
3. Aks holda lokal tayyor bo'lsa → **Lokal**.
4. Hech biri yo'q → foydalanuvchiga aniq sabab ko'rsatiladi.

## Qarorlar
- **Bitta `app` moduli + paketlar bo'yicha qatlamlar** (MVP). Modullar soni funksionallik o'sgani sari ajratiladi
  (`:ai:runtime-api`, `:ai:runtime-litert`, `:ai:runtime-llamacpp`...). Bo'sh modullar ataylab yaratilmagan.
- **Qo'lda DI (AppContainer)**: KSP/Hilt versiya bog'liqliklarini MVP'da kamaytirish uchun. 2-bosqichda Hilt.
- **LiteRT-LM alohida source set'da**: kutubxona muammo bersa, `-Pmurod.litert=false` bilan ilova baribir yig'iladi.
- **Model APK'da emas**: katta APK o'rnatilmasligi, Codemagic/GitHub limitlari va yangilash qulayligi sababli.
  Play'da tarqatish uchun keyin Play Asset Delivery (install-time asset pack) qo'shiladi.
- **Xavfsizlik**: faqat HTTPS (network_security_config), API kalit Keystore AES-256-GCM bilan, `allowBackup=false`,
  kalit hech qachon log'ga yozilmaydi.
