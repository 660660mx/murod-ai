# TALABLAR: 108 (101) Card club, 28-bosqich

## Holat
- Versiya: go108 branchi
- Ishga tushirish: server `server/`, klient `www/`
- Tekshirish: node test/ui38.js
- Keyingi qadam: telefonda yuz va suv tezligini koʻrish

## Talablar
| Raqam | Talab | Tayyor deganda | Holat | Dalil |
|---|---|---|---|---|
| T1 | Ikonkalar admin telefonidagi koʻrinishday, orasida joy qolmasin | Katakchalar yopishgan, oraliq 0 px | Bajarildi | ui38: 26 katak, oraliq 0 px (360 px ekran) |
| T2 | Oyna effekti oʻrniga tiniq suv: mayin qimirlaydi, bosilgan joydan soʻnuvchi toʻlqin, orada rang-barang harakatlanuvchi chiziq | Chiziqli oyna yoʻq; ketma-ket kadrlar farq qiladi; bosilgan joydan halqa tarqaladi | Bajarildi | ui38: suv qimirlaydi; toʻlqin 317–1578 ms kadrlarida tarqaldi va soʻndi; haqiqiy telefondagi tezlik sinalmagan |
| T3 | Admin yuzi namunadagiday oʻxshasin | Namuna bilan yonma-yon solishtirilgan, yuz nisbatlari farqi kamaygan | Qisman | Oʻz suratlari (468 nuqta) bilan yonma-yon solishtirildi, ancha yaqin; toʻliq bir xil emas, oxirgi baho foydalanuvchiniki |
| T4 | Kompyuter va ofis toʻliq namunadagidek | Egma katta ekran, 5 kichik ekran, neon stol, MUROD AI kreslo va devor, shahar | Qisman | kab.js: suhbat, ekran, yur, telefon, keng, imzo koʻrinishlari va ilova ichida admin qoʻngʻirogʻi ochildi, fayllar 200. Yetishmaydi: kresloda MUROD AI yozuvi yoʻq |
| T5 | Admin avvalgi qobiliyatlari bilan istalgan mavzuda suhbatlashadi | Har xil mavzudagi savollarga jonli AI mazmunli javob beradi | Bajarildi | Jonli serverda 11 va 8 xil savol, mazmunli javob; roʻyxat tushib qolishi, palov, eslash tuzatildi |
| T6 | Oʻyin paytida botga telefon: suhbat butun ekranda, karta va ikonkalarga xalal bermaydi | Bot videosi orqa fonda butun ekran, kartalar bosiladi | Bajarildi | ui38: bot butun ekranda, karta va tugmalar bosiladi, goʻshak qoʻyilsa stol qaytadi; 4 kishilik onlayn stolda ham |
| T7 | Bosqich katagida yetilgan bosqich raqami, orqada qimirlaydigan bayroq | Raqam oʻzgaradi, bayroq hilpiraydi | Bajarildi | ui38: 6 bosqich tugagach 7 raqami; bayroq kadrlarda hilpiraydi |
| T8 | Tepadagi va pastdagi boʻlimlar biroz kichraysin | Oldin va keyin balandligi oʻlchangan | Bajarildi | Tepa 83 → 64 px, past 61 → 47 px |

## Qarorlar
- 2027-01-02: Foydalanuvchi oʻz yuzi suratlarini admin qiyofasi uchun berdi.

## Xatolar
| Raqam | Belgisi | Asl sababi | Qayta tekshirish |
|---|---|---|---|
| X1 | 2027-01-01 dan beri OTA oʻyinchilarga yetmagan (faol versiya fe490e63a247 da qotgan) | Server bir marta eskisiga qaytgach avtomatik chiqarish butunlay oʻchib qolardi | Har push dan keyin tools/jonli_tekshir.py: kod = server = oʻyinchilarga |
