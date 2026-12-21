# Fix 8: bolalar matematikasi — VIRTUAL MATH WORLD 3D (qayta loyihalandi)

Manba: foydalanuvchining 8-bandi va `prompts/kids-math-world.txt`, `prompts/kids-math-poster.txt` (5 olam, 20 mini-o'yin, haqiqiy joyga aniq joylashadigan AR, uch rejim, deterministik Math Engine, virtual o'qituvchi, moslashuvchan o'rganish, ovoz, ota-ona nazorati, xavfsizlik, oflayn, yutuqlar). 4-banddagi va'da ham shu yerda bajarildi: bolalar o'yinlari (mushuk ham) 1, 2 va ko'p kishi hamda onlayn.

## Nima qilindi

### Math Engine (kernel, `kernel/kids/math/`)
- 5 olam × 4 o'yin = 20 mini-o'yin, har biri 10 daraja: Sonlar olami (ovlash, ko'prik, taqqoslash, bloklardan yig'ish), Amallar shahri (qo'shish, ayirish, ko'paytirish, bo'lish), Geometriya (shakllar, jismlar, simmetriya, quruvchi), Mantiq (labirint, ketma-ketlik, xatoni top, detektiv), Hayotiy matematika (o'lchov, vaqt, do'kon, qurilish maydoni).
- Har savol urug'dan (seed) yasaladi: bir xil urug' — aynan bir xil savol (onlayn o'yinda hamma bir xil savolni oladi). Savolda ID, to'g'ri javob, ruxsat etilgan javoblar, 3–4 variant, tushuntirish, 2–3 bosqichli maslahat va har noto'g'ri variantning xato turi (bittaga adashish, o'nlikni o'tkazish, amalni adashtirish, oyna aksi, birlik, soat strelkalari va h.k., 24 tur).
- Kasrlar, foizlar, noma'lumli tenglamalar, amallar tartibi, soat (o'qish va strelkani qo'yish), chizg'ich (noldan boshlanmagan ham), pul va qaytim, yuza/perimetr/hajm, detektiv iz-dalillari (javob yagonaligi tekshiriladi).
- Javob tekshiruvi faqat `Validator` da (hech narsa taxmin qilinmaydi). Ovoz bilan javob: "o'n uch", "ikkinchisi", "to'qqiz yarim", "soat uchdan o'n besh daqiqa o'tdi", variant nomi.
- 3D modellar kod bilan: hajmli raqam va belgilar (0–9 + − × ÷ = ? < > / : % ( ) ✓), kub, shar, silindr, konus, piramida, prizma, yassi shakllar, soat, chizg'ich, tanga va pul, o'nlik bloklar (kubik, tayoqcha, plita), mevalar, uy, daraxt, darvoza va boshqalar.

### O'yin (ilova, `kids/math/`)
- **Uch rejim:**
  - *Xonamda (AR):* ARCore pol va to'siqlarni topadi, bo'sh joyni o'lchaydi va sahnani shunga moslab kichraytiradi (0.55–1×). Sahna va javob joylari polda ko'rinib turadi, "Shu yerda boshlash" bosilganda qotadi. Bola yurib borib to'g'ri javob ustida ~1 soniya tursa tanlanadi (o'tib ketish tanlamaydi). "🎯" bilan qayta joylash mumkin.
  - *3D olam:* qahramon joystik bilan yuradi, ekranni surib atrofga qaraladi. Har olamning o'z manzarasi bor: uchib yurgan raqamlar, shaharcha, haykal-shakllar, butazor labirint va do'kon rastalari, osmon va bulutlar.
  - *Joyda turib:* yurish shart emas. Pastda rangli javob tugmalari bor, 3D joyni bosish yoki ovoz bilan ham javob beriladi.
- Har rejimda javob uch xil beriladi: joy ustida turish, bosish yoki ovoz (🎤). Tugmalar: 🔊 savolni qayta o'qish, 💡 maslahat (javobni darhol aytmaydi), ⏸ pauza (rejimni almashtirish, qaytadan boshlash).
- **Qurish rejimi:** sonni +1/+10/+100 bloklardan yig'ish, soat strelkasini ±1 soat yoki ±daqiqa bilan qo'yish. Qadam joyida tursa qadam takrorlanadi, ✓ joyi javobni beradi.
- **Javobdan keyin:** to'g'ri javobda joy yashil yonadi, uchqunlar chiqadi va javob sahnada ko'rsatiladi. Xatoda to'g'ri joy yashil miltillaydi va xato turiga mos tushuntirish beriladi. O'qituvchi ovoz bilan aytadi.
- **Moslashuv:** maslahatsiz ketma-ket 3 ta to'g'ri javob — daraja +1, ketma-ket 2 ta xato — daraja −1. Daraja har o'yin uchun eslab qolinadi, boshlang'ich daraja yoshga qarab.
- **Yutuqlar:** 3 yulduzgacha, nishonlar, keyingi olam oldingisida 4 ta yulduz bilan ochiladi. Bosh sahifada eng sust mavzuga tavsiya chiqadi. Sessiya oxirida xulosa: nima o'rganildi va nimani mashq qilish kerak.
- **Kim bilan:**
  - *yolg'iz;*
  - *🤖 Robo do'st:* navbatma-navbat o'ynaydi, 3 darajasi bor (60/75/90% to'g'ri). Robo xonada ham, 3D olamda ham yurib borib javob tanlaydi, adashsa o'qituvchi tushuntiradi, bolaning darajasiga ta'sir qilmaydi;
  - *bir telefonda 2–4 kishi navbat bilan,* har birining hisobi alohida;
  - *onlayn xona (6 kishigacha):* xona egasi o'yinni tanlaydi, hamma bir xil savollarni o'z telefonida yechadi, jamoa hisobi ko'rinadi. Kech kirgan ham qo'shiladi.
- **Ota-ona paneli** (kattalar misoli bilan ochiladi):
  - yosh, kunlik vaqt (15–90 daqiqa yoki cheklovsiz, bugunga +15);
  - ovoz va tushuntirish matni;
  - "faqat joyda turib" (AR va yurish o'chadi), hamma olamlarni ochish;
  - hisobot: to'g'ri javob foizi, mavzular bo'yicha o'zlashtirish, ko'p uchragan xatolar, oxirgi o'yinlar;
  - natijalarni o'chirish.
- **Xavfsizlik (AR):**
  - kuniga bir marta eslatma beriladi (bo'sh joy, zinapoya va eshik yonida emas, kattalar yonida);
  - o'yin davomida ogohlantirish chiqadi: maydondan chiqsangiz, devor yoki mebelga yaqinlashsangiz, yugursangiz yoki kuzatuv yo'qolsa;
  - vaqt tugaganda o'yin dam olishni taklif qiladi.
- **Maxfiylik:** ism, rasm va joylashuv so'ralmaydi. Natijalar faqat telefonda saqlanadi. Reklama, xarid va begonalar bilan chat yo'q.

### Mushuk Mosh: birga o'ynash
- Onlayn xonada hamma xona egasining mushugini birga boqadi: ovqat, yuvish, silash, ip to'p, uxlatish, do'kon. Holatni xona egasi yuritadi va har 0.4–3 soniyada hammaga yuboradi. Yurakcha, sakrash va "Ali ovqat berdi" kabi effektlar hammada ko'rinadi.
- Bir telefonda navbat bilan baliq tutish musobaqasi o'ynaladi, hisob yuqorida ko'rinadi.

## Qanday tekshirildi
- Kernel JVM sinovlari: 221 tadan 221 tasi o'tdi.
  - MathWorldTest (14 ta):
    - 20 o'yin × 10 daraja × 60 urug' = 12 000 savolning to'g'riligi;
    - mustaqil hisoblagich bilan arifmetika;
    - tenglamalar, detektiv javobining yagonaligi, soat, simmetriya, kub sanash, ko'prik qoidasi, do'kon jami;
    - so'z bilan sonlar (2500 gacha), vaqt va tartib so'zlari;
    - ovozli javob ≥85%;
    - 3D modellarning to'g'riligi.
  - MathPlayTest (7 ta):
    - yulduz va moslashuv, sessiya, saqlash va olam ochilishi, o'qituvchi xulosasi;
    - javob joylari bir-biriga tegmasligi va bosish nuri;
    - joyda turish tanlaydi, yurib o'tish tanlamaydi (simulyatsiya);
    - xonaga moslash.
- `:v5:assembleDebug` va `:v5:lintDebug` — 0 xato.
- 3D sahnalar ilovadagi shaderlar bilan WebGL2 sahifada chizilib ko'rildi. AR rasmida fon kamera emas, sinov rasmi. Rasmlar:
  - `img/fix8-sonlar-3d.png`, `img/fix8-togri-javob.png`, `img/fix8-soat-qurish.png`;
  - `img/fix8-ar-bloklar.png`, `img/fix8-simmetriya.png`.

## Halol cheklovlar
- Telefonda hali sinalmagan. Ayniqsa tekshirish kerak:
  - ARCore'da joy tanlash (telefon gavdadan ~22 sm oldinda deb hisoblanadi);
  - to'siq ogohlantirishi;
  - ekran yozuvlarining o'lchami.
- AR xavfsizligi kafolatlanmaydi: ARCore hamma to'siqni (oyoq ostidagi o'yinchoq, ochiq eshik) topa olmaydi. Shuning uchun eslatma va kattalar nazorati shart.
- Faqat o'zbek tilida. Promptdagi rus va ingliz tillari hali yo'q.
- O'qituvchi oflayn qoidalar asosida ishlaydi (maslahat zinapoyasi, xato turiga mos tushuntirish). Erkin savol-javob qiladigan bulutli AI yo'q.
- Chizg'ich va ba'zi narsalar ko'rinishi uchun kattalashtirilgan (haqiqiy o'lchamda emas).
- Grafika kod bilan yasalgan oddiy shakllardan iborat (tayyor 3D modellar, soyalar xaritasi yo'q). Yumshoq soyalar dog' bilan beriladi.
- Onlayn o'yinda har kim o'z tezligida yechadi (savollar bir xil). Bir vaqtda bir joyga yugurish musobaqasi yo'q, chunki bolalar uchun xavfsizroq.
