# 3D M1 — 4.0 (1-bosqich)

## O'yinlar: kam, lekin puxta
100 ta o'yin olib tashlandi. Qoldi va qayta ishlandi:

| O'yin | Bosqichlar | Raqib |
|---|---|---|
| Shaxmat | 5 (farzinsiz raqibdan 10 daqiqalik finalgacha) | bot yoki do'st |
| Shashka (rus qoidalari) | 5 | bot yoki do'st |
| Tennis | 5 maydon | bot, do'stlar bilan ochko bellashuvi |
| Futbol: penalti | 5 | bot, do'stlar bilan ochko bellashuvi |
| Konter: 5×5 | 5 xarita | bot jamoalar, do'stlar bilan ochko bellashuvi |
| Kamera konter (yangi) | 5 | xonangiz ustida uchadigan virtual energiya dronlari |
| Matematika, bolalar uchun (yangi) | sanash, qo'shish, ayirish, ko'paytirish, aralash poyga | bot yoki do'st bilan poyga |
| Stol tennisi (qo'l — raketka) | 5 | bot |
| Pianino (o'n barmoq) | 5 kuy + erkin chalish | — |

Kamera konterda nishon faqat virtual dron. Kamerada ko'rinayotgan odam hech qachon nishon bo'lmaydi.
Ikki ochiq kaftni oldinga tutsangiz, qalqon dron sharlarini qaytaradi.

## Do'stlar bilan: o'z serverimiz kerak emas
**Xona ochish** bosilganda telefon uy egasi bo'ladi va bir vaqtda uch yo'l bilan topiladi:

1. **Yaqindagilar** (internet va router shart emas): Google Nearby Connections, ya'ni Bluetooth va Wi-Fi Direct.
   Do'stingiz **Yaqindagilarni qidirish** ni bosadi va sizning ismingizni bosadi.
2. **Bir Wi-Fi yoki hotspot**: avvalgidek, manzil orqali.
3. **Uzoqdagilar**: 8 belgili taklif kodi (masalan `HK7Q-M9XA`) yoki `m1oyin://j/…` havolasi.
   Xabarlar ochiq MQTT pochtasi (HiveMQ, EMQX yoki Eclipse) orqali o'tadi.
   Ular AES-GCM bilan shifrlangan, kalit koddan chiqadi va hech qayerga yuborilmaydi.
   Pochta faqat shifrlangan baytlarni ko'radi.

Mehmon kirgach, uy egasining ochiq xonasiga o'zi qo'shiladi.

## Halol cheklovlar
- **Internet orqali o'yin.** Internet orqali ikki telefon bir-birini uchrashuv nuqtasisiz topa olmaydi.
  Biz bepul ochiq pochtalardan foydalanamiz: ular bizniki emas va ba'zan band bo'lishi mumkin.
  Shuning uchun uchta pochta zaxirada turadi.
- **Yaqindagi o'yin.** Google Play xizmatlari va Bluetooth ruxsatini talab qiladi.
- **Ko'p kishilik xona.** Uy egasining telefoni xona serveri vazifasini bajaradi: ilova ochiq tursin.
  Tavsiya: 8 kishigacha.
- **Ochko bellashuvi.** Tennis, penalti va konterda do'stlar bir xil bosqichni bir vaqtda o'ynaydi va ochko bellashadi.
  Bir maydonda yuzma-yuz jonli sinxron hali yo'q: bu keyingi bosqichda.

## Sinovlar
- 4 ta relay sinovi: sinov MQTT pochtasi orqali ikki "telefon" butun shaxmat partiyasini o'ynadi. Uchala holat tekshirildi:
  - oddiy aloqa;
  - har xabar ikki marta keladi (takrorlar tashlanadi);
  - aloqa o'yin o'rtasida uziladi (o'zi tiklanadi).
- Pochta saqlagan baytlarda ism ham, buyruq ham ochiq ko'rinmadi.
- Har bir o'yin 5 bosqichda robot bilan yutib ko'rildi.

Haqiqiy telefonda, haqiqiy ochiq pochta va Nearby bilan hali sinalmagan.

## Keyingi bosqichlar
2. Bosish va yozishni yanada osonlashtirish.
3. Brauzerni qayta loyihalash.
4. AIRTE X: kamera orqali dunyoni boshqacha ko'rish uslublari.
5. Qo'l bilan qurish: qum, slaym, g'isht, lego va o'yin maydoni.
6. 3D dunyo.
7. Tennis va futbolda yuzma-yuz jonli o'yin.
