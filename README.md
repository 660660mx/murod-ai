# 3D M1

Qo‘l bilan boshqariladigan fazoviy brauzer. Android 9 va undan yuqori, OpenGL ES 3.

## APK yasash (Codemagic)

Branch: `3d-m1`, workflow: **3D M1 — Android APK**. Tayyor fayl **Artifacts** ichida chiqadi.

## Boshqarish

Birinchi ochilishda ilova o'zi o'rgatadi. Keyin: **Yana → O'rgatish**.

| Harakat | Natija |
|---|---|
| Ko'rsatkich barmoqni havoda tez bukib yozish | Ishora qilingan narsani bosish |
| Chimchilash | Ushlash, varaqlash |
| Bitta sahifada ikki qo'l bilan chimchilash | Sahifani kattalashtirish |
| Musht yoki ikki musht | Oynani burish, cho'zish |
| Bo'sh joyni chimchilab tortish yoki boshni burish | Keng devorda atrofga qarash |
| Ochiq kaftni bir soniya tutish | Kaft menyusi |
| Ochiq kaft bilan siltash | Orqaga, oldinga, varaqlash |
| Boshni burish / egish / qosh / og'iz | Oldingi-keyingi oyna / ovoz / menyu / ovozsiz |

2D rejimda ham pastdagi **qo'l** tugmasi butun ilovani qo'l bilan boshqarish imkonini beradi.

2.1 dagi o'zgarishlar: `docs/YANGILIK-2.1.md`, 2.0 niki: `docs/YANGILIK-2.0.md`.

## Tuzilishi

- `core` — mantiq va testlar: `./gradlew :core:test`
- `app` — ilova
- `docs/SPEC.md` — barcha talablar, `docs/PLAN.md` — modullar, qarorlar va cheklovlar

Kamera kadrlari faqat telefon xotirasida ishlanadi: saqlanmaydi, yuborilmaydi.

`debug.keystore` faqat sinov APK’lari uchun. Do‘konga chiqarishda alohida maxfiy kalit ishlatiladi.

Qo‘l va yuz modellari: Google MediaPipe (Apache 2.0), build paytida yuklanadi.
