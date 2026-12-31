# Xavfsizlik
- 2-bosqich: TOTP (RFC 6238), bitta kod ikki marta ishlamaydi, 8 ta bir martalik zaxira kod (faqat xeshi saqlanadi). TOTP kaliti bazada ochiq turadi, chunki kodni hisoblash uchun kerak; baza koʻrish sahifasida va zaxirada chiqmasligi shart.
- Tiklash yoʻli: egasi Cloudflare da ADMIN_PASSWORD ni almashtirsa, 2-bosqich oʻchadi.
- Rol, faqat koʻrish, yuklab olish huquqi, yopilgan amal, ish soati va muddat serverda tekshiriladi.
- Tasdiq: belgilangan amal xodimda bajarilmaydi, egasiga boradi; bitta soʻrov bir marta bajariladi.
- Seans: 1–30 kun, bittalab yopiladi, kalit kuniga bir marta almashadi. CSRF xavfi yoʻq: cookie ishlatilmaydi, Bearer kalit.
- Sarlavhalar: CSP, X-Frame-Options, nosniff, no-referrer. CSP da `unsafe-eval` bor: oʻyin matnlari muharriri shuni talab qiladi.
- Baza koʻrish: maxfiy ustunlar `•••`, xabarlar va kalitlar jadvali yopiq. Xatolar matnidan token va kalitlar olib tashlanadi.
- AI faqat oʻqiydi, unga hech qanday amal berilmagan. Tashqi AI standart holda oʻchiq; yoqilsa ham ism, login, manzil va xato matni yuborilmaydi. Kalitlar AES-GCM bilan shifrlangan.
- Telegram zaxirasi AES-256-GCM bilan, PBKDF2 100 000 takror. Parol serverda shifrlangan holda turadi, chunki jadval boʻyicha yuborish uchun kerak.
