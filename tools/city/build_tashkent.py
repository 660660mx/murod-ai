"""
Toshkent markazi uchun shahar ma'lumoti (M10, R-402).
Manba: Overture Maps (OpenStreetMap asosida, ODbL). Natija: v5/src/main/assets/city/tashkent.bin (deflate).
Ishlatish: python3 build_tashkent.py <segment.parquet> <building.parquet> <chiqish.bin>
Format kernel/car/CityData.kt da tavsiflangan.
"""
import sys, struct, zlib, math, hashlib
import pyarrow.parquet as pq
from shapely import wkb
from shapely.geometry import Polygon, MultiPolygon, LineString

LAT0, LON0 = 41.3111, 69.2797          # Amir Temur xiyoboni
KX = math.cos(math.radians(LAT0)) * 111320.0
KZ = 110574.0
Q = 4.0                                 # 0.25 m

def xz(lon, lat):
    return (lon - LON0) * KX, -(lat - LAT0) * KZ

def q(v):
    return max(-32767, min(32767, int(round(v * Q))))

ROAD_KIND = {"trunk": 0, "motorway": 0, "primary": 1, "secondary": 2, "tertiary": 3, "residential": 4, "unclassified": 4,
             "living_street": 5, "service": 6, "pedestrian": 7, "footway": 7, "path": 7, "steps": 7, "cycleway": 7}

strings, sidx = [], {}
def s_id(s):
    if not s: return 0xFFFF
    s = s.strip()
    if s not in sidx:
        sidx[s] = len(strings); strings.append(s)
    return sidx[s]

def hrand(key, a, b):
    h = int(hashlib.md5(key.encode()).hexdigest()[:8], 16) / 0xFFFFFFFF
    return a + (b - a) * h

segs = pq.read_table(sys.argv[1]).to_pylist()
blds = pq.read_table(sys.argv[2]).to_pylist()

# Chorrahadagi nuqtalar (bir nechta yo'lda uchraydigan) soddalashtirishda o'chirilmasin.
from collections import Counter
use = Counter()
for r in segs:
    g = wkb.loads(r["geometry"])
    if isinstance(g, LineString):
        cs = list(g.coords)
        for i, c in enumerate(cs): use[c] += 2 if i in (0, len(cs) - 1) else 1

roads = []
for r in segs:
    kind = 8 if r["subtype"] == "rail" else ROAD_KIND.get(r["class"])
    if kind is None or (kind == 8 and r["class"] == "subway"): continue
    g = wkb.loads(r["geometry"])
    if not isinstance(g, LineString): continue
    out_xy = []
    coords = list(g.coords)
    start = 0
    for i in range(1, len(coords)):
        if i == len(coords) - 1 or use[coords[i]] > 1:
            piece = [xz(x, y) for x, y in coords[start:i + 1]]
            sp = list(LineString(piece).simplify(0.4).coords) if len(piece) > 2 else piece
            out_xy.extend(sp[1:] if out_xy else sp)
            start = i
    c = out_xy
    if len(c) < 2: continue
    name = (r["names"] or {}).get("primary")
    roads.append((kind, s_id(name), [(q(x), q(z)) for x, z in c]))

# Mashhur joylar: OSM'dagi bino o'rniga qo'lda yasalgan soddalashtirilgan model qo'yiladi.
LANDMARK_BUILDINGS = {"Минор": 2, "Hazrati Imom masjidi": 5, "Koʻkaldosh madrasasi": 3}
HEIGHT = {"Nest One": 264.0, "O'zbekiston mehmonxonasi": 71.5}
landmarks = []
buildings = []
for r in blds:
    g = wkb.loads(r["geometry"])
    polys = list(g.geoms) if isinstance(g, MultiPolygon) else [g] if isinstance(g, Polygon) else []
    name = (r["names"] or {}).get("primary")
    for p in polys:
        lp = Polygon([xz(x, y) for x, y in p.exterior.coords])
        if not lp.is_valid: lp = lp.buffer(0)
        if lp.is_empty or lp.geom_type != "Polygon" or lp.area < 12: continue
        if name in LANDMARK_BUILDINGS:
            c = lp.centroid
            landmarks.append((LANDMARK_BUILDINGS[name], s_id(name), q(c.x), q(c.y), 0.0, math.sqrt(lp.area)))
            continue
        sp = lp.simplify(0.5, preserve_topology=True)
        ext = list(sp.exterior.coords)[:-1]
        if len(ext) < 3: continue
        if len(ext) > 40: ext = list(lp.minimum_rotated_rectangle.exterior.coords)[:-1]
        # Soat yo'nalishiga qarshi (yuqoridan, +Y) tartib
        if Polygon(ext).exterior.is_ccw is False: ext = ext[::-1]
        a = lp.area; cls = r["class"] or ""
        key = r["id"]
        if name in HEIGHT: h = HEIGHT[name]
        elif r["height"] and r["height"] > 2: h = r["height"]
        elif r["num_floors"]: h = r["num_floors"] * 3.1 + 1.0
        elif cls in ("house", "detached", "garage", "garages", "shed", "roof", "hut"): h = hrand(key, 3.2, 6.5)
        elif cls == "apartments": h = round(hrand(key, 4, 9.99)) * 3.0 + 1
        elif cls in ("commercial", "retail", "office"): h = hrand(key, 7, 16)
        elif cls in ("school", "university", "college", "hospital", "kindergarten"): h = hrand(key, 7, 14)
        elif cls == "industrial": h = hrand(key, 6, 11)
        elif a < 90: h = hrand(key, 3.0, 5.5)
        elif a < 300: h = hrand(key, 3.5, 8.0)
        elif a < 900: h = hrand(key, 6.0, 16.0)
        else: h = hrand(key, 9.0, 28.0)
        ctype = {"house": 1, "detached": 1, "apartments": 2, "commercial": 3, "retail": 3, "office": 3, "industrial": 4,
                 "school": 5, "university": 5, "college": 5, "hospital": 5, "kindergarten": 5, "religious": 6, "mosque": 6}.get(cls, 0)
        buildings.append((int(min(h, 600) * 10), ctype, s_id(name), [(q(x), q(z)) for x, z in ext]))

# Teleminora va Amir Temur xiyoboni (taxminiy koordinatalar), Chorsu gumbazi (taxminiy).
for t, name, lon, lat, size in [(0, "Toshkent teleminorasi", 69.2847, 41.3456, 375.0),
                               (1, "Amir Temur xiyoboni", 69.2797, 41.3111, 60.0),
                               (4, "Chorsu bozori", 69.2345, 41.3265, 80.0)]:
    x, z = xz(lon, lat)
    landmarks.append((t, s_id(name), q(x), q(z), 0.0, size))

out = bytearray(b"TSK1")
out += struct.pack("<dd", LAT0, LON0)
out += struct.pack("<I", len(strings))
for s in strings:
    b = s.encode("utf-8")[:65535]; out += struct.pack("<H", len(b)) + b
out += struct.pack("<I", len(roads))
for k, n, pts in roads:
    out += struct.pack("<BHH", k, n, len(pts))
    for x, z in pts: out += struct.pack("<hh", x, z)
out += struct.pack("<I", len(buildings))
for h, c, n, pts in buildings:
    out += struct.pack("<HBHB", min(h, 65535), c, n, len(pts))
    for x, z in pts: out += struct.pack("<hh", x, z)
out += struct.pack("<I", len(landmarks))
for t, n, x, z, yaw, size in landmarks:
    out += struct.pack("<BHhhff", t, n, x, z, yaw, size)
data = zlib.compress(bytes(out), 9)
open(sys.argv[3], "wb").write(data)
print(f"yo'llar {len(roads)}, binolar {len(buildings)}, joylar {len(landmarks)}, nomlar {len(strings)}, {len(out)//1024} KB → {len(data)//1024} KB")
