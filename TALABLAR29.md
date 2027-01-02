# TALABLAR: 108 (101) Card club, 29-bosqich

## Holat
- Versiya: go108 branchi
- Ishga tushirish: server `server/`, klient `www/`
- Tekshirish: node test/ui39.js, ui40.js, v39.js, uslub.js, egiz.js, harakat.js; har push dan keyin python3 tools/jonli_tekshir.py
- Keyingi qadam: telefonda yopiq ilova, ovoz, harakat va avatar ovozini sinash natijasini olish

## Talablar
| Raqam | Talab | Tayyor deganda | Holat | Dalil |
|---|---|---|---|---|
| T1 | Ovoz bilan karta yurish deyarli tushunmaydi | Qoʻldagi kartalar orasidan shovqinli gapda ham toʻgʻri topadi, aniqlik oldin/keyin oʻlchangan | Qisman | 24 aytishdan toʻgʻri: toza 16→22, uzoqdan 18→23, shovqin 5 dB 10→17, 0 dB 1→5, gavjum joy 13→22. Egasini tekshirish uni rad etayotgan edi, tuzatildi. Haqiqiy telefonda va foydalanuvchi ovozida sinalmagan |
| T2 | Admin qoʻngʻirogʻi qotib qolgan, baʼzan ovozi chiqmaydi | Dars ustiga chiqadigan oyna bosiladi yoki chiqmaydi; qimirlab ovoz chiqmay qolish holati yoʻq | Qisman | Kutish muddatlari va ovoz zaxirasi qoʻshildi, ui38: bot qoʻngʻirogʻi oʻtdi. Qotishning oʻzi bu yerda takrorlanmadi, telefonda tekshirish kerak |
| T3 | Ikonkalar chiroyliroq, harakati va yorugʻligi yaxshiroq | Yorugʻlik va soya qoʻshilgan, harakat silliq | Bajarildi | ui39: 26 katakda yorugʻlik va soya, suratda koʻrildi; telefondagi tezlik sinalmagan |
| T4 | Baʼzi ikonkalar stadion chimi, baʼzilari rangli shisha | Kamida ikki material koʻrinadi | Bajarildi | ui39: 3 xil material (chim, rangli shisha, suv), suratda koʻrildi |
| T5 | Ikonka hajmi 4–10% sekin oʻzgarib tursin | Kadrlarda hajm oʻzgaradi | Bajarildi | ui39: hajm 0,960 dan 1,095 gacha sekin oʻzgaradi |
| T6 | Telefon egilsa suv oʻsha tomonga oqsin, qalinlashsin | Sensor qiymati berilganda suv oʻsha tomonga siljiydi | Qisman | Egilish qiymati berilganda suv oʻsha tomonga oqdi va qalinlashdi; haqiqiy datchikda sinalmagan |
| T7 | YouTube yoki boshqa sayt oʻyin stolida, karta va tugmalarga xalal bermaydi | Oynada yopilgan karta/tugma yoʻq, hammasi bosiladi | Qisman | stol29: 2 va 5 oʻyinchida oyna hech bir karta yoki tugmani yopmadi, yigʻish va ochish ishladi. Haqiqiy YouTube videosi bu yerda ochilmaydi |
| T8 | Avatar egasidan oʻyin uslubi, IQ, foizini oʻrganadi | Birga/qarshi oʻyinlardan keyin uslub koʻrsatkichlari egasiga yaqinlashadi | Bajarildi | uslub.js: egasidagiday yurish 64→86%, 24→74%, 51→77%, 65→85% (IQ 110). v39, ui40: onlayn va telefondagi oʻyindan oʻrganadi; kuchi gʻalaba foiziga tenglashadi |
| T9 | Avatarning yuzi, sochi, emotsiyasi, muomalasi egasiga oʻxshab boradi | Koʻrinish va muomala egadan olinadi | Qisman | ui40: suratdan 100 qiyofa ichidan eng oʻxshash 5 tasi chiqadi, buzilgan suratdan oʻzini topish 99/100. Yuz ifodasi va feʼli suhbat va oʻyindan olinadi. Qiyofa egasining aynan oʻz yuzi emas |
| T10 | Avatar bilan birga, qarshi, 2 ga 2 oʻynash | Stol avatar bilan ochiladi | Bajarildi | v39 va ui40: 1×1, 2×2 birga, 2×2 qarshi, 5 kishi hamma oʻzi uchun ochildi va oʻynaldi |
| T11 | Oʻyinchi chiqsa yoki uzilsa, oʻrniga avatari davom etadi; har oʻyinda tugma | Bosqich va musiqadan tashqari hamma rejimda ishlaydi | Bajarildi | v39: uzilgach 5 s da avatar oʻtirdi, qaytganda joy qaytdi, boshqa oʻyinga kirganda eski stol oxirigacha oʻynaldi. ui40: telefondagi oʻyinda ham tugma ishladi, bosqichda yoʻq |
| T12 | Turnir/chempionatda avatar qatnashadi, tashkilotchi boshqa avatarlarni ham qoʻshadi | Bot qoʻshish kabi bitta tugma | Bajarildi | v39: turnir odamsiz 15 s da tugadi, badal va sovrin egasida; chempionatda egasi yoʻq payt oʻynadi. ui40: oʻrnimga, birga, tashkilotchi qoʻshishi tugmalari ishladi |
| T13 | Avatar ovozi egasidan | Egasining ovoziga moslangan ovoz | Qisman | egiz.js: balandlik farqi 3,6→0,4 yarim ton, jaranglash 2,6→1,2 dB. Oʻxshash, aynan emas; telefonda eshitib koʻrilmagan |
| T14 | Bosh ekranda har 15–22 soniyada baliqlar toʻdasi | Vaqt oraligʻi va suzishi kadrlarda | Bajarildi | ui39 va suratlar: 8–14 baliqli toʻda, oraliq 15–22 s |
| T15 | Suv qimirlashi tabiiyroq, chayqaladi | Chayqalish kadrlarda koʻrinadi | Bajarildi | Ketma-ket suratlarda tartibsiz mayin toʻlqin va chayqalish koʻrindi |
| T16 | Telefon harakati bilan oʻynash: tortish=olish/pas, oʻng/chap=tanlash, oldinga=yurish, 2–3 sm | Sensor yozuvlari bilan har harakat toʻgʻri, yolgʻon ishga tushish yoʻq | Qisman | harakat.js: 2–10 sm harakatlar hisoblangan datchik yozuvlarida toʻgʻri topildi, qimirlamaganda yolgʻon ishga tushish 0. Haqiqiy telefonda sinalmagan |
| T17 | Harakat rejimi uchun ikonkacha va yoʻriqnoma | Bitta bosishda yonadi, yoʻriqnoma ochiladi | Bajarildi | ui39: bir bosishda yondi, yoʻriqnoma ochildi, bir bosishda oʻchdi |
| T18 | Ovozli boshqaruv tugmasi pastda chapda doim | 1 bosishda yonadi va oʻchadi, hech narsani yopmaydi | Bajarildi | ui39: chap pastda, bosh sahifada ham stolda ham, bir bosishda yoqildi va oʻchdi |

## Qarorlar
- 2027-01-02: Foydalanuvchi: «Xammasini tartib bilan toʻliq bajar», alohida tasdiq kutilmaydi.

## Xatolar
| Raqam | Belgisi | Asl sababi | Qayta tekshirish |
|---|---|---|---|
| X1 | «Avatar botlar» sahifasida VIP avatar butun sahifani yopib qoʻyardi | .vp nomi video pleyer uslubi bilan bir xil edi | ui40 2-qism: «Mening avatarlarim» bosiladi |
