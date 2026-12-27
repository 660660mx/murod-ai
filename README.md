# 108 (101) Card club 1.4
Sinash: `npm test`. Server: `cd server && npm i && npm run dev`, soʻng `node test/server.js`. Google xizmatlari soxta serverda: `node test/mock.cjs FAYL`, `wrangler dev --port 8788 --env-file FAYL`, `node test/google.js`, `python3 test/ui3.py`. 1.2 yangiliklari: `python3 test/ui12.py`, `python3 test/admin12.py`.

## Codemagic
Environment variables, guruh nomi `go108`, hammasi **Secret**.

| Nomi | Nima uchun | Qachon |
|---|---|---|
| CLOUDFLARE_API_TOKEN | server oʻrnatish | hozir |
| ADMIN_PASSWORD | admin panel, kamida 8 belgi | hozir |
| GO108_KEYSTORE, GO108_KEYSTORE_PASSWORD | doimiy imzo | hozir |
| SERVER_URL | server manzili, https://go108.ISM.workers.dev | 1-yigʻishdan keyin |
| GOOGLE_CLIENT_ID | Google bilan kirish | istalgan payt |
| GOOGLE_SERVICES_JSON, FCM_SA | bildirishnoma | istalgan payt |
| PLAY_SA | toʻlovni tekshirish | Play Console ochilgach |
| TURN_KEY_ID, TURN_KEY_TOKEN | qoʻngʻiroq hamma tarmoqda | istalgan payt |
| SFU_APP_ID, SFU_APP_TOKEN | 8 kishidan koʻp ovoz va video | istalgan payt |
| YT_KEY | YouTube qidiruvi | istalgan payt |
| CERT_SHA256 | havola ilovani darrov ochishi | istalgan payt |

Kalit qoʻshilgach 1-ish (Server) ni qayta ishga tushiring. GOOGLE_CLIENT_ID, SERVER_URL, GOOGLE_SERVICES_JSON oʻzgarsa, APK ham qayta yigʻiladi.
Tartib: 1. Server, 2. Oyin APK, 3. Admin APK, 4. Play Market AAB. Admin panel saytda ham bor: SERVER_URL/admin/

## Kalitlarni olish
- **Cloudflare**: dash.cloudflare.com, Profile, API Tokens, Create Token, «Edit Cloudflare Workers».
- **TURN va SFU**: Cloudflare, Realtime boʻlimi. TURN Server yarating (Key ID, API Token), SFU App yarating (App ID, App Token).
- **Google kirish**: console.cloud.google.com, APIs & Services, Credentials, OAuth client ID. Ikkita: «Web application» (uning ID si GOOGLE_CLIENT_ID, Authorized JavaScript origins ga SERVER_URL) va «Android» (paket `uz.go108.app`, SHA-1 pastda). Play Marketga chiqqach, Play Console → App integrity dagi SHA-1 bilan yana bitta Android client qoʻshing.
- **Firebase**: console.firebase.google.com, Add app, Android, paket `uz.go108.app`. google-services.json matni GOOGLE_SERVICES_JSON ga; Project settings, Service accounts, Generate new private key matni FCM_SA ga.
- **PLAY_SA**: Google Cloud da service account va JSON kalit, soʻng Play Console, Users and permissions ga oʻsha emailni qoʻshib «View financial data» va «Manage orders and subscriptions» huquqini bering.
- **YT_KEY**: Google Cloud, YouTube Data API v3 ni yoqing, API key. Bepul kvota kuniga taxminan 100 ta yangi qidiruv.

Imzo belgisi (sir emas): SHA-1 `EC:1A:AE:0B:08:20:35:E7:9E:BE:97:5F:94:75:A4:3E:82:AF:B5:08`, SHA-256 `4C:48:D2:97:14:3C:73:E9:3C:A1:65:25:8A:1A:D6:B9:06:31:79:D6:B6:F1:EB:70:A4:32:45:2A:3D:0E:20:D0`

## Google Play mahsulotlari
In-app products: stars_55, stars_165, stars_560, stars_1900, stars_6800, stars_20000, stars_34000. Subscription: vip_month. Narxini siz Play Console da qoʻyasiz: taklif 0.99, 2.99, 9.99, 29.99, 99.99, 299, 499.99 dollar.
1.3 sinovi (4 telefon): `python3 test/ui13.py`.

## Telegram bot
Cloudflare → go108 → Settings → Variables and Secrets → Secret `TELEGRAM_BOT_TOKEN` (BotFather bergan token). Qolganini server oʻzi sozlaydi. Sinov: `test/tgmock.cjs` + `test/tg.js`, `test/tgui14.py`.
