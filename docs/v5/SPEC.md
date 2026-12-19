# 3D M1 v5 — noldan qayta qurish: talablar (SPEC)

Manba: Murodjonning 2026-12-19 dagi xabarlari. Har talabning raqami bor. Hech biri foydalanuvchi roziligisiz qisqartirilmaydi.

## Maqsadli qurilma (C)
- C-01: asosan Samsung Galaxy S24/S25 darajasidagi, 12 GB+ operativ xotirali telefonlar. Bundan kuchsizroq telefonlarda ham ishlasin, faqat sifat avtomatik pasayadi.
- C-02: APK Codemagic orqali yig'iladi: murod-ai repo, alohida branch, mac_mini_m2. Foydalanuvchida faqat telefon bor.
- C-03: bepul oflayn AI: API kaliti ham, pullik xizmat ham bo'lmaydi.
- C-04: avvalgi versiyaning boshqaruvi va interfeysi TAKRORLANMAYDI. Sabab: u qiyin boshqarilardi, qotardi, harakatni tushunmasdi.
  Avvalgi kodning sinovdan o'tgan ichki qismlari (tarmoq, glTF animatsiya yuklash, o'yin qoidalari) faqat qayta ko'rib chiqilgandan keyin ishlatilishi mumkin.

## Umumiy (NF)
- NF-01: har amalga 100 ms ichida javob. Kamera va kuzatuv 30+ fps, 3D ko'rinish 60 fps. Asosiy oqim hech qachon 16 ms dan ortiq band bo'lmaydi.
- NF-02: diagnostika oynasi. Unda quyidagilar ko'rinadi:
  - fps, kuzatuv kechikishi, xotira, harorat;
  - qo'l, yuz va tana qanchalik ishonchli topilayotgani.
  
  Foydalanuvchi uni skrinshot qilib yuboradi.
- NF-03: har bo'lim faqat o'ziga kerakli modellarni yoqadi (qo'l, yuz, tana).
- NF-04: hamma narsa o'zbekcha (lotin), tushunarli, tartibli.
- NF-05: kamera, mikrofon va Bluetooth ruxsati faqat kerak bo'lganda so'raladi. Ruxsat berilmasa ham ilova ishlayveradi.

## Boshqaruv (R-1xx)
- R-101: kamera orqali butun odamni kuzatish:
  - har bir barmoq va uning bukilishi;
  - kaft, bosh (aylanishi va egilishi), ko'z qarashi, og'iz harakati (yuz blendshape);
  - yelka, qo'l va oyoqlar (tana pozasi).
- R-102: qo'l xuddi ekran ichida turgandek. Ko'rsatkich (kursor) aniq va silliq, titramaydi (One-Euro filtr, bashorat). Bosish ishonchli: noto'g'ri bosish yo'q.
- R-103: bosh harakati 3D va o'yinlarda ko'rish burchagini o'zgartiradi. Bu "ko'zga qarab parallaks": ekran derazadek ko'rinadi.
- R-104: "Pegasus" — to'liq ovozli boshqaruv, klaviatura va sichqonchasiz. Ovoz bilan quyidagilar qilinadi:
  - ilovani boshqarish;
  - brauzerda: sahifa ochish, qidirish, bosish, yozish, aylantirish, videoni boshqarish;
  - o'yinlarni ochish va do'stni chaqirish.
  
  Jarvis kabi javob beradi (ovozli javob — TTS).
- R-105: yangi havo klaviaturasi va ovoz bilan yozish (diktovka).

## Brauzer (R-2xx)
- R-201: haqiqiy virtual 3D brauzer: oynalar fazoda turadi, ularni qo'l bilan ushlab joylashtirasiz.
- R-202: YouTube, Instagram va boshqa saytlarda qotishsiz, kechikishsiz ishlash. Video va musiqani boshqarish (pauza, ovoz, oldinga) qo'l ishorasi va ovoz bilan.
- R-203: saytlardagi onlayn o'yinlarni qo'l yoki ovoz bilan o'ynash mumkin.

## Do'stlar va tarmoq (R-3xx)
- R-301: o'yinchilarni topish juda oson:
  - yaqindagilar Bluetooth/Wi‑Fi orqali;
  - uzoqdagilar havola, kod yoki QR orqali;
  - do'stlar ro'yxati, kim hozir onlayn, guruhlar.
- R-302: har o'yin boshida tanlov:
  - bot yoki botlar;
  - do'st yoki o'yinchi topish;
  - xona ochish va taklif yuborish (ulashish).
- R-303: o'yinchi statistikasi, reyting, yutuqlar, musobaqa.
- R-304: bildirishnomalar: taklif keldi, do'st onlayn bo'ldi, navbat sizda.
- R-305: server.
  - Har ilovaning o'zi server bo'la oladi.
  - Uzoqdagilar bepul ochiq pochta (relay) orqali ulanadi.
  - "Bitta tasdiq bilan bepul serverni avtomatik ochib ulash" iloji boricha qilinadi. Masalan GitHub yoki Cloudflare hisobiga OAuth bilan bir bosishda joylash.
  - Foydalanuvchi o'rniga hisob ochib bo'lmasa, bu ochiq aytiladi.

## O'yinlar (R-4xx) — har biri alohida, puxta, bosqichli, ko'p o'yinchili
- R-401 Konter kamera:
  - haqiqiy kamera orqali, foydalanuvchi yursa o'yinda ham yuradi (ARCore);
  - botlar yoki haqiqiy odamlar bilan (kiyimdagi belgi orqali), jamoa bo'lib;
  - avtomatlar, bombalar, statistika — Counter-Strike'dagi kabi.
- R-402 Mashina haydash, GTA/Getaway uslubida:
  - haqiqiy Toshkent: OpenStreetMap ko'chalari, binolarning joylashuvi, mashhur binolar;
  - sutka vaqti va ob-havo.
- R-403 Mashina ichidagi monitor:
  - butun ekranga kattalashtiriladi;
  - unda haqiqiy brauzer: saytlar, onlayn o'yinlar, musiqa, xarita yoki navigator;
  - shu ilova foydalanuvchilarini topish, chat, kanal va guruh, bot yaratish, ratsiya (ovozli aloqa), onlayn o'yinlar.
- R-404 Stol tennisi:
  - juda aniq, bosqichdan-bosqichga qiyinlashadi, zeriktirmaydi;
  - qo'l va yuz kuzatiladi, 3D ko'rinish bosh harakatiga moslashadi.
- R-405 Futbol AR:
  - do'stlar bilan bitta xonada yoki maydonda, telefon ko'tarib yuriladi;
  - virtual to'p va darvoza bor, to'pni oyoq bilan tepasiz, ekranni bosmaysiz;
  - yugurishga majbur qiladi.
- R-406 Bolalar o'yinlari to'plami:
  - o'zimizning mushugimizni boqish o'yini;
  - matematika: savol chiqadi, javoblar xonaning poliga joylashadi, bola yurib borib to'g'ri javobga qadam bosadi;
  - to'g'ri javobga turli sovg'alar, xatoda X belgisi va qayta urinish;
  - o'yin osondan qiyinga o'tadi, kichik xonada ham o'ynaladi.
- R-407 Shashka: kamera orqali qo'l bilan donani ushlash va siljitish, doskani surish, qayta boshlash, orqaga qaytarish — hammasi qo'l bilan.
- R-408 Shaxmat: aniq boshqaruv, bot (oflayn kuchli AI) yoki haqiqiy o'yinchilar.
- R-409: HAMMA o'yinni bir necha kishi birga o'ynay oladi, hammasi virtual boshqariladi.

## Bajarilmaydigan yoki o'zgartirilgan (foydalanuvchiga aytilgan)
- X-01: Talking Tom nusxasi bo'lmaydi, chunki u boshqa kompaniyaning himoyalangan qahramoni. O'rniga o'zimizning mushuk (R-406).
- X-02: monitorga boshqa APK o'rnatib ishga tushirish bo'lmaydi: Android ilova ichida boshqa ilovani ishga tushirishga ruxsat bermaydi.
- X-03: monitorda VPN yoki cheklovni chetlab o'tish bo'lmaydi.
- X-04: GTA darajasidagi fotorealizm bo'lmaydi.
  - Toshkent OpenStreetMap asosida quriladi: ko'chalar va binolarning joyi haqiqiy, binolar soddalashtirilgan.
  - Mashhur binolar qo'lda yasalgan soddalashtirilgan modellar bo'ladi.
  - OSM litsenziyasi (ODbL) bo'yicha manba ilovada ko'rsatiladi.
