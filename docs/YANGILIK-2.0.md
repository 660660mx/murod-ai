# 3D M1 2.0: so'rovlar va qayerda bajarilgani

| So'rov | Nima qilindi | Fayl |
|---|---|---|
| Qo'l tez va haqiqiydek | Suyak uzunligi va bo'g'im chegaralari saqlanadi; bashorat kechikishni yopadi; kamera 30/60 kadrda; bitta qo'lga tez model | `core/Anatomy`, `core/HandSpace`, `HandEngine` |
| Masofa va muhit | Bosh harakatiga mos "derazadan qarash"; 4 ta virtual muhit, yorug'ligi xonangizga moslashadi | `core/Math3 (View3.eye)`, `core/Shaders (ENV)` |
| Kalibrovka | 5 qadam, ~30 soniya, qog'oz kerak emas: masofa ko'z qorachig'idan o'lchanadi | `core/Calibration` |
| Tegmasdan bosish | Havoda bosish, ushlab turib bosish, chimchilash, magnit | `core/AirPointer`, `Media.snap` |
| Ilovaning o'z tugmalari | Panel, menyu, dialog va 2D rejim ham qo'l bilan bosiladi | `SpaceScreen.emit` |
| Birinchi ochilish | Tushuntirish, kalibrovka, 7 ta mashq | `MainActivity.welcome`, `tutorSheet` |
| Ikki qo'l | Sahifada ikki barmoqli sensor kabi zoom, musht bilan oynani cho'zish va burish, mustaqil ishlash | `core/Interaction` |
| O'nlab oyna | 5 xil joylashuv, 30 tagacha oyna; uzoqdagilari surat bo'lib turadi, tegilganda jonlanadi | `core/Layouts`, `SpaceScreen.rest` |
| Yotiq ekran | Paneller ixcham, matn o'lchami o'zgarmaydi | `SpaceScreen.onSizeChanged` |
| Yuz | Bosh burilishi, egilishi, qosh, og'iz, ko'z; har biriga buyruq tanlanadi | `core/FaceLogic` |
| 10 ta o'yin | Pastdagi ro'yxat | `core/games` |

## O'yinlar

Shaxmat, Shashka, Mashina haydash, Kubik-rubik, Beshtosh, Basketbol, Stol tennisi, Bouling, Tosh-qaychi-qog'oz, Pianino.

## Qo'shimcha 20 imkoniyat

1. Derazadan qarash (bosh siljisa olam siljiydi). 2. Bosh burib atrofga qarash. 3. Havo klaviaturasi: lotin, kirill, rus, ingliz. 4. Ovozli yozish va qidiruv. 5. Sahifani o'qib berish. 6. Magnit bosish. 7. Ushlab turib bosish. 8. Kaft menyusi. 9. Oyna joylashuvlari. 10. Uxlovchi oynalar. 11. To'rt muhit. 12. Xona yorug'ligiga moslashish. 13. Havoda chizish. 14. Eslatma oynasi. 15. Sahna surati. 16. Ekrandan ketsangiz video to'xtaydi. 17. Ekran ko'zga yaqin bo'lsa ogohlantirish. 18. Tanaffus eslatmasi. 19. Qorong'i sahifalar. 20. Fazoviy tovushlar va tebranish.

## Halol cheklovlar

- Oddiy kamera masofani taxminlaydi: bir necha sm xato bo'lishi mumkin. Shuning uchun masofadan bosish ekrandagi ko'rinishga qarab ishlaydi.
- Old kamera faqat kaftni ko'radi. Qo'l orqasi 3D modelda teri rangingiz va barmoq uzunligingiz bilan chiziladi.
- Juda tez harakatda (sekundiga 2 marta siltash) qo'l hali ham ortda qoladi: kamera sekundiga 30 kadr beradi.
- Yuz kuzatuvi fikrni emas, faqat harakatni o'qiydi.
- Oyoq kuzatilmaydi: mashinada START uchun tormoz shart qilinmaydi, gaz va tormoz richag yoki ekran pedali.
