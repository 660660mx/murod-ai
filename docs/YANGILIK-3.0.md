# 3D M1 3.0: so'rovlar va qayerda bajarilgani

| So'rov | Nima qilindi | Kod |
|---|---|---|
| Yozish pianinodek oson | Ikki qo'lning uchtadan barmog'i mustaqil uradi; chimchilab surib butun so'z yozish; so'z ko'rinishi va almashtirish takliflari | `FingerTaps`, `Typing.swipe`, `AirKeyboard` |
| Kerakli joyga joylash | Qo'yib yuborilgan oyna yaqin oynaga jipslashadi, tekislanadi, sizga qaraydi | `Settle` |
| Tez va silliq | O'yin narsalari to'plab chiziladi (bitta to'r — bitta buyruq); asosiy oqim kechiksa, qo'lni GL oqimi o'zi yangilaydi | `GlStage`, `Shaders.thingVertex` |
| Mashina haydash noqulay | Gaz avtomatik; bitta qo'lni chapga-o'ngga surish kifoya, mashina o'sha joyga boradi; ikki qo'lda rul ham bor. Eski mashinada ham bitta qo'l surish bilan buriladi | `Race`, `Control.direct`, `Driving` |
| 100 ta o'yin, 5 bosqich | Katalog, qidiruv, turlar, sevimlilar, yulduzlar, natijalar, qoidalar, 3 daraja | `Catalog`, `Hub` |
| Boshqa telefon bilan birga | Bir Wi-Fi/hotspotda serversiz; internet orqali bepul server bilan; kod, taklif, ochiq xonalar, tez o'yin, turnir, qayta ulanish, tayyor iboralar, shikoyat | `net/`, `Session`, `NetPlay` |
| 1000 kishi birga | `score` xonasi: hamma bir xil bosqichni o'ynaydi, jadval jonli; saralash turniri | `Rooms` |
| Do'stga o'rnatish | "Do'stga ilovani yuborish" APK faylni ulashadi | `NetPlay.shareApp` |
| Geympad va klaviatura | Strelka/WASD, A/B, chap stik | `GameView.key`, `stick` |

## O'yin mexanikalari

100 ta o'yin 44 ta alohida mexanika ustiga qurilgan: poyga (10), otishma (10), jang (13), rolli sarguzasht (10), yugurish (5), parvoz (3), sport (6 xil asos), strategiya (minora, zabt etish, qurish), karta (12 ta qoida to'plami), mantiq (10 ta alohida), arkada (7 ta alohida). Bir asosdagi o'yinlar qoida, maqsad, qurol yoki transport, maydon va raqib bilan farq qiladi.

## Bilib qo'yiladigan cheklovlar

- Oyoq va butun gavda kuzatuvi yo'q: telefon kamerasi odatda faqat qo'l va yuzni ko'radi. Ovozli suhbat yo'q.
- Karta o'yinlarida hamma telefon bitta urug'dan hisoblaydi. Ilovani buzib o'zgartirgan odam yopiq kartalarni ko'ra oladi; shu sabab bu do'stlar uchun, sovrinli musobaqa uchun emas.
- Brijda kontra yo'q, preferans hisobi soddalashtirilgan, shaxmatda piyoda doim farzinga aylanadi.
- Poker va yigirma birda faqat virtual ochko bor, pulga almashtirilmaydi.

## Tekshiruv

`:core:test` ichida robot o'yinchi 500 bosqichning har birida 40 soniyagacha o'ynab, xato chiqmasligini tekshiradi; 51 ta harakatli o'yinni yutish mumkinligi sinaladi, navbatli 18 o'yin ikki "telefon"da bir xil yakunlanishi tekshiriladi.
