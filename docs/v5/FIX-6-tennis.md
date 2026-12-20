# Fix 6: stol tennisi (qayta qurildi)

Manba: foydalanuvchining 6-bandi va `docs/v5/prompts/tennis.txt`.

## Nima qilindi

### Boshqaruv (3 xil, o'yin ichida pauzadan almashadi)
- **AR: telefon — raketka.** Orqa kamera (ARCore). Pol topiladi, stol o'yinchi oldida haqiqiy o'lchamda (2.74 × 1.525 m, 76 sm, to'r 15.25 sm) joylanadi: avval "xira" stol ko'rinadi, ekranga bosilsa qotadi. Raketka telefon oldida (38 sm oldinda, 12 sm pastda), yuzi kamera qaragan tomonga. Joy va tezlik ARCore 6DoF joyidan (kamera kadri vaqti bilan, 30 Hz kadrlar 60 Hz ekranda ikki marta hisoblanmaydi). Stol atrofida yurish mumkin. Telefon-raketka yarim shaffof chiziladi, orqasidagi to'p ko'rinadi.
- **Kaft (old kamera).** Oldingidek kaft — raketka, bosh harakati bilan parallaks. Endi kaft skeleti ekranda raketka atrofida chiziladi (1-band talabi: o'yinlarda qo'l ko'rinsin).
- **Barmoq.** Raketka aynan barmoq ostida: ekrandagi nuqtadan nur chiqarilib raketka tekisligi bilan kesishadi.

### Fizika (kernel, JVM sinovlari bilan)
- Qat'iy 4 ms qadam, raketka kadr ichida chiziqli suriladi: tez siltashda to'p raketkadan "sakrab o'tib" ketmaydi (33 ms kadrda 60 zarbadan 60 tasi tegdi).
- Magnus, havo qarshiligi, stol va to'r to'qnashuvi, aylanishning stoldagi ta'siri (avvalgidek).

### Zarba tanish va murabbiy
- Turlari: uzatish, smesh, topspin, drayv, chop, itarish, blok, yon aylanish; forhend/bekhend. Faqat o'lchanganlardan: raketka tezligi va yo'nalishi, to'pning kirish va chiqish tezligi, aylanishi. Ishonch past bo'lsa "taxminan" deyiladi.
- Zarbadan keyin ekranda: nomi, km/soat, aylanish/s.
- O'yin oxirida: statistika, aniqlik (raqib tomoniga tushganlar %), eng tez zarba, to'plar qayerga tushgani (issiqlik xaritasi) va 1–2 maslahat.

### 3D render (OpenGL ES 3.0, 4× MSAA)
- Haqiqiy o'lchamli stol (ko'k qoplama, oq chiziqlar, qora qirra, oyoqlar), to'r (katakli mato, oq tasma, ustunlar), sport zali (taxta pol, bannerli to'siqlar, panelli devorlar, chiroqlar).
- Raqib — skeletli odam (Konter Rig): qo'li IK bilan raketka dastasini ushlaydi, raketkaga ergashib yuradi, sochi bor.
- To'p: yaltiroq, iz, yorug'lik, soyasi stolda yoki polda (balandlikka qarab kattalashadi va xiralashadi). Raketkalar soyasi ham bor.
- Zarba chaqnashi; boshlang'ich bosqichlarda va AR'da kelayotgan to'p tushadigan joy ko'rsatiladi (chuqurlikni sezish uchun).
- Tovush: raketka "tik", stol "tak", to'r, olqish; chap-o'ng va masofaga qarab.

### Rejimlar
- **Mashq: to'p otuvchi mashina** (yangi). To'p sizga keladi, stoldagi nishon doirasiga qaytarasiz. Moslashuvchan: 8 nishonda daraja oshadi (tezlik, aylanish, kenglik), 4 ta ketma-ket xatoda pasayadi. Eng uzun seriya saqlanadi.
- **Bot: 10 bosqich** (avvalgidek, yulduzlar bilan).
- **Onlayn:** 2 kishi o'ynaydi, qolganlar tomosha qiladi (yon-tepadan ikkala o'yinchi ko'rinadi), g'olib qoladi, navbatdagi kiradi (xona egasi 5 s dan keyin aylantiradi). Ikki kishi bo'lsa "Yana o'ynash".
- **Bir xonada (AR, onlayn):** ikkala o'yinchi ro'para turib (~3.8 m) stolni joylaydi; har kim stolni o'z tomonidan ko'radi, raqibning avatari chizilmaydi (haqiqiy odam kamerada ko'rinadi), faqat uning raketkasi.

## Sinovlar
- Kernel: 189 / 189 sinov o'tdi (tennis: 17 ta, shulardan yangi: zarba o'tib ketmasligi, zarba turlari, statistika, AR stol joylashuvi, telefon-raketka joyi, raqib qo'li raketkada, mashina to'plari o'yinchi tomoniga tushishi (≥97%), skript o'yinchi qaytarishi ≥95% va stolga tushishi ≥85%, daraja pasayishi).
- `:v5:assembleDebug` va `:v5:lintDebug`: xatosiz (0 error).
- 3D render shaderlari WebGL2 da kompilyatsiya qilinib, rasmga olindi: `docs/v5/img/fix6-tennis-3d.png` (chapda o'yinchi ko'rinishi, o'ngda tomoshabin).

## Telefonda sinalmagan va cheklovlar (halol)
- Hech biri haqiqiy telefonda sinalmagan: AR stol joylashuvi, telefon-raketka sezgirligi, MSAA, tovushlar.
- AR'da tez siltashda ARCore kuzatuvi uzilishi mumkin (harakat xiralashuvi); shuning uchun raketka qamrovi kattaroq (17 sm) va zarbaga yordam bor.
- Bir xonada o'ynash ARCore Cloud Anchors'siz: stollar o'yinchilar to'g'ri turganiga qarab mos keladi (taxminan, bir necha sm–dm xato bo'lishi mumkin). Cloud Anchors Google Cloud kaliti talab qiladi.
- Haqiqiy raketkaga marker yopishtirib kuzatish, sensorli raketka, juftlik (4 kishi) o'yini, qayta ko'rish (replay), to'liq tana kuzatuvi bilan avatar — qilinmadi.
- Unity/URP emas: Android'da to'g'ridan-to'g'ri OpenGL ES 3.0 (bu yerda Unity yig'ib bo'lmaydi).
