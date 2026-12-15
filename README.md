# 3D M1

Qo‘l bilan boshqariladigan fazoviy brauzer. Android 9 va undan yuqori.

**Versiya 0.1:** oddiy brauzer va kamera orqali qo‘l kuzatuvi. Qo‘l hozircha faqat kuzatiladi, sahifani boshqarmaydi.

## APK yasash (Codemagic)

Branch: `3d-m1`, workflow: **3D M1 — Android APK**. Tayyor fayl **Artifacts** ichida chiqadi.

## Telefonda sinash

Qo‘l tugmasini bosing, kamera oynasini kattalashtiring va tekshiring:

1. **A.** Bitta qo‘l ko‘rsating: “1 ta qo‘l” chiqadi, ikkinchisi paydo bo‘lmaydi.
2. **B.** Ikki qo‘l ko‘rsating: chap ko‘k, o‘ng sariq, ranglari almashib ketmaydi. Teskari bo‘lsa, “Chap va o‘ngni almashtirish”ni yoqing.
3. **C.** Qo‘lsiz turing: hech qanday qo‘l chizilmaydi.
4. **J.** Qo‘lni kadrdan oling: chizma darhol yo‘qoladi.
5. **K.** Qaytaring: kuzatuv tiklanadi.
6. **O.** Qizil tugma kamerani o‘chiradi, tepadagi yashil kamera belgisi ham o‘chadi.

FPS va kechikish raqamlarini yozib oling.

## Tuzilishi

- `core` — kuzatuv mantig‘i va testlari: `./gradlew :core:test`
- `app` — ilova
- `docs/SPEC.md` — barcha talablar va holati, `docs/PLAN.md` — reja va qarorlar

`debug.keystore` faqat sinov APK’lari uchun. Do‘konga chiqarishda alohida maxfiy kalit ishlatiladi.

Qo‘l modeli: Google MediaPipe Hand Landmarker (Apache 2.0), build paytida yuklanadi.
