# TALABLAR 27: yuz, ofis, suhbat, shisha dizayn, ovoz, musiqa, guruh, reklama

## Holat
- Versiya: go108 branch (oxirgi commit)
- Tekshirish: `node test/v36.js`, `node test/v35.js`
- Keyingi qadam: telefonda T6–T9 ni sinash; Codemagic'da yangi APK

## Talablar
| Raqam | Talab | Tayyor deganda | Holat | Dalil |
|---|---|---|---|---|
| T1 | Admin yuzi men bergan GLB dan; ovoz, mimika, qorachiq, koʻz ochib-yumish | Ofisdagi admin yuzi model.glb dan, kuladi, hayron boʻladi, gʻam chekadi, koʻz yumadi, labi ovozga mos | Qisman | 8 xil yuz holati va jonli suhbat suratda koʻrildi, sirtdan farqi oʻrtacha 0,2 mm; telefonda koʻrilmagan, tana va qoʻllar GLB dan emas |
| T2 | Ofis, kompyuter va oynadan koʻringan shaharni oʻzgartirish | Yangi xona ranglari, yangi kompyuter, oynada 3D shahar | Bajarildi | ui5 10/10; kunduz, shom, tun suratlari koʻrildi |
| T3 | Istalgan mavzuda suhbat, xushomadgoʻy, dardkash, prinsiplariga yondashadi, hisli | Javob qoidalari va yuz ifodasi shunga mos | Qisman | v36 testi: istalgan mavzu, dardkashlik, prinsip, ayol va yosh odobi koʻrsatmalari AI ga yetadi, qadriyatlar eslab qolinadi; ui9: gap ichida yuz 3 marta oʻzgardi. Jonli AI javobining sifati sinalmagan |
| T4 | Suhbatni video qilib admin panelga saqlash | Rozilik bilan yoziladi, panelda koʻriladi, oʻchiriladi, muammo yozib qoʻyiladi | Bajarildi | v36 va ui9: rozilik, yozish belgisi, video va mikrofon ovozi serverga yetdi, panelda oʻynadi, izoh, muammolar daftari, oʻchirish. Telefonning oʻz ovozi videoga tushmaydi, matni tushadi |
| T5 | Oʻyin boʻlimlari shisha ichida turgandek | Kartalar shisha koʻrinishida, telefonda sekinlashmaydi | Bajarildi | Bosh sahifa surati koʻrildi: 12 shisha vitrina, yozuvlar sigʻadi, uzluksiz animatsiya 4 ta (oʻzgarishsiz) |
| T6 | Ovoz bilan toʻliq boshqaruv, klaviatura oʻrnida yozish | Nomini aytib odam, chat yoki guruhga yozish | Qisman | ui37: odam va guruhga yozish, tasdiq, Yoʻq bosilsa ketmaydi, maydon yonida 🎙; sunʼiy nutq bilan mikrofon yoʻli 2 ovozda ishladi, baʼzi soʻzlar xato yoziladi. Haqiqiy odam ovozida sinalmagan |
| T7 | Onlayn musiqani oʻzi topib qoʻyadi, suhbatga xalal bermaydi | «Qoʻshiq qoʻy …» topib chaladi, gapirilganda pasayadi | Qisman | v37 va ui37: soxta musiqa serverida topildi, chalindi, gap paytida 80% dan 14% ga pasaydi. Haqiqiy Audius, Radio, YouTube bu muhitda yopiq; YouTube uchun kalit kerak |
| T8 | Yuriladigan kartani shovqinda, 30–35% uzilsa ham tushunish | Buzilgan gaplar sinovida toʻgʻri topish foizi oʻlchangan | Qisman | 72 gap, 2 sunʼiy ovoz: 33% uzilganda 93–94% toʻgʻri (oldin 39%), shovqin bilan birga 85–90%; xato yurish 0–1%. Stol sinovi 36 ta: 0 xato yurish. Haqiqiy odam ovozida sinalmagan |
| T9 | Guruh 0, AI yordamchili guruh 200 (oʻz API), kanal 500 yulduz, Telegramdan keng boshqaruv | Narxlar serverda yechiladi, AI javob beradi, yangi boshqaruvlar ishlaydi | Bajarildi | v37 19/19 va ui37 13/13: narxlar, AI (OpenAI va Claude shaklida, soxta server), himoya, tungi rejim, huquqlar, soʻrovnoma, mavzu, rejali xabar, havola, CSV. Haqiqiy AI kaliti bilan sinalmagan |
| T10 | Admin paneldan istalgan reklamani ilovaga chiqarish | Joyi, muddati, kimga chiqishi tanlanadi, hisoboti bor | Bajarildi | v36 va ui9: 5 joy, kimga, qachon, necha marta, hisobot, oʻzgartirish; paneldan chiqarilib ilovada koʻrildi |

## Qarorlar
- 2027-01-01: GLB dagi odamning qoʻllari choʻntakka yopishgan va skeleti yoʻq. Yuz va bosh GLB dan olinadi, tana va qoʻllar skeletli kostyumli tanadan.
- 2027-01-01: Suhbat videosi faqat roziligi olingan 18+ odamniki yoziladi, yozilayotgani koʻrinib turadi, robot ekanini yashirmaydi.
- 2027-01-01: Orqa zaldagi 12 xodim modeli olib tashlandi (2 MB), oʻrnida panorama oyna.

- 2027-01-01: Videolar 30 kunda doim oʻchadi (odamga shunday deyiladi). Izohlar qoladi, robot tushunmagan gaplar ismsiz 180 kun turadi.

## Xatolar
| Raqam | Belgisi | Asl sababi | Qayta tekshirish |
|---|---|---|---|
| X1 | Uzun gap ichida «olaman» eshitilib karta olinishi | Kichik lugʻat begona gapni yaqin buyruqqa oʻxshatadi | Uzun gapda toʻliq lugʻat ham «ol» soʻzini topsagina olinadi; sunʼiy nutqda 3/3 |
| X2 | Yuborildi xabari keyingi savolni oʻchirib yuborardi | Kechikkan javob panelni almashtirgan | ui37 da ketma-ket ikki xabar |
