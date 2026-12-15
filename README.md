# 3D M1

Qo‘l bilan boshqariladigan fazoviy brauzer. Android 9 va undan yuqori, OpenGL ES 3.

## APK yasash (Codemagic)

Branch: `3d-m1`, workflow: **3D M1 — Android APK**. Tayyor fayl **Artifacts** ichida chiqadi.

## Boshqarish

Pastdagi **kub** tugmasi 3D rejimni ochadi. **Qo‘l** tugmasi kamerani yoqadi va o‘chiradi.

| Harakat | Natija |
|---|---|
| Ko‘rsatkich barmoq bilan oynaga tegish | Bosish |
| Chimchilash (bosh va ko‘rsatkich barmoq) | Sahifada bosish yoki varaqlash |
| Chimchilab, ushlab turish | Rasm, video, havola menyusi |
| Sarlavhani chimchilab surish | Oynani ko‘chirish |
| Pastki o‘ng burchakni chimchilash | Oyna o‘lchami |
| Musht bilan ushlash | Ko‘chirish va burish |
| Ikki qo‘l bilan chimchilash | Kattalashtirish, kichraytirish, aylantirish |
| Ochiq kaft bilan siltash | Orqaga, oldinga, varaqlash |

Hammasi oddiy barmoq bilan ekranda ham ishlaydi.

## Telefonda birinchi tekshiruv

1. Yana → **Kalibrovka** (A4 qog‘oz kerak).
2. Yana → **Sinov studiyasi** → Hammasini ketma-ket o‘tkazish.
3. **Natijalarni ulashish** orqali natijani yuboring.

## Tuzilishi

- `core` — mantiq va testlar: `./gradlew :core:test`
- `app` — ilova
- `docs/SPEC.md` — barcha talablar, `docs/PLAN.md` — modullar, qarorlar va cheklovlar

Kamera kadrlari faqat telefon xotirasida ishlanadi: saqlanmaydi, yuborilmaydi.

`debug.keystore` faqat sinov APK’lari uchun. Do‘konga chiqarishda alohida maxfiy kalit ishlatiladi.

Qo‘l modeli: Google MediaPipe Hand Landmarker (Apache 2.0), build paytida yuklanadi.
