# Fix 7: mashina (qayta qurildi)

Manba: foydalanuvchining 7-bandi (inson boshqaradigan mashina, GTA uslubi, monitorda brauzer va YouTube, doim ko'rinadigan haqiqiy xarita, joylashuvni yoqishni so'rash, haqiqiy navigator: burilishlar, km, vaqt; yon ko'zgular, salon ko'zgusi, bosh burib qarash).

## Nima qilindi

### Piyoda odam va mashinaga o'tirish (GTA uslubi)
- O'yin piyoda boshlanadi: odam mashinangizning haydovchi eshigi yonida turadi. Joystik kameraga nisbatan, yurish 1.6 m/s, "Yugurish" tugmasi bilan 5.2 m/s, tezlanish va burilish silliq.
- Odam binolar, o'z mashinangiz va transport ichidan o'tib ketmaydi (devor bo'ylab sirpanadi). Transport piyoda oldida tormoz beradi.
- Kamera odam orqasida; ekranni surib atrofga qaraladi, yugurganda asta orqaga qaytadi. Kamera bino devoriga kirib ketmaydi (odamga yaqinlashadi).
- Skeletli odam (Konter Rig): qadamga qarama-qarshi qo'l tebranishi, oyoqlar yerda sirpanmaydi; ko'ylak, shim, poyabzal, soch.
- Eshikdan 2.2 m ichida "O'tirish" chiqadi, mashina to'xtaganda "Chiqish". Piyoda yurganda dvigatel o'chiq (ovoz so'nadi), o'tirganda o't oladi.

### Kabina (3D)
- Asboblar paneli, kapot (kuzov rangida), oyna ustunlari, tom, eshik panellari, o'rta konsol, yo'lovchi o'rindig'i.
- Rul aylanadi (rul burchagiga mos, ±160°).
- Markaziy ekran: chapda tezlik, uzatma (P/D/R), navigator ko'rsatmasi, qolgan vaqt va yetib borish soati; o'ngda haqiqiy xarita (OpenStreetMap) mashina yo'nalishida.
- Salon ko'zgusi va ikki yon ko'zgu haqiqiy aks ko'rsatadi: har ko'zgu alohida kamera bilan kichik o'lchamda chiziladi (navbat bilan, kadrga bittadan) va gorizontal aylantiriladi.
- Atrofga qarash: ekranni surib (±125°) yoki "Bosh bilan qarash" yoqilsa, old kamera bilan boshni burish orqali (bosh burchagi × 2.2, ±85°; yuqori-pastga ±30°). Old kamera faqat shu yoqilganda va kabinada ishlaydi.
- Ekran mashina uchun yotiq (landshaft) holatga o'tadi, chiqqanda tik holatga qaytadi. Telefonni egib rul burish yotiq holatda ham to'g'ri ishlaydi.

### Haqiqiy xarita va joylashuv
- Mashina bo'limi ochilganda joylashuv ruxsati so'raladi; telefonda joylashuv o'chiq bo'lsa, sozlama ochiladi. Joy topilgach xarita (monitor, Navigator) bir marta o'zi ochiladi.
- Agar siz o'yin xaritasi (Toshkent markazi) ichida bo'lsangiz, mashina va odam aynan siz turgan ko'chaga qo'yiladi. Navigatorda "Mashinani haqiqiy joyimga qo'yish" tugmasi ham bor.
- Xarita: OpenStreetMap plitkalari (xotira va diskda keshlanadi, internet bo'lmasa avval ko'rilgani ko'rinadi), joyingiz va yo'nalish strelkasi, GPS aniqligi doirasi, yo'l (o'tilgani kulrang), manzil belgisi. Surish, ikki barmoq bilan kattalashtirish, ikki marta bosish, uzoq bosib manzil tanlash. Navigatsiyada xarita harakat yo'nalishiga buriladi.
- Manba almashtiriladi: "O'yindagi mashina" (o'yin ichidagi joy haqiqiy koordinataga o'giriladi) yoki "Haqiqiy joyim (GPS)" — haqiqiy mashinada navigator sifatida.
- Kichik xarita doim ekranning yuqori o'ng burchagida (bosilsa monitor ochiladi).

### Navigator
- Qidiruv: avval o'yin xaritasidan darhol, keyin internetdan (OpenStreetMap Nominatim, so'rovlar orasida kamida 1.1 s). Natijada nomi, manzili va sizdan masofa. So'nggi 6 manzil eslab qolinadi. Tez tugmalar: yoqilg'i, kafe, dorixona, bozor va boshqalar.
- Yo'l: OSRM (haqiqiy yo'llar, burilishlar, aylanma yo'l chiqishi raqami bilan). Internet bo'lmasa — o'yindagi Toshkent yo'l grafi bo'yicha (o'rtacha 30 km/soat bilan taxminiy vaqt).
- Ko'rib chiqish: manzil, "N daq · X km · yetib borish HH:MM", manba, "Boshlash"; burilishlar ro'yxati (belgisi, ko'cha, masofa), joriy burilish ajratilgan.
- Yo'lda: yashil panel — katta burilish belgisi, manevrgacha masofa, ko'cha nomi, juda yaqin keyingi burilish ("keyin ↰"); pastda qolgan vaqt, masofa va yetib borish soati.
- Ovozli ko'rsatma: taxminan 800, 300, 100 m va "Hozir …" (masalan "300 m dan keyin o'ngga buriling — Amir Temur"). Yo'ldan 45 m dan ko'p 3 s chetlansa qayta hisoblanadi (10 s da bir martadan ko'p emas). Yetib kelganda aytiladi.
- Ovoz bilan: "Chorsuga olib bor", "qancha qoldi", "yo'lni bekor qil", "mashinaga o'tir", "YouTube".

### Monitor (Tesla uslubida)
- Bir tomonda doim xarita va navigator paneli, ikkinchi tomonda ilovalar: Navigator, YouTube (m.youtube.com, qidiruv, musiqa), Brauzer, Chat, Ratsiya, Botlar, O'yinlar. Yotiq ekranda yonma-yon, tik ekranda ustma-ust.
- YouTube ovozi monitor yopilganda ham davom etadi (mashinadagidek), bo'limdan chiqilganda to'xtaydi.
- "Orqaga" tugmasi avval monitorni yopadi.

## Qanday tekshirildi
- Kernel JVM sinovlari: 200 tadan 200 tasi o'tdi. Yangilari: NavTest (6: OSRM javobini o'qish, Nominatim, o'zbekcha matnlar va masofalar, kuzatuv va qayta hisoblash, oflayn yo'lni o'girish), WalkerTest (4: tezliklar, kameraga nisbatan joystik, devor va mashinadan o'tmaslik, eshik), RigTest (qurolsiz qo'l tebranishi).
- `:v5:assembleDebug` va `:v5:lintDebug` — 0 xato.
- Kabina va piyoda odam modellari ilovadagi shaderlar bilan WebGL2 sahifada chizilib ko'rildi (rasmlar: `img/fix7-kabina.png`, `img/fix7-piyoda.png`; ko'zgu va ekran tasviri u yerda sinov rasmi).

## Halol cheklovlar
- Telefonda hali sinalmagan: GPS, OSRM, Nominatim va OSM plitkalari telefondan internet orqali ishlaydi, bu muhitdan ularga ulanib bo'lmadi (javob formati namunaviy javoblar bilan sinovlangan).
- OSRM, Nominatim va OSM plitka serverlari bepul ommaviy xizmatlar: ko'p foydalanuvchi bo'lsa cheklanishi mumkin, tirbandlik hisobga olinmaydi. Katta foydalanishda o'z serveri yoki pullik xizmat kerak.
- O'yin xaritasi faqat Toshkent markazini qamraydi; undan tashqarida haqiqiy xarita va navigator ishlaydi, lekin 3D mashina u yerda yura olmaydi.
- Grafika GTA 6 darajasida emas: modellar kod bilan yasalgan oddiy shakllar (tayyor 3D modellar yo'q), soyalar yo'q. Bu bitta APK ichida, 3D model fayllarisiz qilinadigan eng yaxshi daraja.
- Bosh bilan qarash old kameraning yotiq holatdagi burchagiga bog'liq: telefonda tekshirish kerak (sezgirlik yoki yo'nalish teskari bo'lsa, bitta son bilan tuzatiladi).
- Monitorda boshqa ilovalarni (APK) ishga tushirib bo'lmaydi.
