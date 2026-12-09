# "MUROD AI — Master Engineering Prompt" tahlili

## Kuchli tomonlari
- **Halollik qoidalari juda yaxshi**: "soxta funksiya yo'q", "NPU sinovsiz e'lon qilinmasin", "SHA-256 soxta bo'lmasin",
  "kutubxona koordinatalarini o'ylab topma". Bu AI'ning "gallyutsinatsiya"sini kamaytiradi.
- **Offline-first + gibrid** arxitektura to'g'ri tanlangan: markaziy orkestrator, umumiy runtime API, adapterlar.
- **Resurs menejeri** (RAM, harorat, batareya) va **graceful fallback** talablari — professional yondashuv.
- **Xavfsizlik** boshidan o'ylangan: Keystore, HTTPS, kalitlarni log'ga yozmaslik, roziliksiz ma'lumot yubormaslik.
- Modellar "kandidat" deb atalgan va **qurilmada benchmark** talab qilingan — to'g'ri muhandislik fikri.

## Zaif tomonlari va xavflar
1. **Hajm real emas.** 16 ta ekran, 40+ modul, LLM + ASR + TTS + OCR + video + bilim grafi + IDE + o'yin dvigateli —
   bu bir necha yillik jamoa ishi. Bitta javobda "hammasini to'liq va ishlaydigan" qilish talabi AI'ni yo yuzaki
   (placeholder) kodga, yo to'xtab qolishga majbur qiladi. Prompt o'zi taqiqlagan narsani (placeholder) keltirib chiqaradi.
2. **Bosqichlar (milestone) yo'q.** "DESIGN → … → DELIVER" bor, lekin nima birinchi, qabul mezoni (Definition of Done) nima —
   aniq emas. AI har bir javobda nima topshirishi kerakligini bilmaydi.
3. **Ziddiyat:** "bo'sh modul yaratma" va "shu 40+ modulli tuzilmani yarat". Bular bir-biriga zid.
4. **Model APK ichida.** Gemma 4 E4B (~3–4 GB) + Qwen 9B Q4 (~5–6 GB) bitta APK'ga sig'maydi va amalda o'rnatilmaydi;
   Google Play install-time asset pack'larining ham hajm cheklovlari bor. Talab "baholash" deb yumshatilgan, lekin
   "majburiy" ohangda yozilgan.
5. **Sinov muhiti ko'rsatilmagan.** AI ko'pincha haqiqiy telefonda ishga tushira olmaydi. "Qurilmada o'lcha" degan talab
   kim, qachon, qanday o'lchashini aniqlamagan → AI natijani "taxmin" qilishga majbur bo'ladi.
6. **Build/CI talabi yo'q** (GitHub + Codemagic). APK qanday yig'ilishi, qaysi JDK/SDK — ko'rsatilmagan.
7. **Chiqish formati aniq emas**: bitta javobmi, fayllar arxivimi, PR'mi? Har bosqich oxirida qanday hisobot?
8. **Ba'zi texnologiyalar majburiy qilingan** (Hilt, Room, CameraX, NDK) — MVP uchun keraksiz murakkablik va
   versiya mos kelmasligi xavfi (KSP/Kotlin/AGP).
9. **Rol ro'yxati** (14 ta mutaxassis) natijaga deyarli ta'sir qilmaydi — joy egallaydi. Aniq vazifa va mezonlar muhimroq.
10. **Prompt 19-bo'limda uzilib qolgan** (xavfsizlik bo'limi oxiri yo'q).

## Qayta yozishdagi asosiy o'zgarishlar
- Hammasi **bosqichlarga** bo'lindi (M0…M8), har birida **qabul mezoni** va **topshiriladigan narsalar**.
- AI har javobda **faqat bitta bosqichni** to'liq bajaradi va holat jadvalini yangilaydi.
- **Model yetkazish** realistik: APK ichida emas; import/yuklab olish + Play Asset Delivery profili.
- **CI talabi** qo'shildi: GitHub + Codemagic, `codemagic.yaml`, unit-testlar har build'da.
- **Halollik protokoli**: har funksiya holati `Implemented / Built / Unit-tested / Device-verified` deb belgilanadi.
- Texnologiyalar "majburiy" emas, "afzal" — sabab bilan almashtirish mumkin.
- Xavfsizlik bo'limi to'ldirildi.

Qayta yozilgan prompt: `MASTER_PROMPT_v2.md`.
