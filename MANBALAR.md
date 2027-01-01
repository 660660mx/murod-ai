# Manbalar
- Dama, valet, qirol: Byron Knoll "vector-playing-cards" (github.com/hayeah/playing-cards-assets), ommaviy mulk
- Avatarlar: Microsoft Rocketbox odam modellari, MIT (github.com/microsoft/Microsoft-Rocketbox), shu loyiha uchun suratga olingan
- Shriftlar: Yeseva One, Onest, SIL OFL 1.1
- Capacitor 8 (MIT), cordova-plugin-purchase 13.20.1 (MIT), @capgo/capacitor-social-login (MPL 2.0), @capacitor/push-notifications (MIT), @capawesome/capacitor-app-update (MIT), wrangler (MIT/Apache 2.0)
- Stiker, reaksiya va sovgʻalar: Microsoft Fluent Emoji, MIT (github.com/microsoft/fluentui-emoji, harakatli variant @lobehub/fluent-emoji-anim-* paketlaridan), oʻlchami kichraytirilgan
- 100–189 avatarlar va s5, s6 stikerlari: Murodjon ChatGPT da yasagan rasmdan qirqilgan; tiniqlashtirish Real-ESRGAN (BSD 3-Clause), fonini olish ISNet anime (rembg, MIT) yordamida. Modellarning oʻzi ilovada yoʻq
- Dvigatel, bot AI, server, admin panel, dizayn, belgilar, tovushlar shu loyiha uchun yozilgan
- Ovozni tushunish: Vosk (Alpha Cephei, Apache 2.0), vosk-browser 0.0.8 (Ciaran O'Reilly, Apache 2.0; `www/voice/vosk.js` – model ombori oʻzgartirilgan). Modellar: vosk-model-small-uz-0.22, -ru-0.22, -en-us-0.15 (Apache 2.0, alphacephei.com); 2.1 dan toʻliq holda: buyruqlar va erkin gap uchun
- Ovoz egasini tanish: WeSpeaker ResNet34-LM (Apache 2.0, VoxCeleb, k2-fsa/sherpa-onnx reliz fayli), int8 ga siqilgan; ONNX Runtime Web 1.31.1 (MIT)
- Belgi: Murodjon bergan rasm asosida noldan SVG qilib chizilgan; yozuvlar Alfa Slab One va Anton (SIL OFL 1.1)
- Bot videosi (`server/fayl/v-*.mp4`): oʻyinning oʻz ekranlaridan yozilgan. Oʻzbekcha ovoz: Microsoft Edge TTS (Madina, Sardor); ruscha: Piper ru_RU-dmitri, ru_RU-denis (maʼlumoti CC0, github.com/NabuCasa/voice-datasets); inglizcha: Piper en_US-ljspeech (ommaviy mulk), en_US-joe (CC0). Fon musiqasi shu loyiha uchun hisoblab yasalgan

- Qoʻllanma videosidagi film: Big Buck Bunny (30 soniyalik namuna), © Blender Foundation, https://peach.blender.org, CC BY 3.0. Videoning oʻzida yozilgan. Ilova ichida yoʻq.
- Qoʻllanma ovozi: uz – Microsoft Edge oʻqish ovozi; ru – Piper dmitri/denis; en – Piper ljspeech/joe. Fon musiqasi va tovushlar oʻzimiz yozgan.
- Qoʻl bilan boshqarish: MediaPipe Hand Landmarker 1.5.0 (Google, Apache 2.0, model va wasm `server/ovoz/hand.*`); harakat yadrosi – loyihaning VISIONCORE X core kodi
- Yonma-yon oʻyin: Google Play services Nearby Connections 19.3.0 (Android SDK shartlari); plagin (`scripts/Near.java`) shu loyiha uchun yozilgan
- QR kod: jsQR 1.4 (Apache 2.0, `www/js/lib/jsqr.js`) – oʻqish; qrcode-generator (MIT, `www/js/lib/qrgen.js`) – chizish
- Bitta Wi-Fi orqali oʻyin: `scripts/Lan.java`, shu loyiha uchun yozilgan
- 2.1 suhbat odamlari: Microsoft Rocketbox (MIT) modellari va harakatlari, three.js 0.188 (MIT), `server/jonli/`
- Yuz ishoralarini koʻrish: MediaPipe Face Landmarker (Google, Apache 2.0), `server/ovoz/face.task`, faqat telefonda ishlaydi
- Botlar ovozi: ru – Piper dmitri/irina, en – Piper joe/ljspeech; uz – Microsoft Edge oʻqish ovozi (Sardor, Madina). Play Marketga chiqarishdan oldin oʻzbekcha ovozning litsenziyasi aniqlashtirilishi kerak
- Pul ishlash darsi videosi: shu loyiha uchun yozilgan, ovozlar yuqoridagidek
- Shaxsiy lugʻat (`www/js/vlearn.js`) va qarsak sezgichi shu loyiha uchun yozilgan
- 2.2: 100 ta bot odami va robot admin: Microsoft Rocketbox (MIT) modellari, qayta rang berilgan va siqilgan (`server/jonli/o/`), suratlari shu modellardan olingan (`www/img/od/`)
- 2.2: 3D harakatli belgilar (`www/img/i3/`) shu loyiha uchun three.js (MIT) da chizilgan
- Telefon raqamini tanlash oynasi: Google Play services Auth 21.4.0 (Android SDK shartlari), faqat APK da
- 2.3 idora: xona, stol, kompyuter va shahar manzarasi shu loyiha uchun Blender 5.3 (`bpy`) da yasalgan, yorugʻligi Cycles da oldindan hisoblangan, Intel Open Image Denoise (Apache 2.0) bilan tozalangan (`server/jonli/ofis/`)
- 2.3 robot admin va 12 xodim: Microsoft Rocketbox (MIT), chakka sochi oqartirilgan va siqilgan (`server/jonli/adm.glb`, `server/jonli/x/`), harakatlari ham shundan (`ofis.bin`)
- 2.3 darslarning ruscha va inglizcha ovozi: Microsoft neural ovozlari (edge-tts), `scripts/dars_ovoz.py`. Play Market uchun litsenziyasi alohida hal qilinadi
- 2.3 oʻquv telefonidagi Messenjer, Video, Qisqa video, Surat ilovalari shu loyihada chizilgan umumiy koʻrinish, hech bir brend nusxasi emas
- 2.3 eshitish: telefonning oʻz tanigichi yoki Cloudflare Workers AI dagi Whisper large v3 turbo (MIT)
- 2.4 eshitish (telefonning oʻzida): tinyasr (github.com/dkaraush/tinyasr, commit c2e03f2, Apache 2.0), oʻzbekcha modeli kotib.ai bilan birga oʻrgatilgan, YODAS v3 (CC BY 3.0) maʼlumotida; Silero VAD (MIT). Ishchi fayl `server/jonli/ai/quloq.js` shu loyiha uchun yozilgan, model Hugging Face dan yuklanadi va belgisi tekshiriladi
- 2.4 oʻzbekcha tabiiy ovoz va darslar ovozi: Gapiring by Gapi (https://gapi.uz), an adaptation of Kyutai Pocket TTS (https://huggingface.co/kyutai/pocket-tts), modeli CC BY 4.0, kodi MIT (npm gapiring 0.2.0); ONNX Runtime Web 1.31.1 (MIT). `scripts/dars_gap.py`, `server/jonli/ai/gapir.js`
- 2.4 gʻoya manbasi: github.com/To-Rex/MySite (kodida litsenziya yoʻq, undan kod olinmagan): bir gapni bir necha xil aytib, eng bir tekisini tanlash, oldindan zaxira yigʻib boshlash
- 2.4 fazoviy (3D) ovoz: brauzerning oʻz Web Audio HRTF panneri (PannerNode) — idora shovqini atrofda, choʻntakdagi telefon pastdan va boʻgʻiq. Yuklanadigan fayl yoʻq, `www/js/fazo.js` shu loyiha uchun yozilgan. Chuqurroq 3D ovoz uchun spatial-sound-3d skili ham bor


## Admin panel kutubxonalari (admin/lib, oʻzgartirilmagan)
| Loyiha | Versiya | Litsenziya | Nima uchun |
|---|---|---|---|
| apache/echarts | 6.1.0 | Apache-2.0 | statistika chizmalari |
| SortableJS/Sortable | 1.15.7 | MIT | bloklarni surish |
| kazuhikoarase/qrcode-generator | 2.0.4 | MIT | 2-bosqich QR kodi |
| catamphetamine/write-excel-file | 4.1.24 | MIT | Excel fayl |

## 2.5 (xarita, tahlil markazi, ovozli yordamchi)
- Natural Earth, admin-1 va davlat chegaralari (public domain): `www/js/geo.js`, `admin/lib/uz.json`. Dunyo chegarasi: world-atlas (ISC), manbasi Natural Earth: `admin/lib/world.json`.
- Prognoz usullari (Holt, Holt-Winters), bogʻliqlik va oraliq hisobi oʻzimiz yozgan: `server/src/bimath.js`.
- Nutqni tanish: telefon yoki brauzer tanigichi, Cloudflare Workers AI `whisper-large-v3-turbo` (MIT), ixtiyoriy TinyASR; ovoz: telefon ovozi yoki Gapiring (litsenziyalari `server/jonli/ai/`).
