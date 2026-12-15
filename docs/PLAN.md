# 3D M1: reja va texnik qarorlar

## Bosqichlar

| Versiya | Talablardagi bosqichlar | Natija | Qabul sinovlari |
|---|---|---|---|
| **0.1 (hozir)** | 1–5 | Oddiy brauzer, kamera, bir va ikki qo‘l, 21 nuqta | A, B, C, J, K, O |
| 0.2 | 6–10 | 3D qo‘l modeli, haqiqiy qo‘l tasviri bilan birikishi, masofa, old-orqa, soya | D, E, I, M |
| 0.3 | 11–14 | Barmoq bilan bosish, imo-ishoralar, ikki qo‘l, fazoviy oynalar, 2D/3D almashish | F, G, H, N |
| 0.4 | 15–17 | 3D obyektlar, fizika, imo-ishoraga moslashish | G, H |
| 0.5 | 18–21 | Kalibrovka, sinov studiyasi, moslashuvchan unumdorlik, xavfsizlik | L, M, O |
| 1.0 | 22–24 | Dizayn sayqali, qurilmalar sinovi, yakuniy optimallashtirish | hammasi |

Talablar bo‘yicha keyingi versiyaga oldingisi telefonda sinalgandan keyin o‘tiladi.

## Arxitektura

```
Kamera (CameraX) -> MediaPipe -> HandTracker (core) -> qatlam
                                      |
                                      v  (0.2 dan)
                     chuqurlik -> OpenGL sahnasi -> WebView oynalari
```

- `core` — Android’ga bog‘liq bo‘lmagan mantiq: kuzatuv, filtr, o‘lchov. Kompyuterda avtomatik sinaladi.
- `app` — brauzer, kamera, ekran.

## Qarorlar

1. **Unity ishlatilmaydi.** Jonli veb-sahifani Unity ichiga olish qiyin va sekin. Native OpenGL ES tanlandi; ikkita 3D tizim ortiqcha bo‘lardi (20-bo‘lim talabi).
2. **ONNX Runtime qo‘shilmaydi.** MediaPipe o‘z modelini ishlatadi; ikkinchi AI tizimi faqat unga mos kelmaydigan model kerak bo‘lganda qo‘shiladi.
3. **Old-orqa ko‘rinish rejasi (0.2):** shaffof OpenGL qatlam WebView oynalari ustida turadi. Oynalar chuqurlik buferiga ko‘rinmas yuza sifatida yoziladi, shuning uchun oyna ortidagi barmoq o‘zi kesiladi. Sahifa esa jonli va tiniq qoladi.
4. **Bitta qo‘l qoidasi kodda:** chiqishdagi qo‘llar soni detektor bergan sondan oshmaydi. 3000 tasodifiy kadrda sinaladi.
5. **Maxfiy tab** alohida WebView profilida. Eski WebView buni qo‘llamasa, soxta maxfiylik o‘rniga yangilash so‘raladi.

## Texnik cheklovlar

| Talab | Cheklov | Yechim |
|---|---|---|
| ARCore Depth (6) | Barcha telefonlarda yo‘q, old kamera uchun ishlamaydi | Old kamerada qo‘l o‘lchamidan taxminiy masofa; ekranda “taxminiy” deb yoziladi |
| World-Anchored (2.2) | ARCore va orqa kamera kerak | Mos telefonda yoqiladi; boshqalarda Screen va Free rejimlari ishlaydi |
| Ikki kamera birga (3) | Kam telefonda bor | Qurilma tekshiriladi, bo‘lmasa tugma ko‘rsatilmaydi |
| 90/120 FPS (16.2) | Grafika uchun mumkin, lekin kamera odatda 30 FPS beradi | Qo‘l harakati kadrlar orasida bashorat bilan silliqlanadi |
| Videoni ajratish (13) | Himoyalangan (DRM) videolar ajralmaydi | Oddiy HTML5 videolar ajratiladi |
| Saytdagi 3D obyekt (14) | Sayt chizgan 3D’ning ichiga kirib bo‘lmaydi | Ochiq GLB fayllar haqiqiy obyekt bo‘lib ochiladi; boshqalari barmoq teginishi orqali aylantiriladi |
| Aniqlik foizlari (16.1) | Haqiqiy qiymatni bilmasdan foiz chiqarib bo‘lmaydi | Foydalanuvchi ko‘rsatma bo‘yicha harakat qiladi, foiz shunga nisbatan hisoblanadi |
