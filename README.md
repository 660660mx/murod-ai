# LabUstoz
Oʻzbekcha gapni lab harakatidan oʻrganadigan oflayn Android ilova. Video telefondan chiqmaydi.

Zanjir: video → yuz nuqtalari (`src/video.js`, `belgi.js`) → ovozdan soʻz va vaqti (`nutq.js`) → tovush yorliqlari (`tovush.js`, `organish.js`) → neyron tarmoq va Viterbi (`model.js`) → sinov.
Navbat `navbat.js`, xotira `ombor.js`, papka `native/LabPapka.java`, oynalar `ilova.js`.

`npm install && npm test && npm run build`. APK: Codemagic, `codemagic.yaml`.
Faqat oʻz videongiz yoki egasi rozi boʻlgan videolardan foydalaning.
