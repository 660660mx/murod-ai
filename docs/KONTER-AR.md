# Konter AR — 1-bosqich

Xonangizda yurib va burilib o'ynaladigan otishma. O'yinlar → Konter → **Konter AR**.

## Qanday o'ynaladi
- O'yin ochilganda ilova o'zi **Xona rejimi**ga o'tadi: orqa kamera yoqiladi, ARCore bo'lsa telefon joylashuvi kuzatiladi.
- Telefonni qaratgan joyingizda nishon turadi.
  - O'q uzish: ekranga bosing yoki chimchilang. Bosib tursangiz, ketma-ket otiladi.
  - Nishon raqibga 3° yaqinlashsa, unga o'zi yopishadi.
- Siz turgan joy atrofida polga 7 ta pana quti qo'yiladi.
  - Ular o'qni to'sadi.
  - Raqiblar ularni aylanib o'tadi.
- Raqiblar animatsiyali skelet jangchilar va 6–9 m narida, har tomondan, ko'pincha orqangizdan chiqadi.
  Ekran chetidagi rangli strelka ko'rinmayotgan raqib qaysi tomonda ekanini ko'rsatadi.
  - **Skelet sehrgar:** 4 m da to'xtab, energiya shari otadi. Qadam tashlasangiz yoki egilsangiz, shar sizga tegmaydi.
  - **Skelet jangchi:** yugurib kelib, musht uradi.
- Boshga tekkan o'q ikki baravar kuchli.
- 4 soniya zarba yemasangiz, joningiz tiklanadi.
- 5 ta bosqich bor. 5-bosqichda katta skelet sarkarda chiqadi va u ataylab qiyin.

## ARCore bo'lmasa
Qo'l (yoki barmoq) nishonni yuritadi. Qo'lni ekranning chap yoki o'ng chetiga olib borsangiz, burilasiz. O'yin virtual xonada bo'ladi.

## Modellar
Skeletlar KayKit Skeletons to'plamidan olingan: Kay Lousberg (kaylousberg.com), CC0 litsenziyasi
(`app/src/main/assets/models/LICENSE-KayKit.txt`).
Animatsiyalar o'yin ochilganda kadrlarga pishiriladi (taxminan 77 kadr, 19 MB).

## 2-bosqich: real do'stlar bilan, jamoa bo'lib (bajarildi)
- **O'yinga kirish:** Konter AR → Do'stlar bilan. 2–6 kishi kiradi va avtomatik ikki jamoaga bo'linadi.
  Ulanish serversiz: yaqindagilar Bluetooth orqali, uzoqdagilar kod orqali.
- **Belgi:** har o'yinchida o'z belgisi bor (Konter AR → **Mening belgim**). Bu shaxsiy kodli katta QR.
  Uni A4 qog'ozga butun bet qilib chop etib ko'krakka yopishtirasiz yoki ikkinchi telefonda ko'rsatasiz.
- **Tanish:** kamera belgini sekundiga taxminan 8 marta qidiradi (ZXing, internetsiz).
  - Belgi atrofida ramka chiqadi: qizil — raqib, ko'k — sherik. Ramka ustida raqibning energiyasi ko'rinadi.
  - Nishon belgi yoki tana ustida turganda o'q uzsangiz, tegish o'sha o'yinchining telefoniga boradi.
- **Qoidalar:**
  - Raqib belgisiga 3 marta tegsangiz, u 4 soniya muzlaydi: o'q uza olmaydi, ekrani ko'kka bo'yaladi.
  - 10 ta muzlatgan jamoa yutadi. Vaqt 5 daqiqa.
  - Sherikka o'q o'tmaydi.
  - **Belgisiz odamga o'q hech qachon tegmaydi.**
- **Hisob:** tegishni faqat nishonga olingan o'yinchining o'z telefoni qabul qiladi va hammaga xabar beradi, shuning uchun hisob hamma telefonda bir xil.
- **Haqiqiy pol:** ARCore polni topsa, panalar va raqiblar haqiqiy polga tushadi.

Sinov: ikki "telefon" butun jamoaviy o'yinni o'ynadi — hisob 10:0 ikkalasida bir xil chiqdi, begona belgi hech kimga tegmadi.

Cheklov:
- QR belgi taxminan 3–4 metrgacha o'qiladi. Qorong'ida, juda qiya burchakda yoki belgi buklansa, o'qilmaydi.
- Har telefon o'z xonasini alohida ko'radi. Skelet raqiblar bilan hamkorlikdagi rejim (hammaga bitta umumiy dushman) Google Cloud Anchors kalitini talab qiladi, shuning uchun hozircha qo'shilmagan.

## 3-bosqich: qurollar, granata, ovozlar (bajarildi)

### Qurollar
Ekranning pastki chap burchagiga bossangiz, qurol almashadi:

| Qurol | Xususiyati | O'q soni |
|---|---|---|
| Avtomat | tez otadi | 30 |
| Snayper | bitta o'q skeletni yiqitadi, nishon doirasi bor | 5 |
| Drobovik | 7 ta sochma, yaqinda kuchli | 6 |

- O'q tugasa, qurol o'zi qayta o'qlanadi. Ekranning pastki o'rtasiga bossangiz, qo'lda qayta o'qlaydi.
- Ekranda qurol nomi va qolgan o'qlar soni ko'rinadi.

### Granata
- Ekranning pastki o'ng burchagiga bossangiz, granata yoy bo'ylab otiladi va 1,6 soniyada yoki polga tekkanda portlaydi.
- Portlash 3 metr atrofdagi skeletlarni yiqitadi. Juda yaqin tursangiz, sizga ham tegadi.
- Har bosqichda 3–5 ta granata beriladi.
- Do'stlar bilan o'yinda granata yo'q: belgilar uchun portlash joyini aniqlab bo'lmaydi.

### Ovozlar
Telefonning o'zida yaratiladi, ilovada ovoz fayllari yo'q:
- har qurolning o'z otish ovozi;
- qayta o'qlash, o'q tugaganda "chiq" ovozi;
- portlash, tegish va muzlash ovozlari.

## Keyingi bosqichlar
4. Futbol AR qo'shildi (`docs/FUTBOL-AR.md`).
