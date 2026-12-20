# Tuzatish 3 — Pegasus qaytadan (UVI promt bo'yicha)

Manba promt: `docs/v5/prompts/pegasus-uvi.txt`.

## Nima o'zgardi

### Tushunish (kernel `voice/uvi`, Android'siz, JVM sinovli)
- **Fold** — o'zbekcha talaffuz/imlo farqlarini bir xil ko'rinishga keltiradi (o'/o', g'/g', sh, ch, x/h, q/k, qo'shimchalar: -ni, -ga, -dan, -ni och...).
- **Catalog** — 183 ta buyruq, 15 toifa, 617 ibora. Har birining ID si (`UVI-XXXX-0001`), xavf darajasi, kerakli ruxsati bor.
  Toifalar: ilova, brauzer, media, yozish, suhbat, ovoz, tizim, kursor, qurilma, sozlamalar (30 bet), ilovalar, aloqa, vaqt, xarita, pegasus.
- **Matcher** — so'z og'irligi (IDF), noaniq moslik, sinonim guruhlari, qiymat (ilova nomi, sayt, kontakt, son, vaqt), kontekst (ilova ichida/tashqarida).
- **Brain** — muloqot:
  - aniq bo'lsa bajaradi;
  - ikkilansa **"Shuni demoqchimisiz: …?"** deb 1–3 variant taklif qiladi ("ha", "birinchisi", "yo'q");
  - xavfli buyruq (o'chirish, qo'ng'iroq) — tasdiq so'raydi;
  - "yo'q" dan keyin to'g'ri buyruqni aytsangiz, eski iborani o'rganib oladi;
  - ovoz bilan o'rgatish: "Pegasus, yangi buyruq" → ibora → nima qilishi;
  - tushunmagan gaplar ro'yxatga yoziladi (100 tagacha), ekranda ko'rinadi.
- **Calc / TimeParse / Num** — "besh ko'paytir o'n ikki", "yigirma foizi", "15 daqiqadan keyin eslat", "soat 7 ga budilnik".

### Android qatlami
- `Pegasus` — bitta umumiy obyekt: ilova ichida ham, fonda ham bir xil miya.
- `SystemActions` — chiroq, ovoz, yorqinlik, Wi‑Fi/Bluetooth/sozlamalar sahifalari, batareya/tarmoq/xotira, ilovalarni nomi bilan ochish, qo'ng'iroq (raqam terish oynasi), SMS, budilnik/taymer/eslatma, xarita, YouTube, musiqa.
- `PegasusAccessibility` — "Maxsus imkoniyatlar" xizmati: boshqa ilovalar ustida ishlaydi.
  - Global: orqaga, uy, so'nggi ilovalar, bildirishnomalar, skrinshot, ekranni qulflash.
  - Ekrandagi matnni bosish ("Yuborish ni bos"), aylantirish, surish, yozish, nusxa/qo'yish, ekranni o'qib berish.
  - **Ovozli sichqoncha:** kursor (yuqoriga/pastga/chapga/o'ngga, bos, ikki marta, uzoq bos, sudrab tashla, tezroq/sekinroq).
  - **Raqamli yorliqlar** (har tugmaga raqam: "5 ni bos") va **to'r** (ekran 3×3 → yana 3×3).
  - Suriladigan kichik Pegasus doirachasi barcha ilovalar ustida.
- `PegasusService` — fonda "Pegasus, …" deb chaqirishni tinglash (oflayn model bilan), bildirishnomada "To'xtatish".
- `PegasusStore` — o'rganilganlar, o'zingiz qo'shgan buyruqlar, o'chirilganlar `pegasus-brain.json` da saqlanadi; eksport/import (faqat makro buyruqlar qabul qilinadi).
- `PegasusScreen` — buyruqlar katalogi (qidiruv, toifa), har buyruqni yoqish/o'chirish, misolni sinab ko'rish, yangi buyruq qo'shish/o'chirish, o'rganilganlar va tushunilmaganlar ro'yxati, matn bilan buyruq berish.

## Sinovlar (JVM, `UviTest`)
- Aniq gaplar: **34 / 34** to'g'ri bajarildi.
- Xatoli gaplar (harf tushib qolgan yoki almashgan, 204 ta): **168** to'g'ri bajarildi, **33** to'g'ri variant taklif qilindi, **3** yo'qoldi (1.5%).
- Taklif → "ha" → o'rganish → keyingi safar to'g'ridan bajarish: o'tdi.
- Xavfli buyruq tasdiq so'raydi: o'tdi. Ovoz bilan o'rgatish: o'tdi. Hisob/vaqt: o'tdi.
- Bitta gapni tahlil qilish: o'rtacha **1.7 ms**.
- Kernel jami: 150 / 150 sinov. `assembleDebug` va `lintDebug`: 0 xato.

## Halol cheklovlar
- Promtdagi "10 000+ buyruq" o'rniga hozir **183 ta alohida buyruq** (617 ibora + sinonimlar + o'rganish). Har biri haqiqatan bajariladi; soni foydalanuvchi qo'shishi va o'rganishi bilan o'sadi.
- Boshqa ilovalar ustida ishlash uchun foydalanuvchi bir marta **Sozlamalar → Maxsus imkoniyatlar → 3D M1 Pegasus** ni yoqishi kerak (Android buni ilovaga o'zi yoqishga ruxsat bermaydi).
- Fonda tinglash faqat oflayn o'zbek modeli yuklangan bo'lsa ishlaydi va ilova ichidan yoqiladi (Android 14+ qoidasi).
- Boshqa ilovalar ustida **qo'l bilan** kursor yo'q (kamera fonda ishlashi Android'da cheklangan) — u yerda kursor ovoz bilan boshqariladi.
- Telefonda hali sinalmagan.
