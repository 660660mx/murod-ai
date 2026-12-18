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

## 2-bosqich: qolgan bandlar

### Bosish va yozish
- **Qarab turib yozish** (yoqilgan): qo'l havo klaviaturasidagi tugma ustida 0,65 soniya tursa, tugma chimchilamasdan bosiladi.
  Tugma atrofida to'layotgan halqa ko'rinadi. Bir harfni ikki marta yozish uchun biroz kutish kifoya.
- **Avtomatik tuzatish**: bo'sh joy bosilganda bitta harf xatosi tuzatiladi (masalan "salpm" → "salom").
  Asl so'z takliflar qatorida qoladi: uni bossangiz, qaytib keladi.
  Qisqa so'zlar, raqamlar, bosh harfli qisqartmalar va parol maydonlariga tegilmaydi.
- **Qarab turib bosish** (ixtiyoriy, Yana → sozlama): menyu va tugmalar ustida qo'l 1 soniya qimirlamasa, ular bosiladi.
  Bu chimchilash qiyin bo'lganlar uchun.

### Brauzer
- **Aqlli manzil qatori**: yozish bilan tagida takliflar chiqadi:
  - saytni ochish;
  - tarix va xatcho'plardagi mos sahifalar (ko'p va yaqinda ochilgani yuqorida);
  - qidirish.
  Hammasi telefonning o'zida hisoblanadi.
- **Yangi bosh sahifa**:
  - tezkor tugmalar: 3D, O'yinlar, Dunyo, Qurish;
  - eng ko'p ochiladigan 8 ta sayt katagi (har saytdan bittasi);
  - ochiq tablar, xatcho'plar va tarix.
- **Tartibli tablar**: bir saytdagi tablar yonma-yon turadi. Takror tablar bo'lsa, ularni bir bosishda yopish taklif qilinadi.

### AIRTE X — dunyoni boshqacha ko'rish
Xona rejimida orqa kamera tasviriga 10 ta uslub qo'llanadi:
- Tabiiy
- Multfilm
- Neon qirralar
- Tungi ko'rish
- Issiqlik xaritasi
- Eskiz
- Piksel
- Kino
- Suv osti
- Retro

Uslublarni **Yana → Dunyo ko'rinishi** yoki bosh sahifadagi "Dunyo" tugmasidan tanlaysiz.
Uslub GPU'da qo'llanadi: tasvir telefondan chiqmaydi va saqlanmaydi.

Qaysi telefonda qancha ishlaydi:
- Android 13 va yangilarida 10 ta uslubning hammasi to'liq ishlaydi.
- Eski telefonlarda faqat rangga asoslangan uslublar ishlaydi: Tungi ko'rish, Kino, Suv osti va Retro. Ular soddaroq ko'rinadi.
- ARCore fonida ham hammasi ishlaydi.

### Qurish maydoni
- **Materiallar:**
  - g'isht (2×1, buriladi) va lego (2×2, tugmachali);
  - shakllar: kub, shar, silindr, konus;
  - oqib to'kiladigan **qum** va sekin oqadigan, chayqaluvchi **slaym**.
- **Boshqaruv:**
  - yarim shaffof soya bo'lak qayerga tushishini ko'rsatadi; chimchilash — qo'yish;
  - qum va slaym chimchilab turilganda to'kiladi;
  - ikkinchi qo'l bilan chimchilash — o'chirish;
  - "Orqaga qaytarish", "Namuna: uy" va "Hammasini tozalash" bor.
- **O'yin maydoni**: "Sharcha tashlash" — sharcha qurilgan narsa bo'ylab dumalaydi, uni savatga yetkazing.
- Qurilgan narsa saqlanadi va keyingi ochilishda joyida turadi.
- Xona rejimida (orqa kamera) qurilish xonangiz ustida ko'rinadi.

### Tennis — yuzma-yuz
Do'st bilan bitta maydonda real vaqtda o'ynaysiz. Ikkalangiz ham o'zingizni yaqin tomonda ko'rasiz.
- Har zarba raqib telefoniga yuboriladi.
- Ochkoni to'pni qabul qilgan tomon hal qiladi: ikki telefondagi hisob doim bir xil.

## 3-bosqich: yuzma-yuz o'yinlar, skaner va video studiya

### Do'st bilan bitta maydonda (real vaqt)
- **Futbol: penalti**: biringiz tepadi, ikkinchingiz darvozani qo'lingiz bilan qo'riqlaysiz, keyin almashasiz.
  Zarbani darvozabonning telefoni hal qiladi, hisob ikki telefonda bir xil bo'ladi.
- **Kamera konter (Reality Strike)**: har biringiz raqibni o'z xonangizda golografik avatar sifatida ko'rasiz.
  - Avatarga tegish uni 1 energiyadan mahrum qiladi; 3 ta tegishda u 3 soniyaga muzlaydi.
  - Ikki ochiq kaft — qalqon, tegishni qaytaradi.
  - 5 ta muzlatish — g'alaba.
  - Haqiqiy odam hech qachon nishon emas: kamera faqat fon.
- **Matematika**: 4 kishigacha jonli poyga, hamma bir xil savollarni oladi.
  Bot bilan o'ynaganda u bolaga moslashadi: bola ko'p adashsa sekinlashadi.

### 3D skaner (VIDEO23D ning telefondagi qismi)
ARCore chuqurligi bor telefonda buyum yoki xona atrofida telefonni aylantirasiz, rangli 3D nuqtalar buluti yig'iladi.
- Uni ilovaning o'zida aylantirib ko'rish mumkin.
- Uni `.ply` faylga saqlab ulashish mumkin: uni Blender, MeshLab va onlayn 3D ko'ruvchilar ochadi.
- Hammasi internetsiz.

Cheklov: bu nuqtalar buluti, silliq sirt (mesh) emas. Videofayldan to'liq 3D yasash (COLMAP, Gaussian splatting) kuchli kompyuter yoki bulutli GPU talab qiladi.

### Video studiya
**Yana → Video studiya** ekranni videoga yozadi: kamera uslublari, 3D va o'yinlar bilan.
- Android har safar ruxsat so'raydi.
- Yozuv davomida bildirishnoma turadi, uni bossangiz yozuv to'xtaydi.
- Video Galereya → Movies / 3D M1 papkasiga tushadi.

## Hali yo'q
- Konter 5×5 da do'stlar bilan faqat ochko bellashuvi bor: bitta xaritada 10 kishilik jonli otishma telefonlarning o'zida ishonchli ishlamaydi.
- Videoni kesish yoki montaj qilish yo'q: faqat yozish.
