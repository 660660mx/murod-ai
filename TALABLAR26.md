# TALABLAR 26: 3D admin kabineti, muomala, bot xarakterlari, VIP narxi

## Holat
- Tekshirish: `node test/v35.js` (8790, AI_URL soxta modelga ulangan server)
- Keyingi qadam: egasi telefonda yuz sezish, ovoz va tezlikni sinaydi

## Talablar
| Raqam | Talab | Tayyor deganda | Holat | Dalil |
|---|---|---|---|---|
| V1 | VIP: kunlik 39, oylik 279, yillik 1988 yulduz | ilova, server va Telegram bir xil narx | Bajarildi | test/v35.js; Telegram hisobida 279 XTR; ekran surati |
| V2 | «Yana» tugmasi Tezkor oʻyin kartasi oxirida | alohida blok yoʻq, bir bosishda oxirgi oʻyin | Bajarildi | brauzer: 412 va 360 px, 5 til, bosish sinaldi |
| V3 | Ofis, kompyuter, telefon, xona 3D | suratlardagi uslubda 3D sahna | Bajarildi | ekran suratlari; ochilishi 1,3–2,3 s |
| V4 | Admin yuzi realga yaqin | kostyumli 3D odam, yuz ifodasi | Qisman | umumiy 3D odam; suratdagi kishining nusxasi emas |
| V5 | 3D ovoz | ovoz admin turgan joydan keladi, yursa koʻchadi | Qisman | brauzer: ovoz nuqtasi koʻchdi; telefonning oʻz ovozi (TTS) 3D boʻlmaydi; quloq bilan eshitilmagan |
| V6 | Avval tanishadi, yosh, jins, kayfiyatga qarab muomala, iltifot | ism soʻraydi, eslaydi, AI ga maʼlumot yetadi | Qisman | brauzer va test/v35.js; AI soxta edi, jonli javob sifati sinalmagan |
| V7 | Har bot oʻz xarakteri, yuz emotsiyasiga javob | 100 xil xarakter, emotsiyaga mos gap | Qisman | 100/100 xil; 4 botda 4 xil javob; odamning haqiqiy kulgisi sinalmagan |

## Qarorlar
- Iltifot: faqat rozilik bilan, 18+, kuniga bir marta, bitta kadr, saqlanmaydi. Tana va jozibaga oid gap yoʻq.

## Xatolar
| Raqam | Belgisi | Asl sababi | Qayta tekshirish |
|---|---|---|---|
| X1 | AI yuzdagi kayfiyatni bilmasdi | `m` maydoni soʻrov nomi bilan toʻqnashgan, kayfiyat serverga yetmagan; endi `kf` | test/v35.js |
| X2 | Gʻamgin odamga «jahling chiqdimi» | gʻam «qovoq solish» bilan bitta guruhda edi | brauzer: 4 bot |
| X3 | Qoʻngʻiroq ulanayotganda bekor qilinsa ochiq qolardi | server javobigacha bekor qilish hisobga olinmagan | qoʻngʻiroq sinovi 15/15 |

Eskirgan testlar (bu ishdan oldin ham yiqilgan): test/tg.js, test/google.js.
