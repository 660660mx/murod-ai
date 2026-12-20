# Tuzatish 5: Konter kamera — pro darajada qayta qurildi

Manba: foydalanuvchining 2-fikri (5-band) va `docs/v5/prompts/konter-reality-world.txt` (REALITY WORLD AI).
Unity ishlatilmadi (bu muhitda yig'ib bo'lmaydi): hammasi Kotlin + ARCore + OpenGL ES 3, mantiq `v5kernel` da va JVM sinovlari bilan qoplangan.

## Nima o'zgardi

### Harakat (kernel `konter/Movement.kt` — MovementOrchestrator)
- Ikki tizim birlashtirildi: **real** (ARCore yoki qadam sensori) va **virtual** (joystik, ekranni surib burilish, sakrash, cho'kish).
- Uslublar: "Yurib + joystik" (asosiy), "Faqat joystik (o'tirgan joyda)", "Faqat yurib".
- Real qadam ×1 / ×2 / ×4 (kichik xonada katta xaritada yurish uchun).
- Kuzatuv yo'qolsa yoki ARCore bir kadrda 1.5 m dan ko'p "sakrasa" — e'tiborsiz, o'yinchi teleport bo'lmaydi.
- Devor va yashiklar bo'ylab sirpanadi (bo'laklab tekshiriladi — yupqa devordan o'tib ketmaydi).
- Sakrash faqat virtual (≈0.5 m), real sakrash shart emas. Cho'kish — tugma yoki real cho'kish (ARCore ko'z balandligi).

### Boshqaruv ekrani (`v5/konter/Controls.kt`, `KonterScreen.kt`)
- Chap pastda **suzuvchi joystik** (qayerga bossangiz o'sha markaz), o'ng tomonni **surib burilish**.
- **OT tugmasini bosib turib surish** — o'q uzayotganda nishonni to'g'rilash (mobil FPS uslubi).
- SAKRASH, CHO'K (yoqib-o'chirish), O'QLASH, QUROL, GRANATA, NISHON (snayperda kamera ham kattalashadi), **pauza menyusi** (sezgirlik, harakat uslubi, chiqish).
- Ko'p barmoq: har tugma va joystik o'z barmog'ini alohida oladi.
- Ovoz: "cho'k", "sakra", "pauza" buyruqlari qo'shildi.

### Xaritalar (kernel `konter/Arena.kt`, `RoomScan.kt`)
- **Kvartira** (10×15 m), **Ombor** (20×26 m, konteynerlar), **Hovli** (28×31 m).
- **Mening xonam**: ARCore pol, devor va mebel tekisliklarini skanerlaydi → haqiqiy devorlar va stol/divan o'yinda
  o'q, ko'rish va botlarni to'sadi; yashiklar xonaga yo'lni to'smaydigan qilib qo'yiladi; dushman chiqadigan joylar —
  uydan eng uzoq, yurib borsa bo'ladigan kataklar. Qiya devorlar 0.25 m lik bo'laklarga bo'linadi (xonani yopib qo'ymaydi).
- Har xarita avtomatik tekshiriladi: spawnlar ochiq, uy ↔ dushman ↔ nuqtalar orasida yo'l bor, yashirinadigan joy bor.

### Rejimlar va botlar (kernel `konter/Konter.kt`)
- **Bomba** (avvalgidek, iqtisod, xarid), **Jamoaviy jang** (3 s da qayta tug'ilish, 25 o'ldirish), **Omon qolish**
  (to'lqinlar, har to'lqin kuchliroq: qurol, zirh, granata, bot darajasi oshadi).
- Botlar: ko'radi, **eshitadi** (o'q 30 m, yugurish 7 m), jamoasiga **xabar beradi** (dushman qayerda ko'rilgani, 0.6 s kechikish),
  **granata otadi** (ballistik burchak, ko'rinmagan dushmanga), tiqilib qolsa yo'lini almashtiradi, panaga yashirinadi.
- Qayta tug'ilganda 1.5 s himoya.

### 3D render (`v5/konter/KonterGl.kt`, OpenGL ES 3.0)
- Avval Canvas bilan 2D chizilardi — endi haqiqiy 3D: yorug'lik (yarim shar + quyosh + yaltiroq), protsedural materiallar
  (yog'och taxta, beton, qovurg'ali temir), yerdagi yumshoq soyalar, A/B nuqta halqalari, o'q izlari, olov va portlashlar.
- **Odamlar skeleti** (kernel `konter/Rig.kt`): 15 qism, yurish/yugurish (tayanch oyoq yerda sirpanmaydi), cho'kish,
  otganda tepki, yiqilish; qo'llar ikki bo'g'imli IK bilan qurolni ushlaydi.
- **Qo'ldagi qurol**: tepki, o'qlash, qadam tebranishi, og'iz olovi; tik ekranning tor ko'rish burchagiga moslangan.
- ARCore'da kamera fonidan keyin xuddi shu kadrda, eng yangi kamera holati bilan chiziladi (kechikish yo'q).
  Sensor rejimida — kamera ustidagi shaffof GL qatlam (alfa to'g'ri aralashtiriladi).
- **ARCore chuqurligi** (telefon qo'llasa): haqiqiy narsalar virtual narsalarni to'sadi (stol ortidagi bot stol bilan yopiladi).
- **Yorug'lik baholash**: qorong'i xonada virtual narsalar ham qorong'iroq.

### Sifat (kernel `konter/Quality.kt`)
- Telefon xotirasi, yadrolari, ARCore va haroratiga qarab Yengil / O'rta / Yuqori; qo'lda tanlash ham mumkin.
- O'yin davomida telefon qizisa (thermal ≥ 3) bir pog'ona pasayadi: chuqurlik va soyalar o'chadi.

## Sinovlar (raqamlar bilan)
- Kernel sinovlari: **180 / 180** o'tdi (yangi: KonterProTest 12, RigTest 4, RoomScanTest 3, QualityTest 1).
- Harakat: joystik, real yurish masshtabi va burilishi, kuzatuv yo'qolishi, sakrash, devor bo'ylab sirpanish, ko'rish matritsasi.
- Xaritalar: 3 ta xarita + 50 xil "Mening xonam" + 40 xil tasodifiy burilgan xona (4.2×5.6 m, stol bilan) — hammasi `validate` dan o'tdi.
- Botlar: 3-daraja 1-darajaga qarshi 40 raunddan **40** tasini yutdi; tiqilib qolib yo'l almashtirish o'rtacha 0.8 marta/raund.
- Jamoaviy jang (3×3 bot): 63 s, 17 qayta tug'ilish, 9:10. Omon qolish (taqlid qilingan o'yinchi + 1 bot): 5-to'lqingacha, 102 s.
- Skelet: tayanch oyoq sirpanishi 0.046 / 0.127 / 0.271 m/s (1.2 / 2.5 / 4.0 m/s yurishda), oyoq yerda (0.000 m), qo'llar quroldan < 0.3 m.
- 3D shaderlar brauzerda (WebGL2, aynan o'sha GLSL) chizib tekshirildi: kompilyatsiya xatosiz, rasm: `img/fix5-konter-3d.png`
  (fon — kamera o'rniga oddiy gradient).
- Ilova: `assembleDebug` muvaffaqiyatli, lint 0 xato.

## Telefonda sinalmagan (halol)
- Haqiqiy ARCore chuqurligi bilan to'sish, yorug'lik baholash, "Mening xonam" skaneri — telefonsiz sinab bo'lmaydi.
- Kadr tezligi (60 fps maqsad) o'lchanmagan; sifat profillari shuning uchun ehtiyotkor tanlangan.
- Sensor rejimida GL qatlami kamera ustida (setZOrderMediaOverlay) — ba'zi telefonlarda tartib boshqacha bo'lishi mumkin.

## Promptdan qilinmagan qismlar (keyingi bosqich)
REALITY WORLD AI promptidagi 12 rejimdan otishmaga tegishlilari qilindi (Survival, Multiplayer — jamoaviy jang, bomba).
Qilinmagan: portallar, AI dunyo generatori, jumboq/qurilish/jonzotlar/fan/poyga/hikoya rejimlari, to'liq 3D mesh rekonstruksiya
(hozir faqat tekisliklar), narsalarni semantik tanish, inventar va missiya paneli, Unity loyihasi.
