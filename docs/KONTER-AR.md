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

## Keyingi bosqichlar
2. **Real do'stlar bilan:** kiyimdagi chop etilgan belgini kamera taniydi va tegish o'sha o'yinchining telefoniga boradi.
   Belgisiz odamga o'q tegmaydi.
   Jamoalar 2×2 yoki 3×3 bo'lib, serversiz ulanadi.
3. Haqiqiy pol va devorlarni (ARCore tekisliklari) topish va panalarni ularga moslash. Ovozlar va effektlar.
4. Futbol shu tizimda: maydon xonangizda.
