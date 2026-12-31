# Loyiha tekshiruvi
Asos: `go108`, commit `450439a`.
- Server: bitta Cloudflare Worker, ikkita Durable Object (Hub: SQLite baza, Table: oʻyin stoli). Freymvorksiz JS.
- Admin API: `POST /api/admin {m, …}`, `Authorization: Bearer`. Metodlar `ADM` jadvalida, 7 guruh huquq: users, money, chat, news, tours, shop, stats; qolgani faqat egasiga.
- Eski panel: `admin/` ichida app, panel, bot20, p21 fayllari, 5 pastki tugma va «Koʻproq».
- Topilgan kamchiliklar: 2-bosqichli kirish yoʻq; seanslarni bittalab yopib boʻlmaydi; jurnalda oldingi qiymat yoʻq; xatolar yigʻilmaydi; xavfsizlik sarlavhalari yoʻq; kompyuter ekrani uchun menyu yoʻq; jurnal muddati kodga qotirilgan.
- Bogʻliqliklar: `npm audit` server yigʻish vositalarida 3 ta high topdi. Ular faqat yigʻish paytida ishlatiladi, foydalanuvchiga bormaydi. `--force` yangilash alohida ish.
