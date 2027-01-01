# 3D kabinet teksturalari: kechki shahar (chizilgan) va dunyo xaritasi niqobi (ekran.jpg dan). python3 tools/kabinet_rasm.py server/jonli/ofis
import sys, numpy as np
from PIL import Image, ImageDraw, ImageFilter
D = sys.argv[1]; W, H = 3072, 1024; r = np.random.default_rng(108); hz = int(H * .66)
y = np.linspace(0, 1, H)[:, None]; st = [(0, (14, 18, 58)), (.25, (38, 40, 110)), (.42, (104, 62, 140)), (.54, (214, 104, 128)), (.62, (255, 168, 104)), (.68, (255, 204, 140)), (1, (60, 44, 92))]
im = np.stack([np.interp(y[:, 0], [a for a, _ in st], [c[i] for _, c in st]) for i in range(3)], 1)[:, None, :].repeat(W, 1)
n = np.zeros((H, W))
for o in range(5):
    k = 2 ** (o + 1); a = r.random((k + 1, k * 4)); a = np.concatenate([a, a[:, :1]], 1); n += np.asarray(Image.fromarray((a * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC)) / 255 / 2 ** o
n = (n - n.min()) / np.ptp(n); m = np.clip((n - .5) * 3, 0, 1)[..., None] * np.clip(1 - abs(y - .42) * 3, 0, 1)[..., None] * .5; im = im * (1 - m) + np.array([255, 150, 150]) * m; I = Image.fromarray(im.astype(np.uint8))
def layer(I, cnt, hmin, hmax, wmin, wmax, col, lit, haze):
    d = ImageDraw.Draw(I)
    for _ in range(cnt):
        w = int(r.integers(wmin, wmax)); h = int(hmin + (hmax - hmin) * r.random() ** 2.2); x = int(r.integers(0, W)); c = tuple(int(v + r.integers(-6, 7)) for v in col)
        for X in (x, x - W):
            d.rectangle([X, hz - h, X + w, H], fill=c)
            if h > hmax * .5: d.polygon([(X + w * .15, hz - h), (X + w * .5, hz - h - w * .8), (X + w * .85, hz - h)], fill=c); d.line([X + w // 2, hz - h - w * .8, X + w // 2, hz - h - w * 1.7], fill=c, width=2)
        s = max(4, w // 16); cl = [(255, 210, 140), (150, 200, 255), (190, 150, 255), (255, 235, 200)][int(r.integers(0, 4))]
        for yy in range(hz - h + 6, H - 4, s + 3):
            for xx in range(x + 4, x + w - 4, s):
                if r.random() < lit: d.rectangle([xx % W, yy, (xx % W) + max(1, s // 2), yy + max(1, s // 2)], fill=tuple(int(a * (.55 + .45 * r.random())) for a in cl))
        if h > hmax * .45 and lit > .2:
            g = [(70, 190, 255), (180, 90, 255), (255, 180, 80)][int(r.integers(0, 3))]; d.line([x % W, hz - h, x % W, H], fill=g, width=3); d.line([(x + w) % W, hz - h, (x + w) % W, H], fill=g, width=3)
    if haze: a = np.asarray(I).astype(float); g = np.clip((np.arange(H) - (hz - 150)) / 360, 0, 1)[:, None, None] * haze; I = Image.fromarray((a * (1 - g) + np.array([170, 110, 165]) * g).astype(np.uint8))
    return I
I = layer(I, 170, 40, 190, 26, 70, (78, 62, 118), .12, .6); I = layer(I, 90, 60, 330, 38, 90, (42, 38, 86), .22, .45); I = layer(I, 42, 90, 470, 56, 120, (20, 22, 56), .34, .3)
gl = I.filter(ImageFilter.GaussianBlur(9)); a, b = np.asarray(I).astype(float), np.asarray(gl).astype(float); I = Image.fromarray(np.clip(a + np.clip(b - 70, 0, 255) * .35, 0, 255).astype(np.uint8)); I.save(D + '/shahar.webp', quality=72, method=6)
e = Image.open(D + '/ekran.jpg').convert('RGB').crop((112, 152, 238, 216)).resize((1008, 512), Image.BICUBIC); a = np.asarray(e).astype(float); v = np.clip((a[..., 1] - 70) / 90, 0, 1); k = 9; o = Image.new('L', (1008, 504), 0); d = ImageDraw.Draw(o)
for yy in range(0, 504, k):
    for xx in range(0, 1008, k):
        if v[yy:yy + k, xx:xx + k].mean() > .45: d.ellipse([xx + 1, yy + 1, xx + k - 2, yy + k - 2], fill=255)
o.convert('RGB').save(D + '/xarita.webp', quality=60)
