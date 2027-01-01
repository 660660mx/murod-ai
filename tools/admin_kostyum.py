# 3D admin: boshi adm_bosh.glb (Rocketbox Business_Male_06), tanasi kostyumli o/71.glb (Business_Male_01). Ikkalasining skeleti va bind-pozasi bir xil.
# python3 tools/admin_kostyum.py <bosh.glb> <tana.glb> <chiqish.glb>
import io, json, struct, sys
import numpy as np
from PIL import Image, ImageFilter
from scipy import ndimage as nd
def load(f):
    b = open(f, 'rb').read(); n = struct.unpack('<I', b[12:16])[0]; return json.loads(b[20:20 + n]), b[28 + n:]
T = {5126: np.float32, 5121: np.uint8, 5123: np.uint16}; N = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4, 'MAT4': 16}
def acc(j, B, i):
    a = j['accessors'][i]; v = j['bufferViews'][a['bufferView']]; return np.frombuffer(B, T[a['componentType']], a['count'] * N[a['type']], v.get('byteOffset', 0) + a.get('byteOffset', 0)).reshape(a['count'], -1).copy()
def img(j, B, i):
    v = j['bufferViews'][j['images'][i]['bufferView']]; return Image.open(io.BytesIO(B[v['byteOffset']:v['byteOffset'] + v['byteLength']])).convert('RGB')
def mesh(j, B, body):
    P = j['meshes'][0]['primitives'][0]; A = P['attributes']; I = acc(j, B, P['indices']).reshape(-1, 3).astype(int); uv = acc(j, B, A['TEXCOORD_0']); m = uv[I][:, :, 0].mean(1); I = I[m < .5 if body else m >= .5]
    u, inv = np.unique(I, return_inverse=True); return [acc(j, B, A[k])[u] for k in ('POSITION', 'NORMAL', 'TEXCOORD_0', 'JOINTS_0', 'WEIGHTS_0')], inv.reshape(-1, 3)
h, H = load(sys.argv[1]); b, B = load(sys.argv[2]); (Vh, Ih), (Vb, Ib) = mesh(h, H, False), mesh(b, B, True); V = [np.concatenate([x, y]) for x, y in zip(Vb, Vh)]; I = np.concatenate([Ib, Ih + len(Vb[0])])
# --- rang: pidjak toʻq koʻk, koʻylak oq, galstuk toʻq qizil
S = 2048; c = img(b, B, 0); w, k = c.size; t = np.asarray(c.crop((0, 0, w // 2, k)).resize((S, S), Image.LANCZOS)).astype(np.float32) / 255; mx, mn = t.max(2), t.min(2); L = t.mean(2)
y = np.linspace(0, 1, S)[:, None] * np.ones((1, S)); skin = (y > .815) & (t[..., 0] > .3) & (t[..., 0] - t[..., 2] > .1) & ~((t[..., 0] - t[..., 1]) > .35); tie = (y > .84) & (t[..., 0] - t[..., 1] > .28) & ~skin; xx = np.linspace(0, 1, S)[None, :] * np.ones((S, 1)); tie = (y > .84) & (xx > .33) & (xx < .64) & (t[..., 0] - t[..., 1] > .2); skin &= ~tie
shirt = (L > .3) & (mx - mn < .2) & ~skin & (y < .7); f = lambda m: nd.gaussian_filter(m.astype(np.float32), 1.6)[..., None]; out = np.clip(L * 1.0, 0, 1)[..., None] * np.array([.62, .74, 1.35]) + np.array([.012, .016, .034])
rng = np.random.default_rng(5); twill = (((np.add.outer(np.arange(S), np.arange(S)) % 8) < 4) * .012 + rng.normal(0, .008, (S, S)))[..., None]; out = out + twill * np.array([.7, .8, 1.3])
ms = f(shirt); out = out * (1 - ms) + np.clip(L * 1.08 + .05, 0, .97)[..., None] * np.array([.97, .98, 1.]) * ms
dots = ((np.add.outer(np.arange(S), np.arange(S)) % 22 < 3) & (np.subtract.outer(np.arange(S), np.arange(S)) % 22 < 3))[..., None]; lt = t[..., 0:1] / max(.01, np.percentile(t[..., 0][tie], 90)); mt = f(tie); out = out * (1 - mt) + (lt * np.array([.25, .03, .075]) + dots * .09) * mt
H0 = np.asarray(img(h, H, 0)).astype(np.float32) / 255; face = H0[:, 2048:]; hs = t[skin].mean(0); target = face[700:900, 1000:1300].reshape(-1, 3).mean(0); mk = f(skin); out = out * (1 - mk) + np.clip(t * (target / hs) * .97, 0, 1) * mk
# --- soqol iz: iyak va jagʻda mayda nuqtalar
fh, fw = face.shape[:2]; gy, gx = np.mgrid[0:fh, 0:fw]; cx, cy = fw * .497, fh * .405; r = np.hypot((gx - cx) / 300, (gy - (cy + 40)) / 190); jaw = np.clip((1.18 - r) * 1.7, 0, 1) * np.clip((gy - (cy - 66)) / 80, 0, 1); lips = np.exp(-((gx - cx) / 78.) ** 4 - ((gy - cy) / 26.) ** 4); nose = np.exp(-((gx - cx) / 70.) ** 4 - ((gy - (cy - 75)) / 42.) ** 4); nz = nd.gaussian_filter(rng.random((fh, fw)), .8); nz = (nz - nz.mean()) / nz.std()
sk = (face[..., 0] > .35) * 1.; a = (jaw * (1 - lips) * (1 - nose) * sk)[..., None]; lum = face.mean(2, keepdims=True); face = face * (1 - a * .22) + lum * a * .22 * np.array([.62, .64, .7]); face = face * (1 - a * np.clip(.07 + nz[..., None] * .085, 0, .34)); face = np.clip(face * np.array([1.0, 1.0, 1.0]), 0, 1)
base = np.concatenate([np.clip(out, 0, 1), face], 1); base = Image.fromarray((base * 255).astype(np.uint8)); base.save('/tmp/claude-0/base.png') if len(sys.argv) > 4 else 0
def two(i, fill):
    x, z = img(b, B, i), img(h, H, i); s = z.size[1]; o = Image.new('RGB', (s * 2, s)); o.paste(x.crop((0, 0, x.size[0] // 2, x.size[1])).resize((s, s), Image.LANCZOS), (0, 0)); o.paste(z.crop((s, 0, 2 * s, s)), (s, 0)); return o
def web(i, q): o = io.BytesIO(); i.save(o, 'WEBP', quality=q, method=6); return o.getvalue()
# --- yozish
D, bv, ac = b'', [], []
def add(a, ct, ty, **k):
    global D; raw = a.tobytes(); D += b'\0' * (-len(D) % 4); bv.append({'buffer': 0, 'byteOffset': len(D), 'byteLength': len(raw)}); D += raw; ac.append({'bufferView': len(bv) - 1, 'byteOffset': 0, 'componentType': ct, 'count': len(a), 'type': ty, **k}); return len(ac) - 1
at = {n: add(v, ct, ty, **k) for n, v, ct, ty, k in zip(('POSITION', 'NORMAL', 'TEXCOORD_0', 'JOINTS_0', 'WEIGHTS_0'), V, (5126, 5126, 5126, 5121, 5121), ('VEC3', 'VEC3', 'VEC2', 'VEC4', 'VEC4'), ({'min': V[0].min(0).tolist(), 'max': V[0].max(0).tolist()}, {}, {}, {}, {'normalized': True}))}
ix = add(I.astype(np.uint16).ravel(), 5123, 'SCALAR'); ib = add(acc(h, H, h['skins'][0]['inverseBindMatrices']), 5126, 'MAT4'); im = []
for raw in (web(base, 88), web(two(1, 0), 84), web(two(2, 0), 74)):
    D += b'\0' * (-len(D) % 4); bv.append({'buffer': 0, 'byteOffset': len(D), 'byteLength': len(raw)}); D += raw; im.append({'mimeType': 'image/webp', 'bufferView': len(bv) - 1})
j = {**h, 'accessors': ac, 'bufferViews': bv, 'images': im, 'extras': {'manba': 'Microsoft Rocketbox Business_Male_06 (bosh) + Business_Male_01 (kostyum), MIT License, (c) 2020 Microsoft', 'boy': 1.809, 'lod': [len(I)]}}
j['meshes'] = [{'name': 'LOD0', 'primitives': [{'attributes': at, 'indices': ix, 'mode': 4, 'material': 0}]}]; j['skins'][0]['inverseBindMatrices'] = ib
for i, n in enumerate(j['nodes']):
    if n.get('mesh', 0) > 0: n.pop('mesh'); n.pop('skin', 0)
D += b'\0' * (-len(D) % 4); j['buffers'] = [{'byteLength': len(D)}]; J = json.dumps(j, separators=(',', ':')).encode(); J += b' ' * (-len(J) % 4)
open(sys.argv[3], 'wb').write(struct.pack('<III', 0x46546C67, 2, 28 + len(J) + len(D)) + struct.pack('<II', len(J), 0x4E4F534A) + J + struct.pack('<II', len(D), 0x004E4942) + D); print(len(I), 'uchburchak', len(D) // 1024, 'KB')
