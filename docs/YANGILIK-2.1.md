# 3D M1 2.1: so'rovlar va qayerda bajarilgani

| So'rov | Sabab | Nima qilindi | Kod |
|---|---|---|---|
| Ikki qo'l yopishib qoladi | 1) Bitta kadrda qo'l yo'qolsa, 300 ms davomida faqat bitta qo'lni ko'radigan AI nusxasi ishlardi. 2) Qo'llar orasidagi masofa qisqarardi, qo'lning o'zi esa kichraymasdi | Ikki qo'l ko'ringach tez nusxaga o'tilmaydi; yaqin kelganda kaftni har kadrda qidiradigan alohida nusxa; masofa va qo'l o'lchami bitta nisbatda; to'silgan qo'l 0,18 s kutiladi | `ModelChoice`, `HandSpace.zoom`, `HandPredictor` |
| Qo'l sekin | Kadrlar navbatda turardi, muhit har kadrda qayta chizilardi | Navbat yo'q, faqat eng yangi kadr; muhit kamera qimirlagandagina chiziladi; natija asinxron yetkaziladi; 60 kadrli kamera Advanced darajadan | `HandEngine`, `GlStage.moved` |
| Bosish qiyin | Barmoq yopilganda nishon siljirdi | Ko'rsatkich kaftdan olinadi va chimchilashda qotadi; tugma, sarlavha ikonkasi, havola ko'k ramka bilan yonadi va o'ziga tortadi; siljimagan chimchilash — bitta aniq bosish | `AirPointer`, `Magnet`, `Assist` |
| Klaviatura | Kichik tugma, bitta qo'l | Yirik tugmalar, ikkala qo'l mustaqil, chimchilagan zahoti yoziladi, lug'at chegaradagi xatoni tuzatadi, uchta taklif, parolda o'chadi | `Typing`, `AirKeyboard` |
| Mashina | Kamar, START, uzatma, qo'l tormozi | Hammasi olib tashlandi: qo'llar rulga — yuradi, kaftlar ochiq — tormoz. Yangi salon, uch oyna, jonli ekran (klip, musiqa, brauzer, xarita, telefondagi video), avtopilot, 4 qatorli yo'l | `Driving`, `CarScreen` |
| O'yinlar | Aniq tegish kerak edi | Ushlash joyi kengaydi, qo'l ostidagi dona yonadi, yurish eng yaqin katakka tushadi; tennisda to'pga yaqin qo'l o'ynaydi | `games/` |

Cheklovlar: kamera 30 kadr bersa, juda tez siltashda qo'l ortda qoladi. Qo'llar bir-birini to'liq to'ssa, kamera orqadagisini ko'rmaydi.
