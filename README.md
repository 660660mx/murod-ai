# 3D M1

> **v5 (noldan qayta qurilmoqda):** `v5` ilova va `v5kernel` yadro moduli. Talablar: `docs/v5/SPEC.md`, reja: `docs/v5/PLAN.md`, holat: `docs/v5/M0-M1.md`. Codemagic: **3D M1 v5 — Android APK**.

Qo‘l bilan boshqariladigan fazoviy brauzer. Android 9 va undan yuqori, OpenGL ES 3.

## APK yasash (Codemagic)

Branch: `3d-m1`, workflow: **3D M1 — Android APK**. Tayyor fayl **Artifacts** ichida chiqadi.

## Boshqarish

Birinchi ochilishda ilova o'zi o'rgatadi. Keyin: **Yana → O'rgatish**.

| Harakat | Natija |
|---|---|
| Ko'rsatkich barmoqni havoda tez bukib yozish | Ishora qilingan narsani bosish |
| Klaviatura ustida istalgan barmoqni pianinodek urish | Shu harf yoziladi, ikki qo'l birga ishlaydi |
| Klaviaturada chimchilab, harflar ustidan bir chiziqda surish | Butun so'z yoziladi |
| Chimchilash | Ushlash, varaqlash |
| Bitta sahifada ikki qo'l bilan chimchilash | Sahifani kattalashtirish |
| Musht yoki ikki musht | Oynani burish, cho'zish |
| Bo'sh joyni chimchilab tortish yoki boshni burish | Keng devorda atrofga qarash |
| Ochiq kaftni bir soniya tutish | Kaft menyusi |
| Ochiq kaft bilan siltash | Orqaga, oldinga, varaqlash |
| Boshni burish / egish / qosh / og'iz | Oldingi-keyingi oyna / ovoz / menyu / ovozsiz |

2D rejimda ham pastdagi **qo'l** tugmasi butun ilovani qo'l bilan boshqarish imkonini beradi.

## O'yinlar

Puxta o'yinlar: qurish maydoni (g'isht, lego, qum, slaym), shaxmat, shashka, tennis, futbol (penalti), konter 5×5, kamera konter, bolalar matematikasi, stol tennisi va pianino. Har birida 5 bosqich bor: **O'yinlar** tugmasi.

Do'stlar bilan o'ynash uchun o'z serveringiz kerak emas: **O'yinlar → Do'stlar bilan → Xona ochish**. Yaqindagilar Bluetooth yoki Wi‑Fi Direct orqali, uzoqdagilar 8 belgili kod orqali kiradi. O'z serveringiz faqat ixtiyoriy: `docs/SERVER.md`.

4.0 dagi o'zgarishlar: `docs/YANGILIK-4.0.md`. 3.0 dagi o'zgarishlar: `docs/YANGILIK-3.0.md`, 2.1 niki: `docs/YANGILIK-2.1.md`, 2.0 niki: `docs/YANGILIK-2.0.md`.

## Tuzilishi

- `core` — mantiq va testlar: `./gradlew :core:test`
- `app` — ilova
- `core/.../games` — o'yinlar (`Catalog.kt` — ro'yxat), `core/.../net` — tarmoq, `server` — bulut server
- `docs/SPEC.md` — barcha talablar, `docs/PLAN.md` — modullar, qarorlar va cheklovlar

Kamera kadrlari faqat telefon xotirasida ishlanadi: saqlanmaydi, yuborilmaydi.

`debug.keystore` faqat sinov APK’lari uchun. Do‘konga chiqarishda alohida maxfiy kalit ishlatiladi.

Qo‘l va yuz modellari: Google MediaPipe (Apache 2.0), build paytida yuklanadi.
