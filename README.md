# REMINDER M

Xodimlar, imtihonlar, himoya vositalari, tug‘ilgan kunlar, smena jadvali va boshqa muddatlarni nazorat qiluvchi ilova.

- **Versiya:** 2.0.0
- **Dasturchi:** Murodjon
- **Tashkilot:** Farg‘ona MET
- **Ishlab chiqarilgan sana:** 14.12.2026

## Imkoniyatlar

- Lavozim, bo‘lim yoki smena guruhi bo‘yicha guruhlangan xodimlar ro‘yxati. Har bir xodimda ikkita telefon raqami bor va bir bosishda qo‘ng‘iroq qilish mumkin.
- Xodim kartasida uning imtihonlari, himoya vositalari, smenalari, ta’tillari, ish soatlari va kechikishlari birga ko‘rinadi.
- Imtihon va attestatsiya muddatlari (TB, PTE va boshqalar) avtomatik hisoblanadi.
- Himoya vositalarining sinov davriyligi va yaroqlilik muddati kuzatiladi.
- Smena jadvali andozalar bilan to‘ldiriladi, «Keldi» va «Ketdi» belgilanadi, kechikishlar va tabel hisoblanadi.
- Kalendarda oy, hafta va ro‘yxat ko‘rinishlari, bo‘lim filtri bor. Voqeani boshqa kunga ko‘chirish mumkin.
- «Ro‘yxatlar» bo‘limi: tayyor ro‘yxatlar va o‘zingiz tuzadigan ro‘yxatlar. Har biri Excel va CSV ga chiqariladi.
- Qidiruv har qanday maydon bo‘yicha ishlaydi: ism, telefonning bir qismi, lavozim, raqam yoki sana. Lotin va kirill farqi yo‘q.
- Excel va CSV dan import qilish mumkin. Ilova ustunlarni o‘zi moslaydi, xatolarni tekshiradi va takroriy yozuvlarni aniqlaydi.
- Bo‘lim konstruktori yordamida kod yozmasdan yangi bo‘lim qo‘shish mumkin.
- Telefonga bildirishnomalar keladi: muddatdan 30, 7, 1 kun oldin va shu kuni. Kunlar soni sozlanadi.
- Har bir o‘zgarish tarixda saqlanadi, audit, savat va zaxira nusxa bor.

## Codemagic orqali APK olish (telefondan)

1. Codemagic’ga GitHub akkaunti bilan kiring.
2. **Add application** tugmasini bosing, keyin GitHub’ni va `elektr-test` repozitoriyini tanlang. Ilova shu repoda alohida `reminder-m` branch’ida turibdi.
3. Loyiha turi sifatida **codemagic.yaml** ni tanlang. Bu fayl repozitoriyda tayyor turibdi.
4. **Start new build** tugmasini bosing, keyin `reminder-m` branch va `android-apk` workflow’ni tanlang.
5. Taxminan 10–15 daqiqada tayyor bo‘lgan `REMINDER-M-2.0.x.apk` faylini **Artifacts** bo‘limidan yuklab oling.
6. Telefonda faylni oching. Android noma’lum manbadan o‘rnatishga ruxsat so‘rasa, bering.

`reminder-m` branch’ga har safar push qilinganda yangi APK avtomatik yig‘iladi.

> Bu **debug** APK. U shaxsiy foydalanish va ishxonada tarqatish uchun yetarli. Play Market’ga joylash uchun release imzosi (keystore) kerak bo‘ladi, buni keyingi bosqichda qo‘shish mumkin.

## Tuzilma

```
www/index.html            — ilovaning o‘zi (barcha kod bitta faylda)
www/icon-192.png, icon-512.webp
assets/                   — APK ikonkasi va splash ekran manbalari
capacitor.config.json     — Android ilova sozlamalari (uz.fergonamet.reminderm)
codemagic.yaml            — APK yig‘ish jarayoni
scripts/patch-android.js  — bildirishnoma ruxsatlari va versiya raqami
```

## Ma’lumotlar xavfsizligi

Barcha ma’lumotlar telefonning o‘zida saqlanadi va internetsiz ishlaydi. Ilovani o‘chirishdan yoki telefonni almashtirishdan oldin **Menyu → Import / Eksport → To‘liq zaxira** orqali nusxa oling.
