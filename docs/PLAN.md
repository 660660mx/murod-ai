# 3D M1: reja va texnik qarorlar

## Bosqichlar

| Talablardagi bosqichlar | Modul (fayl) | Holat |
|---|---|---|
| 1. Browser Core | `MainActivity`, `WebTab`, `Store` | kod tayyor |
| 2–5. Kamera, qo‘llar, nuqtalar | `HandEngine`, `core/HandTracker` | kod tayyor |
| 6–7. 3D va gibrid qo‘l | `core/HandMesh`, `core/Shaders` | kod tayyor |
| 8. Koordinata va chuqurlik | `core/HandSpace`, `ArCamera` | kod tayyor |
| 9–10. Old-orqa, soya, yorug‘lik | `GlStage`, `core/Shaders` | kod tayyor |
| 11–13. Tegish, imo-ishora, ikki qo‘l | `core/Interaction`, `core/Gestures` | kod tayyor |
| 14. Fazoviy oynalar | `SpaceScreen`, `WindowView`, `Media` | kod tayyor |
| 15–16. 3D jismlar, fizika | `Objects`, `core/Physics`, `core/Glb` | kod tayyor |
| 17. Gesture Intelligence | `core/Gestures` (profil, o‘z shakllari, bekor qilish) | kod tayyor |
| 18–19. Kalibrovka, studiya | `core/Calibration`, `SpacePanels` | kod tayyor |
| 20. Moslashuvchan unumdorlik | `core/Perf` | kod tayyor |
| 21. Xavfsizlik va maxfiylik | `HandEngine`, `WebTab` | kod tayyor |
| 22. UI | `SpacePanels`, `Ui` | kod tayyor |
| 23–24. Qurilmalar sinovi, yakuniy optimallashtirish | Sinov studiyasi | **faqat haqiqiy telefonda bajariladi** |

## Arxitektura

```
Kamera (CameraX) -> MediaPipe -> HandTracker (core) -> qatlam
                                      |
                                      v
        HandSpace (chuqurlik) -> Gestures -> Interaction -> Physics
                                      |
                     OpenGL qatlami (qo‘l, soya, jismlar) + WebView oynalari
```

- `core` — Android’ga bog‘liq bo‘lmagan mantiq: kuzatuv, chuqurlik, fizika, studiya. Kompyuterda avtomatik sinaladi.
- `app` — brauzer, kamera, ekran.

## Qarorlar

1. **Unity ishlatilmaydi.** Jonli veb-sahifani Unity ichiga olish qiyin va sekin. Native OpenGL ES tanlandi; ikkita 3D tizim ortiqcha bo‘lardi (20-bo‘lim talabi).
2. **ONNX Runtime qo‘shilmaydi.** MediaPipe o‘z modelini ishlatadi; ikkinchi AI tizimi faqat unga mos kelmaydigan model kerak bo‘lganda qo‘shiladi.
3. **Old-orqa ko‘rinish:** shaffof OpenGL qatlam WebView oynalari ustida turadi. Oynalar chuqurlik buferiga ko‘rinmas yuza sifatida yoziladi, shuning uchun oyna ortidagi barmoq o‘zi kesiladi. Sahifa esa jonli va tiniq qoladi.
4. **Bitta qo‘l qoidasi kodda:** chiqishdagi qo‘llar soni detektor bergan sondan oshmaydi. 3000 tasodifiy kadrda sinaladi.
5. **Fizika bitta usulda** (shape matching): qattiq va yumshoq jismlar bir xil hisoblanadi, alohida dvigatel qo‘shilmadi.
6. **Nishonga olish ekranda ko‘rinishga qarab:** bitta kameraning masofa bahosi bir necha sm xato qiladi, shuning uchun uzoqdagi oynani ham chimchilab ushlasa bo‘ladi. Oyna ortidagi qo‘l uni tanlamaydi.
7. **Maxfiy tab** alohida WebView profilida. Eski WebView buni qo‘llamasa, soxta maxfiylik o‘rniga yangilash so‘raladi.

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
