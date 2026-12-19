# v5 — server

## Hech narsa kerak emas
Uzoqdagi do'stlar bepul ochiq MQTT serverlari ("ochiq pochta") orqali ulanadi:
- broker.hivemq.com;
- broker.emqx.io;
- test.mosquitto.org.

Biri ishlamasa, ilova keyingisiga o'tadi.

Xavfsizlik:
- har xabar AES-GCM bilan shifrlanadi: kalit xona kodidan yoki do'stning identifikatoridan olinadi;
- mavzu nomlari xeshlangan;
- server egasi mazmunni o'qiy olmaydi va o'zgartira olmaydi.

Xonani ochgan telefon o'yinning hakami (serveri) bo'ladi (R-305).

## O'z serveringiz (ixtiyoriy)
Ochiq serverlar bepul, lekin kafolatsiz. O'zingizniki uchun istalgan MQTT broker (TLS, 8883-port) yetadi:
1. **HiveMQ Cloud Serverless:** bepul tarif, ro'yxatdan o'tish kerak.
2. **Uydagi kompyuter:** `docker run -p 8883:8883 eclipse-mosquitto` (TLS sertifikati bilan).

Manzilni ilovada kiritasiz: **Do'stlar → Server → "host:8883" → Ulash**.

Ilova sizning nomingizdan hisob ocha olmaydi, chunki buning uchun sizning roziligingiz va parolingiz kerak. Shuning uchun bu qadam qo'lda qilinadi.
