# Stol Tennisi 3D
Ishga tushirish: `npm install`, keyin `npm start`, brauzerda http://localhost:3456. Sinov: `npm test`.
Kamera faqat https manzilda yoki localhost'da ishlaydi.
## Render.com ga bepul qo'yish
1. Loyihani GitHub repoga yuklang.
2. render.com da New > Blueprint ni tanlab, repongizni ko'rsating. Qolganini `render.yaml` o'zi sozlaydi.
3. Chiqqan https havolani Chrome'da oching.
## Hisoblar qayerda turadi
- Serverda `data/hisoblar.json`. Bepul Render uni qayta yonganda o'chiradi.
- Shuning uchun har telefonda server imzolagan nusxa bor: o'yinchi kirganda hisobi undan tiklanadi. `SECRET` o'zgarmasin.
- Doimiy baza kerak bo'lsa, Upstash Redis oching va Render sozlamalariga `UPSTASH_REDIS_REST_URL`, `UPSTASH_REDIS_REST_TOKEN` ni kiriting. Bu yo'l haqiqiy Upstash bilan hali sinalmagan.

## Android ilova (APK)

- `apk/` papkasi: Capacitor loyihasi. O‘yin fayllari APK ichida, onlayn qismi `apk/sozlama.json` dagi serverga ulanadi. Server manzili o‘zgarsa, shu faylni o‘zgartirib APK ni qayta yig‘ing.
- Yig‘ish: Codemagic, branch `stol-tennisi`, workflow **Stol Tennisi — Android APK**. APK Artifacts bo‘limida chiqadi.
- `apk/kalit/debug.keystore` ochiq sinov imzosi: yangi APK eskisining ustiga o‘rnatilishi uchun kerak. Play Marketga chiqarishda alohida maxfiy kalit ishlatiladi.
