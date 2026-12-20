# Tuzatish 4 — har o'yinda 1, 2 va ko'p kishi, qulay ulanish

## Nima o'zgardi

### "Kim bilan o'ynaymiz?" — yangi lobbi (har o'yin uchun bitta ekran)
1. **Tez o'yin** — bir bosish.
   - 2 kishilik o'yinlar (shaxmat, shashka, tennis): onlayn raqib juftlanadi, xona o'zi ochiladi, o'yin 3 soniyalik sanoqdan keyin o'zi boshlanadi.
   - Ko'p kishilik (futbol, Konter, mashina): ochiq xonalar e'lon qilinadi, izlovchi eng to'la xonaga qo'shiladi; hech kim bo'lmasa o'zi ochadi va kutadi. Ikki kishi bir vaqtda xona ochsa, biri ikkinchisiga o'tadi.
   - 20 s da hech kim topilmasa — "Hozircha bot bilan o'ynash" (qidirish davom etadi). Internet yo'q bo'lsa darhol aytadi.
2. **Bot bilan** (3 daraja) yoki botsiz o'yinlarda **Yolg'iz o'ynash**.
3. **Bir telefonda, navbat bilan** (o'yin qo'llasa): shaxmat/shashka 2 kishi, futbol penalti dueli 2–4 kishi.
4. **Do'stni chaqirish** — onlayn do'st yonida "Chaqirish". Ko'p kishilik o'yinda bir nechtasini belgilab yoki "Onlayn do'stlarning hammasini chaqirish" / "Guruhni chaqirish".
5. **Yonimdagilarni topish (internetsiz)** — Bluetooth/Wi‑Fi orqali topadi, "Birga o'ynash" bir bosishda do'st qiladi va chaqiradi.
6. **Xona kodi / QR / havola** — 12 kishigacha (o'yinga qarab).

### Taklif endi bir bosishda qabul qilinadi
- Ilova ochiq bo'lsa ekran tepasida: "Ali sizni «Shaxmat» o'yiniga chaqiryapti" — **[Qabul qilish] [Hozir emas]**. Kod terish shart emas. 30 s da yopiladi, bildirishnoma qoladi.
- "Hozir emas" bosilsa chaqirgan odamga "X hozir o'ynay olmaydi" boradi — kutib o'tirmaydi.

### Xona
- O'yin o'zi boshlanadi: chaqirilgan do'stlar kelganda, tez o'yinda raqib topilganda yoki xona to'lganda (3 soniyalik sanoq). Xona egasi xohlasa "Hoziroq boshlash".
- Xona ichidan ham do'st chaqirish mumkin. Chaqirilgan, lekin hali kelmaganlar ro'yxatda "kutilmoqda" bo'lib ko'rinadi.
- Kim o'ynashini xona egasi (hakam) belgilaydi va hammaga yuboradi — telefonlarda ro'yxat tartibi har xil bo'lsa ham o'rinlar bir xil.

### 2 kishilik o'yinda ko'p odam (shaxmat, shashka)
- Xonada 2 dan ko'p odam bo'lsa, qolganlar **tomosha qiladi va navbat kutadi** ("Navbatdasiz: 2-o'rin").
- O'yin tugagach 5 s natija ko'rsatiladi, keyin **g'olib qoladi, navbatdagi kiradi** (yangi kelgan oqlar bilan boshlaydi). Navbat bo'lmasa — ikkovi rang almashadi.
- O'ynayotgan odam chiqib ketsa, o'rniga navbatdagi kiradi. Yurish faqat navbati kelgan o'yinchidan qabul qilinadi.

### Bir telefonda
- Shaxmat/shashka: ikkala tomon ham qo'l bilan yuradi, "Navbat: oqlar (1-o'yinchi)".
- Futbol: penalti dueli — har kim 5 tadan, teng bo'lsa qo'shimcha; yetib bo'lmaydigan holatda erta tugaydi. Tepada kim navbatda va hisob, ovoz "Telefonni 2-o'yinchiga bering".

## Sinovlar (kernel, JVM)
- `LobbyTest` (8) — o'rinlar rejasi, g'olib qoladi/yutqazgan navbatga, chiqib ketish/kirish, avtomatik boshlash qoidalari, ochiq xonalar, penalti dueli (2 va 3 kishi, qo'shimcha zarbalar).
- `QuickMatchSimTest` — 30 ta tasodifiy sinov (2–10 kishi turli vaqtda "Tez o'yin" bosadi, 250 ms kechikish): **har safar hamma bitta xonaga yig'ildi**. 2 kishilik juftlash: 50 sinovda juftlar ikki tomonlama bir xil, hakam bitta.
- Kernel jami **160 / 160**. `assembleDebug`, `lintDebug`: 0 xato.

## Qolganlar (keyingi bandlarda)
- Stol tennisi tomoshabin/navbat — 6-bandda tennis qayta yozilganda.
- Bolalar matematikasi va mushuk uchun do'st bilan/onlayn — 8-bandda (bolalar bo'limi qayta loyihalanganda).
- Telefonda hali sinalmagan.
