"""Draws every Relicforge item texture as 16x16 pixel art and writes a preview sheet.

Usage: python3 draw_textures.py <output_texture_dir> <preview_png>
"""
import math
import sys
from PIL import Image

N = 16


def hexc(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def mix(c1, c2, t):
    return tuple(int(round(c1[i] + (c2[i] - c1[i]) * t)) for i in range(4))


class Canvas:
    def __init__(self):
        self.px = [[None] * N for _ in range(N)]

    def set(self, x, y, c):
        if 0 <= x < N and 0 <= y < N and c is not None:
            self.px[y][x] = c

    def get(self, x, y):
        if 0 <= x < N and 0 <= y < N:
            return self.px[y][x]
        return None

    def poly(self, pts, colfn):
        """Fill polygon (pixel centres inside). colfn(x, y) -> colour."""
        xs = [p[0] for p in pts]
        ys = [p[1] for p in pts]
        for y in range(max(0, int(min(ys)) - 1), min(N, int(max(ys)) + 2)):
            for x in range(max(0, int(min(xs)) - 1), min(N, int(max(xs)) + 2)):
                if inside(x + 0.5, y + 0.5, pts):
                    self.set(x, y, colfn(x, y))

    def line(self, x0, y0, x1, y1, colfn):
        steps = int(max(abs(x1 - x0), abs(y1 - y0))) + 1
        for i in range(steps):
            t = i / max(1, steps - 1)
            x = round(x0 + (x1 - x0) * t)
            y = round(y0 + (y1 - y0) * t)
            self.set(x, y, colfn(x, y) if callable(colfn) else colfn)

    def outline(self, color, diagonal=False):
        add = []
        for y in range(N):
            for x in range(N):
                if self.px[y][x] is not None:
                    continue
                nbrs = [(1, 0), (-1, 0), (0, 1), (0, -1)]
                if diagonal:
                    nbrs += [(1, 1), (-1, -1), (1, -1), (-1, 1)]
                if any(self.get(x + dx, y + dy) is not None and self.get(x + dx, y + dy) != color
                       for dx, dy in nbrs):
                    add.append((x, y))
        for x, y in add:
            self.px[y][x] = color

    def image(self):
        img = Image.new('RGBA', (N, N), (0, 0, 0, 0))
        for y in range(N):
            for x in range(N):
                if self.px[y][x] is not None:
                    img.putpixel((x, y), self.px[y][x])
        return img


def inside(x, y, pts):
    n = len(pts)
    c = False
    j = n - 1
    for i in range(n):
        xi, yi = pts[i]
        xj, yj = pts[j]
        if (yi > y) != (yj > y) and x < (xj - xi) * (y - yi) / (yj - yi + 1e-12) + xi:
            c = not c
        j = i
    return c


def ramp(colors):
    """Return f(t) for t in 0..1 picking from a list of colours (pixel-art banding)."""
    def f(t):
        t = max(0.0, min(0.999, t))
        return colors[int(t * len(colors))]
    return f


# Shared palettes
OUT = hexc('1a1320')
NETH_D, NETH_M, NETH_L = hexc('2a2328'), hexc('4a3f45'), hexc('6d6168')
GOLD_D, GOLD_M, GOLD_L = hexc('9c6a1c'), hexc('e0a83a'), hexc('ffe27a')
WOOD_D, WOOD_M, WOOD_L = hexc('4a2a17'), hexc('7a4a28'), hexc('a8703d')


def diag_t(x, y):
    """0 at bottom-left, 1 at top-right along the main item diagonal."""
    return ((x + (15 - y)) / 30.0)


def hilt(c, gem, guard=(NETH_D, NETH_M, NETH_L), grip=(WOOD_D, WOOD_M), pommel=None, gx=5, gy=10, wide=2):
    """Standard diagonal handle + crossguard. Guard centred on (gx, gy)."""
    # grip
    for i in range(1, 4):
        c.set(gx - i, gy + i, grip[1] if i % 2 else grip[0])
    # pommel
    pm = pommel or guard
    c.set(gx - 4, gy + 4, pm[2])
    c.set(gx - 4, gy + 3, pm[1])
    c.set(gx - 3, gy + 4, pm[0])
    # crossguard perpendicular to blade (along +x,+y)
    for k in range(-wide, wide + 1):
        col = guard[1] if abs(k) < wide else guard[0]
        c.set(gx + k, gy + k, col)
        if abs(k) == wide:
            c.set(gx + k, gy + k - 1, guard[2] if k < 0 else guard[0])
    c.set(gx, gy, gem)


def blade(c, length, width_fn, colfn, gx=5, gy=10):
    """Blade running from just above the guard up-right. width_fn(i) -> half width in pixels (0,1,2)."""
    for i in range(1, length + 1):
        bx, by = gx + i, gy - i
        w = width_fn(i)
        # perpendicular direction to (+1,-1) is (+1,+1)
        for k in range(-w, w + 1):
            for ox, oy in ((k, k), (k + 1, k) if k < w else (k, k)):
                c.set(bx + ox, by + oy, colfn(bx + ox, by + oy, k, w, i))


# ------------------------------------------------------------------- weapons

def emberfang():
    c = Canvas()
    reds = [hexc('7a1408'), hexc('b8260c'), hexc('ea4a12'), hexc('ff7a1f'), hexc('ffb43a'), hexc('ffe27a')]
    def col(x, y, k, w, i):
        t = i / 9.0
        base = int(t * 3.2) + (1 if k < 0 else 0) + (1 if k == -w else 0)
        return reds[max(0, min(len(reds) - 1, base))]
    blade(c, 9, lambda i: 1 if i < 8 else 0, col)
    # flame licks on the upper edge
    for (x, y, cc) in [(8, 5, reds[3]), (10, 3, reds[4]), (12, 1, reds[5]), (7, 5, reds[2]), (9, 3, reds[3]), (11, 1, reds[4])]:
        if c.get(x, y) is None:
            c.set(x, y, cc)
    c.set(13, 0, reds[5])
    hilt(c, hexc('ffb43a'), grip=(hexc('3a1a10'), hexc('6a2a14')))
    c.outline(OUT)
    return c


def stormpiercer():
    c = Canvas()
    pale = [hexc('8a7a3a'), hexc('d8c45a'), hexc('fff27a'), hexc('ffffff')]
    def col(x, y, k, w, i):
        if k == 0 and w == 0:
            return pale[2]
        return pale[3] if k < 0 else pale[1]
    blade(c, 10, lambda i: 0 if i > 2 else 1, col)
    # zig-zag arc along the blade
    spark = hexc('7fe7ff')
    for (x, y) in [(8, 9), (9, 8), (9, 7), (11, 6), (12, 5), (12, 4), (14, 3)]:
        if c.get(x, y) is None:
            c.set(x, y, spark)
    copper = (hexc('6a3a22'), hexc('c26a3d'), hexc('f0a070'))
    hilt(c, hexc('4fe0c0'), guard=copper, grip=(hexc('2a3a4a'), hexc('3f5a70')), wide=2)
    c.set(3, 9, hexc('4fa58a'))
    c.set(7, 13, hexc('4fa58a'))
    c.outline(OUT)
    return c


def voidstep():
    c = Canvas()
    vio = [hexc('1a0a2a'), hexc('3a1660'), hexc('6a2aa8'), hexc('a64dff'), hexc('e0a8ff')]
    def col(x, y, k, w, i):
        if k == -w:
            return vio[4] if i > 2 else vio[3]
        if k == w:
            return vio[1]
        return vio[0] if (i % 3 == 0) else vio[2]
    # short curved dagger: offset blade slightly as it rises
    blade(c, 7, lambda i: 1 if i < 6 else 0, col, gx=6, gy=10)
    c.set(14, 3, vio[4])
    hilt(c, hexc('ff5cf0'), guard=(hexc('120818'), hexc('2a1a3a'), hexc('5a3a7a')),
         grip=(hexc('1a1020'), hexc('3a2a4a')), gx=6, gy=10, wide=1)
    c.outline(OUT)
    # void motes
    for (x, y) in [(3, 3), (1, 6), (5, 1)]:
        c.set(x, y, vio[3])
    c.set(2, 2, vio[2])
    return c


def thornwhisper():
    c = Canvas()
    greens = [hexc('1e4a1e'), hexc('2f7a2a'), hexc('4fb43a'), hexc('8fe060'), hexc('d8ff9a')]
    def col(x, y, k, w, i):
        if k == -w:
            return greens[3]
        if k == w:
            return greens[1]
        return greens[2] if (i % 4) else greens[4]  # leaf veins
    widths = {1: 0, 2: 1, 3: 1, 4: 2, 5: 2, 6: 1, 7: 1, 8: 0, 9: 0}
    blade(c, 9, lambda i: widths.get(i, 0), col)
    # thorns
    thorn = hexc('d8c890')
    for (x, y) in [(9, 9), (12, 6), (6, 4), (9, 2)]:
        if c.get(x, y) is None:
            c.set(x, y, thorn)
    hilt(c, hexc('ff6ab0'), guard=(WOOD_D, WOOD_M, WOOD_L), grip=(hexc('2a4a1e'), hexc('3a6a2a')))
    c.outline(OUT)
    return c


def frostbind():
    c = Canvas()
    # handle from bottom-left up to the head
    c.line(2, 14, 11, 5, lambda x, y: WOOD_M if (x + y) % 2 else WOOD_D)
    c.line(3, 14, 11, 6, lambda x, y: WOOD_D)
    ice = [hexc('2a6a9a'), hexc('4fa8e0'), hexc('8fd8ff'), hexc('d8f4ff'), hexc('ffffff')]
    # crescent ice head on the upper-left of the handle top
    head = [(5.0, 2.0), (8.5, 0.5), (12.5, 2.0), (13.5, 5.5), (10.5, 8.5), (9.0, 5.5), (6.0, 6.5), (4.0, 5.0)]
    def headcol(x, y):
        d = (x - 4) + (y - 1) * 0.6
        if x <= 5 or y <= 1:
            return ice[4]
        return ice[int(max(0, min(4, 4 - d / 2.4)))]
    c.poly(head, headcol)
    # notch between blade and back spike
    c.set(10, 6, None)
    # metal binding over the handle
    for (x, y) in [(10, 5), (11, 4), (11, 5), (12, 4)]:
        c.set(x, y, NETH_L if (x + y) % 2 else NETH_M)
    c.set(11, 4, hexc('8fd8ff'))
    c.outline(OUT)
    # frost sparkles
    c.set(2, 3, ice[3])
    c.set(14, 9, ice[2])
    return c


def gravemourn():
    c = Canvas()
    # long shaft
    c.line(2, 15, 10, 3, lambda x, y: hexc('3a3a3a') if (x + y) % 2 else hexc('242424'))
    c.line(3, 15, 11, 3, lambda x, y: hexc('1a1a1a'))
    # soul-steel blade curving out to the left from the top of the shaft
    soul = [hexc('0f3a3a'), hexc('1a7a70'), hexc('3fe0c5'), hexc('a8fff0')]
    pts = [(10.0, 1.5), (13.0, 0.5), (15.0, 2.0), (12.0, 3.4), (8.0, 3.6), (4.8, 5.0), (2.8, 7.5),
           (1.8, 11.5), (0.6, 8.5), (1.6, 5.2), (4.6, 2.4), (7.5, 1.4)]
    def bcol(x, y):
        # bright on the inner (lower) cutting edge
        edge = (x + y) - 8
        if edge >= 0 and (y >= 3 or x < 4):
            return soul[3]
        return soul[2] if (x + y) >= 5 else soul[1]
    c.poly(pts, bcol)
    # collar
    c.set(10, 3, hexc('6d6168'))
    c.set(11, 2, hexc('3fe0c5'))
    c.outline(OUT)
    # wisps
    c.set(5, 9, soul[2])
    c.set(4, 11, soul[1])
    c.set(14, 5, soul[2])
    return c


def galeheart():
    c = Canvas()
    # short handle
    c.line(2, 14, 8, 8, lambda x, y: hexc('d8e4ea') if (x + y) % 2 else hexc('9aaab4'))
    c.line(3, 14, 8, 9, lambda x, y: hexc('6a7a84'))
    sky = [hexc('5a8aa0'), hexc('8fc8dc'), hexc('b8e6f0'), hexc('eafcff')]
    cx, cy, r = 10.5, 5.5, 4.2
    for y in range(N):
        for x in range(N):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d <= r:
                light = (cx - (x + 0.5)) + (cy - (y + 0.5))
                idx = 1 + (1 if light > 0 else 0) + (1 if light > 3 else 0)
                if d > r - 1.0:
                    idx = max(0, idx - 1)
                c.set(x, y, sky[min(3, idx)])
    # swirl of wind etched in the head
    for (x, y) in [(9, 4), (10, 3), (11, 3), (12, 4), (12, 5), (11, 6), (10, 6), (10, 5)]:
        c.set(x, y, hexc('ffffff') if (x, y) != (10, 5) else sky[0])
    # flanges
    for (x, y) in [(14, 5), (10, 1), (6, 5), (10, 9)]:
        c.set(x, y, sky[1])
    c.set(8, 8, GOLD_M)
    c.outline(OUT)
    return c


def tidecaller():
    c = Canvas()
    shaft = lambda x, y: hexc('2f8a9a') if (x + y) % 2 else hexc('1f5a6a')
    c.line(1, 15, 10, 6, shaft)
    c.line(2, 15, 10, 7, lambda x, y: hexc('15404c'))
    sea = [hexc('1f5a6a'), hexc('2fb8c9'), hexc('7fe8f0'), hexc('e8ffff')]
    # three prongs pointing to the top-right
    prongs = [
        [(10, 6), (11, 5), (12, 4), (13, 3), (14, 2), (15, 1)],           # centre
        [(10, 4), (10, 3), (11, 2), (12, 1), (12, 0)],                   # upper-left prong
        [(12, 6), (13, 6), (14, 5), (15, 4)],                            # lower-right prong
    ]
    for p in prongs:
        for i, (x, y) in enumerate(p):
            c.set(x, y, sea[2] if i < len(p) - 1 else sea[3])
    # crossbar joining prongs
    for (x, y) in [(9, 5), (10, 5), (11, 6), (9, 4), (12, 7)]:
        c.set(x, y, sea[1])
    c.set(10, 5, GOLD_L)
    c.set(9, 7, GOLD_M)
    c.outline(OUT)
    # droplets
    c.set(4, 4, sea[2])
    c.set(6, 2, sea[1])
    return c


# --------------------------------------------------------------------- armor

def armor_palette():
    return [hexc('211a20'), hexc('3a3038'), hexc('5a4c56'), hexc('7a6a74')]


def draw_mask(rows, colmap):
    c = Canvas()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in colmap:
                c.set(x, y, colmap[ch])
    return c


def armor_colmap():
    a = armor_palette()
    return {'1': a[0], '2': a[1], '3': a[2], '4': a[3],
            'g': GOLD_M, 'G': GOLD_L, 'd': GOLD_D, 'v': hexc('b07aff'), 'V': hexc('e8d0ff'), 'o': OUT}


def helm():
    rows = [
        "................",
        "................",
        ".....oooooo.....",
        "....o344443o....",
        "...o34VVvv43o...",
        "..o3gGGGGGGg3o..",
        "..o3222222223o..",
        "..o3221111223o..",
        "..o32oooooo23o..",
        "..o32o....o23o..",
        "..o3go....og3o..",
        "..odgo....ogdo..",
        "...oo......oo...",
        "................",
        "................",
        "................",
    ]
    return draw_mask(rows, armor_colmap())


def cuirass():
    rows = [
        "................",
        "..ooooo..ooooo..",
        ".o3443goog3443o.",
        ".o3332gGGg2333o.",
        ".oo332gvVg233oo.",
        "..o332ggggg33o..",
        "...o32222223o...",
        "...o3g2112g3o...",
        "...o32211223o...",
        "...o3g2112g3o...",
        "...o32222223o...",
        "...odgggggggdo..",
        "....oooooooooo..",
        "................",
        "................",
        "................",
    ]
    return draw_mask(rows, armor_colmap())


def greaves():
    rows = [
        "................",
        "...oooooooooo...",
        "...odggggVggdo..",
        "...o34433443o...",
        "...o3322o2233o..",
        "...o332oo2233o..",
        "...o3g2oo2g3o...",
        "...o322oo223o...",
        "...o322oo223o...",
        "...o3g2oo2g3o...",
        "...o322oo223o...",
        "...o322oo223o...",
        "...odggoogggdo..",
        "....oooo.oooo...",
        "................",
        "................",
    ]
    return draw_mask(rows, armor_colmap())


def treads():
    rows = [
        "................",
        "................",
        "................",
        "................",
        "................",
        "...oooo..oooo...",
        "...o34o..o34o...",
        "...o32o..o32o...",
        "...og2o..og2o...",
        "...o32o..o32o...",
        "..o3V2o..o3V2o..",
        ".o3322o..o3322o.",
        ".o3222o..o3222o.",
        ".odgggo..odgggo.",
        "..ooooo..ooooo..",
        "................",
    ]
    return draw_mask(rows, armor_colmap())


# ----------------------------------------------------------------- crafting items

def dormant(color_hex):
    """A sealed crystal shard tinted with the relic's colour, bound by a gold seal."""
    base = hexc(color_hex)
    dark = mix(base, hexc('000000'), 0.55)
    mid = mix(base, hexc('000000'), 0.2)
    light = mix(base, hexc('ffffff'), 0.45)
    white = mix(base, hexc('ffffff'), 0.85)
    c = Canvas()
    pts = [(8, 0.5), (11.5, 4), (11.5, 11), (8, 15.2), (4.5, 11), (4.5, 4)]
    def col(x, y):
        if x < 7:
            return light if y < 8 else mid
        if x == 7:
            return white if y < 6 else light
        return mid if y < 9 else dark
    c.poly(pts, col)
    # gold seal band
    for x in range(4, 12):
        if c.get(x, 7) is not None:
            c.set(x, 7, GOLD_M)
        if c.get(x, 8) is not None:
            c.set(x, 8, GOLD_D)
    c.set(7, 7, GOLD_L)
    c.set(8, 7, GOLD_L)
    c.outline(OUT)
    c.set(13, 2, light)
    c.set(2, 12, mid)
    return c


def relic_core():
    c = Canvas()
    cx, cy = 7.5, 7.5
    core = [hexc('fff8d0'), hexc('ffe27a'), hexc('f0b040'), hexc('c07020')]
    for y in range(N):
        for x in range(N):
            d = math.hypot(x + 0.5 - cx - 0.5, y + 0.5 - cy - 0.5)
            if d <= 4.2:
                idx = 0 if d < 1.5 else 1 if d < 2.8 else 2 if d < 3.6 else 3
                c.set(x, y, core[idx])
    # silver cage ribs
    cage = hexc('c8c8d8')
    for i in range(3, 13):
        c.set(i, 3 if i in (7, 8) else (2 if i in (6, 9) else None), cage) if False else None
    for (x, y) in [(8, 2), (8, 13), (2, 8), (13, 8), (4, 4), (11, 4), (4, 11), (11, 11),
                   (8, 3), (8, 12), (3, 8), (12, 8)]:
        c.set(x, y, cage)
    c.set(7, 7, hexc('ffffff'))
    c.outline(OUT)
    # glints
    c.set(1, 2, core[1])
    c.set(14, 13, core[1])
    return c


def shrine_core():
    c = Canvas()
    stone = [hexc('2a2030'), hexc('4a3a58'), hexc('6a5a80')]
    rows = [
        "................",
        "......V.........",
        ".....vVv........",
        "......v.........",
        "................",
        "...ccccccccc....",
        "...c1222221c....",
        "....c12221c.....",
        ".....c121c......",
        ".....c121c......",
        ".....c121c......",
        "....c12221c.....",
        "...c1222221c....",
        "..cgggggggggc...",
        "..ccccccccccc...",
        "................",
    ]
    cm = {'1': stone[0], '2': stone[1], '3': stone[2], 'c': OUT, 'g': GOLD_M,
          'v': hexc('9b5cff'), 'V': hexc('e9d7ff')}
    c = draw_mask(rows, cm)
    # shift right by one pixel to centre it
    shifted = Canvas()
    for y in range(N):
        for x in range(N):
            if c.get(x, y) is not None:
                shifted.set(x + 1, y, c.get(x, y))
    c = shifted
    # top face highlight
    for x in range(5, 12):
        c.set(x, 6, stone[2])
    c.set(8, 7, hexc('9b5cff'))
    # crystal glow halo
    for (x, y) in [(5, 2), (9, 2), (7, 0), (7, 4)]:
        c.set(x, y, hexc('7a3cff'))
    return c


WEAPONS = {
    'emberfang': emberfang, 'tidecaller': tidecaller, 'galeheart': galeheart, 'gravemourn': gravemourn,
    'stormpiercer': stormpiercer, 'frostbind': frostbind, 'voidstep': voidstep, 'thornwhisper': thornwhisper,
}
ARMOR = {'wardplate_helm': helm, 'wardplate_cuirass': cuirass, 'wardplate_greaves': greaves, 'wardplate_treads': treads}
COLORS = {
    'emberfang': 'FF6A1F', 'tidecaller': '2FB8C9', 'galeheart': 'B8E6F0', 'gravemourn': '3FE0C5',
    'stormpiercer': 'FFD93B', 'frostbind': '8FD8FF', 'voidstep': 'A64DFF', 'thornwhisper': '5FD35F',
    'wardplate_helm': 'E8C15A', 'wardplate_cuirass': 'E8C15A', 'wardplate_greaves': 'E8C15A', 'wardplate_treads': 'E8C15A',
}


def main():
    out_dir, preview_path = sys.argv[1], sys.argv[2]
    import os
    os.makedirs(out_dir, exist_ok=True)
    images = {}
    for name, fn in {**WEAPONS, **ARMOR}.items():
        images[name] = fn().image()
    for name, col in COLORS.items():
        images['dormant_' + name] = dormant(col).image()
    images['relic_core'] = relic_core().image()
    images['shrine_core'] = shrine_core().image()

    for name, img in images.items():
        img.save(os.path.join(out_dir, name + '.png'))

    # preview sheet: main items large, dormant row smaller
    order = list(WEAPONS) + list(ARMOR) + ['relic_core', 'shrine_core']
    scale, pad, cols = 10, 14, 7
    rows = math.ceil(len(order) / cols)
    W = cols * (N * scale + pad) + pad
    H = rows * (N * scale + pad) + pad + (N * 5 + pad) * 2
    sheet = Image.new('RGBA', (W, H), (40, 36, 46, 255))
    for i, name in enumerate(order):
        x = pad + (i % cols) * (N * scale + pad)
        y = pad + (i // cols) * (N * scale + pad)
        tile = Image.new('RGBA', (N * scale, N * scale), (62, 56, 70, 255))
        tile.alpha_composite(images[name].resize((N * scale, N * scale), Image.NEAREST))
        sheet.alpha_composite(tile, (x, y))
    y0 = pad + rows * (N * scale + pad)
    for i, name in enumerate(COLORS):
        x = pad + i * (N * 5 + 8)
        sheet.alpha_composite(images['dormant_' + name].resize((N * 5, N * 5), Image.NEAREST), (x, y0))
    sheet.save(preview_path)
    print('wrote', len(images), 'textures')


if __name__ == '__main__':
    main()
