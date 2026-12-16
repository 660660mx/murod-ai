# Internet orqali birga o'ynash serveri

Bir Wi-Fi yoki hotspotda o'ynash uchun server **kerak emas**: telefonning o'zi server bo'ladi. Bu qo'llanma faqat masofadan o'ynash uchun.

## Bepul o'rnatish (telefondan, taxminan 5 daqiqa)

1. Oching: https://render.com/deploy?repo=https://github.com/660660mx/murod-ai/tree/3d-m1
2. Render'da ro'yxatdan o'ting yoki GitHub bilan kiring.
3. Xizmat nomi `m1-oyin` ko'rinadi. **Apply** (yoki Deploy) ni bosing va "Live" bo'lishini kuting.
4. Yuqoridagi `https://....onrender.com` manzilini nusxalang. Uni brauzerda ochsangiz "3D M1 serveri ishlayapti" yozuvi chiqadi.
5. Ilovada: **O'yinlar → Do'stlar bilan → Server manzili** ga qo'ying. Do'stlaringiz ham shu manzilni yozadi.

Manzil hamma uchun tayyor bo'lib chiqsin desangiz, uni `app/src/main/assets/server.txt` ga yozib, APK ni qayta yig'ing.

## Cheklovlar

- Bepul server 15 daqiqa hech kim ulanmasa uxlaydi, uyg'onishi bir daqiqacha davom etadi.
- Bepul xotira 512 MB, protsessor ulushi 0,1. Katta turnir (yuzlab odam) uchun pullik tarif tanlang.
- Xonalar xotirada turadi: server qayta yoqilsa, ochiq xonalar yopiladi. Natijalar har kimning o'z telefonida.

## O'z kompyuteringizda

`docker build -f server/Dockerfile -t m1-oyin . && docker run -p 47810:47810 -e PORT=47810 m1-oyin`

## Yuklama sinovi

`NetTest` bitta xonaga 1000 ta haqiqiy WebSocket mijoz ulaydi: hammasi kiradi, boshlanish xabarini va jadvalni oladi. Bu bitta kompyuter ichida o'lchangan; internetdagi natija server tarifiga bog'liq.
