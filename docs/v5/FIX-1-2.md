# Tuzatish 1–2: kuzatuv va deraza (2026-12-20 fikr-mulohaza)

## Topilgan sabab
Telefon suratlarida qo'l skeleti qo'lga nisbatan 90° burilib, ko'zgudagidek aylangan edi.
Kadrning burilishi MediaPipe'ga `ImageProcessingOptions.rotationDegrees` orqali berilardi va
nuqtalar burilmagan (yotiq) kadrga nisbatan qaytardi, ekran esa ularni tik 3:4 kadr deb chizardi.
Natijada x va y o'rin almashgan (qo'l yuqoriga qaraganda skelet chapga qaragan). Shu xato
kursor, bosh burilishi va deraza parallaksiga ham ta'sir qilgan.

## Nima qilindi
- CameraX kadrni o'zi tik holatga buradi (`setOutputImageRotationEnabled(true)`); qurilma
  burmasa, kadr `BitmapRing` ichida buriladi. Modelga burilish berilmaydi: model, ekran va kursor
  bir xil kadrni ko'radi. Kadr eni/bo'yi `TrackFrame.aspect` bilan uzatiladi.
- Qo'l tomoni (chap/o'ng) yorlig'i ko'zgulanmagan kadr uchun to'g'rilandi.
- Ekranda haqiqiy qo'l tasviri: kursor yonida kuzatilgan 21 nuqtadan teri rangida qo'l chiziladi
  (barmoqlar bukilishi aynan foydalanuvchinikidek). Qo'l kursori bor har bo'limda: brauzer,
  o'yinlar, menyular. Laboratoriyada skelet kamera tasviri ustida.
- Yuz: qosh (chap, o'ng, o'rta, tushgan), ko'z (yumish, katta ochish, qisish, qarash yo'nalishi),
  burun jiyirish, lunj, jag', tabassum, cho'chchaygan lab. Tish va til modelda yo'q: og'iz ichi
  piksellaridan taxmin qilinadi (oqish = tish, qizg'ish = til, pastki labdan pastga chiqqan
  qizg'ish = til chiqarilgan).
- Tana: yelka qiyaligi va qisilishi, tananing yonga va oldinga egilishi, son, tizza, tirsak
  burchaklari, cho'kkalash, qo'l ko'tarish, T-poza, bir oyoqda turish, oyoq panjasi (tovon →
  barmoq) yo'nalishi. Burchaklar kadrning haqiqiy nisbatida.
- Qo'l ishoralari: ochiq kaft, musht, ko'rsatish, chimchilash, bosh barmoq yuqoriga/pastga,
  V, OK, shox, qo'ng'iroq, 3 va 4 barmoq; barmoqlar soni, kaft yoki orqasi, qo'l qiyaligi.
- "Holat" qatori: odam nima qilayotganini oddiy so'zlar bilan aytadi (masalan "jilmaydi,
  o'ng qo'l: V belgisi, cho'kkaladi").
- Laboratoriyadagi ▯ belgilar (shriftda yo'q edi) foiz bilan almashtirildi.
- Deraza: ko'z joyi endi bevosita ko'z nuqtalaridan (ko'zgu, tik kadr) hisoblanadi; old kamera
  ko'rish burchagi tik holat uchun to'g'rilandi; kublar kichraytirildi va chuqurlikka taqsimlandi,
  kuchaytirish 1.7 → 1.3.

## Sinov
- Yadro sinovlari: 142/142 (yangi: tana holatlari, ishoralar, tish/til piksel tahlili,
  ko'z joyi belgilari). APK yig'ildi, lint xatosiz.
- Telefonda hali sinalmagan: skelet qo'l ustiga aniq tushishi, qo'l tasviri, deraza yo'nalishlari.
