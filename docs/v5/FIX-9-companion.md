# Tuzatish 9: yuz va ovozdan taniydigan suhbatdosh

Foydalanuvchi talabi: "odam bilan suhbatlashib, u haqida ma'lumotlarni eslab qolsin, ko'rinishi va ovoziga qarab
unga kim deb murojaat qilishni o'rgana olsin, keyingi safar kim ekanini tushunib, ismini aytib suhbatlashsin".

Bosh sahifada yangi bo'lim: **"Suhbatdosh: yuz va ovozdan taniydi"**.

## Nima qilindi

### Yuzdan tanish (oflayn, internet kerak emas)
- `v5kernel/companion/FaceNet.kt` — ResNet-29 yuz tarmog'i, toza Kotlin. Og'irliklar: dlib face recognition v1
  (CC0), face-api.js porti (MIT), `v5/src/main/assets/face/` (6.4 MB). Natija: 128 son, bir odamda masofa kichik.
- `FaceChip.kt` — yuzni tekislash: MediaPipe yuz to'ridagi 5 nuqta (ko'z burchaklari, burun osti) dlib andozasiga
  keltiriladi. Bosh qiyshiq, yaqin yoki uzoq bo'lsa ham bir xil 150×150 surat chiqadi. Ko'zgu kadr o'zi aniqlanadi.
  Sifat tekshiruvi: yuz kichik, yonboshdan, qorong'i yoki xira bo'lsa tanishga berilmaydi va ekranda maslahat
  chiqadi ("Yaqinroq keling", "Kameraga to'g'ri qarang").
- `TrackingEngine.faceCrop` — kuzatuv kadridan yuz atrofi (≈0.35 s da bir) olinadi. FaceNet alohida oqimda
  ishlaydi: odam tanilguncha ≈0.7 s da bir, tanilgach 2.5 s da bir. Asosiy oqim kutmaydi.

### Ovozdan tanish
- `VoskSpeech`: Vosk speaker modeli (`vosk-model-spk-0.4`, Apache 2.0, ≈13 MB) ixtiyoriy yuklanadi. Har gapda
  x-vektor (`spk`, `spk_frames`) olinadi.
- Ovoz faqat yetarlicha uzun gapdan olinadi (≥120 kadr). Kosinus o'xshashlik ≥0.72 bo'lsa ovozdan taniydi,
  0.58–0.72 oralig'ida "Siz ... misiz?" deb so'raydi.
- Yuz ko'rinmasa ham ovozdan taniydi. Yuzi ko'rinib turgan tanish odam gapirsa, ovozi o'zi o'rganiladi.

### Xotira va suhbat (`Hamroh.kt`, `UzFacts.kt`, `People.kt`)
- **Notanish odam:** "Ismingiz nima?" → "Sizga qanday murojaat qilay: Alisher, Alisher aka, Alisher opa yoki
  boshqacha?" (jins taxmin qilinmaydi, odamning o'zidan so'raladi) → rozilik: "Yuz va ovoz belgilarini faqat
  shu telefonda saqlab qo'yaymi?".
- **Tanish odam:**
  - Vaqtga qarab salomlashadi va ismini aytadi.
  - Necha kun ko'rinmaganini aytadi.
  - "Eslab qol, ertaga imtihonim bor" eslatmasini keyingi kuni so'raydi.
  - Oldingi kayfiyatini so'raydi.
  - Tug'ilgan kuni bo'lsa tabriklaydi.
- **O'rtacha o'xshash yuz:** "Siz Alisher akamisiz?" deb so'raydi. "Ha" desa, yangi surat o'rganiladi va keyingi
  safar ishonchliroq taniydi.
- **Eslab qoladi:**
  - ism va murojaat, yosh;
  - shahar va qayerdanligi, kasb va ish joyi, o'qish va sinf;
  - yaxshi ko'rgan va yoqtirmagan narsalari, "sevimli taomim palov";
  - farzandlar, qarindoshlar ismi, uy hayvoni, tug'ilgan kun;
  - kayfiyat, "eslab qol ..." eslatmalari.
- **So'rasa aytadi:** "men haqimda nima bilasan", "ismim nima", "qayerda yashayman", "kimlarni taniysan".
- **Boshqarish:**
  - "Adashding, men Aziz emasman": shu suhbatda o'rganilgan noto'g'ri suratlar o'chiriladi va ismi qayta so'raladi.
  - "Menga Ali aka deb murojaat qil", "ismimni Vali deb o'zgartir", "yoshimni unut".
  - "Meni unut" tasdiqdan keyin hammasini o'chiradi.
- Boshqa odam kelib o'tirsa, buni sezadi (yuz 2 marta ketma-ket mos kelmasa) va u bilan alohida tanishadi.
- **Tushunilmagan gap:** quruq "tushunmadim" demaydi, suhbatni davom ettiradi yoki bilmagan narsasini so'raydi.
  Gap aniq Pegasus buyrug'i bo'lsa ("orqaga", "soat necha"), Pegasus uni bajaradi.
- **Mikrofon:** javobdan keyin o'zi yana yoqiladi (Pegasus `Conversation`). Jim qolinsa, 2 marta qayta tinglaydi.
- **"Odamlar" oynasi:** har odam haqida bilganlari, nechta yuz va ovoz belgisi borligi, o'chirish va
  "Hammasini o'chirish".
- **Maxfiylik:**
  - Hammasi `files/companion/people.txt` da, faqat telefonda.
  - Rozilik bo'lmasa, yuz va ovoz belgilari faylga yozilmaydi, faqat shu suhbat davomida xotirada turadi.
  - Rozilik bermagan odamni keyingi safar ismini aytganda eslaydi.

## Sinovlar (raqamlar)
- **Kernel JVM sinovlari:** 232/232 o'tdi, shulardan `CompanionTest` 11 ta. Ular:
  - tfjs bilan bir xillik;
  - tekislash (25°, −35°, ko'zgu kadr);
  - 40 dan ortiq o'zbekcha ibora;
  - tanishuv → rozilik → ertasi kuni tanib, ismi va eslatmasi bilan salomlashish → saqlash va qayta ochish;
  - so'rash va o'rganish;
  - 40 notanish odamdan hech biri tanish deb olinmadi;
  - noto'g'ri tanishni tuzatish;
  - unutish;
  - rozilik bermaganda faylda biometrika yo'qligi;
  - ovozdan tanish;
  - boshqa odam o'tirishi.
- **FaceNet ↔ face-api.js (tfjs, brauzerda):** bir xil kirishda eng katta farq 3.5·10⁻⁶. Arxitektura aynan bir xil.
- **Tezlik (kompyuter JVM):** 77 ms (1 oqim), 37 ms (4 oqim). Telefonda o'lchanmagan: taxminan 0.2–0.8 s
  (2 oqim). Ekranda "ms" bilan ko'rinadi.
- **Haqiqiy suratlar** (face-api demo suratlaridagi 22 yuz; sun'iy o'zgarishlar: qorong'i, yorug', shovqin, xira,
  kichik, 20° burilgan, JPEG 30%, ko'zgu, nuqta xatosi):
  - bir yuzning variantlari orasidagi masofa ko'pi bilan 0.38;
  - turli odamlar orasidagi eng kichik masofa 0.46.
- **Hamroh qarori shu suratlarda:**
  - Tanishlar: 66 urinishdan 66 tasi to'g'ri tanildi, boshqa odam deb olinmadi.
  - Notanishlar: 44 urinishdan 0 tasi tanish deb olindi, 13 tasida "Siz ... misiz?" deb so'raldi (javob "yo'q"
    bo'lsa tanishadi).
- APK yig'ildi, lint 0 xato.

## Halol cheklovlar
- **Telefonda hali sinalmagan:** tezlik, old kamera sifati, yorug'lik. Chegaralar (0.40/0.48/0.55) suratlarda
  tanlangan, haqiqiy hayotda (boshqa kun, ko'zoynak, soqol, qorong'i xona) masofa kattaroq bo'lishi mumkin. Shunda
  u ko'proq "Siz ... misiz?" deb so'raydi va har "ha" javobidan o'rganib boradi. Diagnostika qatorida masofa
  ko'rinadi, kerak bo'lsa chegara o'zgartiriladi.
- **Suratdan aldash himoyasi yo'q:** odamning rasmi ko'rsatilsa, uni o'sha odam deb tanishi mumkin. Bu bank
  darajasidagi himoya emas, suhbat uchun tanish.
- **Model cheklovi:** dlib modeli ba'zi guruhlarda (yosh bolalar, egizaklar, o'xshash qarindoshlar) kuchsizroq.
- **Ovozdan tanish uchun ikkala Vosk modeli kerak:** oflayn o'zbekcha nutq (≈50 MB) va ovoz modeli (≈13 MB),
  bo'limdagi tugma bilan yuklanadi. Tizim tanib olgichida (Google) ovoz belgisi berilmaydi. Ovoz chegaralari
  haqiqiy ovozlarda sinalmagan.
- **Suhbat qoidalarga asoslangan,** katta til modeli emas. Tushunmagan gapda suhbatni davom ettiradi, lekin har
  qanday mavzuda erkin gapira olmaydi. Tanib olish sifati mikrofon va shovqinga bog'liq.
- **Bir vaqtda bitta yuz kuzatiladi.** Faqat shu bo'lim ochiq turganda ishlaydi, fonda yuz kuzatilmaydi.
- APK hajmi ≈6 MB ga oshdi (yuz modeli).
