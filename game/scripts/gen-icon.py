#!/usr/bin/env python3
"""Generates the Block City launcher icon (adaptive vector + legacy PNG mipmaps).

Usage: python3 scripts/gen-icon.py   (run from anywhere; writes into android/res)
Requires Pillow for the PNG fallbacks (API 24/25 devices).
"""
import os

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'android', 'res')

SKY_TOP = '#4FC3F7'
SKY = '#81D4FA'
SUN = '#FFD54F'
GROUND = '#43A047'
ROAD = '#455A64'
WINDOW = '#263238'
# (x0, x1, top, color) in the 108x108 adaptive-icon viewport, bottom at y=78
BUILDINGS = [
    (24, 35, 52, '#E0533D'),
    (35, 49, 36, '#F2B134'),
    (49, 60, 46, '#7E57C2'),
    (60, 73, 30, '#ECEFF1'),
    (73, 84, 50, '#26A69A'),
]
BOTTOM = 78
SUN_C = (33, 37, 5)


def windows(x0, x1, top):
    """Small window squares inside a building."""
    out = []
    w = x1 - x0
    cols = 2 if w < 13 else 3
    size = 2.2
    gap = (w - cols * size) / (cols + 1)
    y = top + 3.5
    while y + size < BOTTOM - 4:
        for c in range(cols):
            x = x0 + gap + c * (size + gap)
            out.append((x, y, size))
        y += 5.0
    return out


def rect_path(x0, y0, x1, y1):
    return f'M{x0:.2f},{y0:.2f}H{x1:.2f}V{y1:.2f}H{x0:.2f}Z'


def write_vectors():
    paths = []
    cx, cy, r = SUN_C
    paths.append((SUN, f'M{cx - r},{cy}a{r},{r} 0 1,0 {2 * r},0a{r},{r} 0 1,0 {-2 * r},0Z'))
    for x0, x1, top, col in BUILDINGS:
        paths.append((col, rect_path(x0, top, x1, BOTTOM)))
        wins = ''.join(rect_path(x, y, x + s, y + s) for x, y, s in windows(x0, x1, top))
        paths.append((WINDOW, wins))
    paths.append((GROUND, rect_path(0, BOTTOM, 108, 108)))
    paths.append((ROAD, rect_path(0, BOTTOM + 3, 108, BOTTOM + 7)))
    body = '\n'.join(f'    <path android:fillColor="{c}" android:pathData="{d}" />' for c, d in paths)
    fg = ('<?xml version="1.0" encoding="utf-8"?>\n'
          '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
          '    android:width="108dp" android:height="108dp"\n'
          '    android:viewportWidth="108" android:viewportHeight="108">\n'
          f'{body}\n</vector>\n')
    os.makedirs(os.path.join(RES, 'drawable'), exist_ok=True)
    with open(os.path.join(RES, 'drawable', 'ic_launcher_foreground.xml'), 'w') as f:
        f.write(fg)
    os.makedirs(os.path.join(RES, 'values'), exist_ok=True)
    with open(os.path.join(RES, 'values', 'ic_launcher_background.xml'), 'w') as f:
        f.write('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
                f'    <color name="ic_launcher_background">{SKY}</color>\n</resources>\n')
    adaptive = ('<?xml version="1.0" encoding="utf-8"?>\n'
                '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
                '    <background android:drawable="@color/ic_launcher_background" />\n'
                '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
                '</adaptive-icon>\n')
    d = os.path.join(RES, 'mipmap-anydpi-v26')
    os.makedirs(d, exist_ok=True)
    for name in ('ic_launcher.xml', 'ic_launcher_round.xml'):
        with open(os.path.join(d, name), 'w') as f:
            f.write(adaptive)


def write_pngs():
    from PIL import Image, ImageDraw
    ss = 4
    # legacy icons show the 108 viewport cropped to [14, 94]
    crop0, crop1 = 14.0, 94.0
    for folder, px in (('mdpi', 48), ('hdpi', 72), ('xhdpi', 96), ('xxhdpi', 144), ('xxxhdpi', 192)):
        big = px * ss
        k = big / (crop1 - crop0)

        def T(v):
            return (v - crop0) * k

        img = Image.new('RGBA', (big, big), SKY)
        d = ImageDraw.Draw(img)
        # simple vertical sky gradient
        for y in range(big):
            t = y / big
            a = tuple(int(int(SKY_TOP[i:i + 2], 16) * (1 - t) + int(SKY[i:i + 2], 16) * t) for i in (1, 3, 5))
            d.line([(0, y), (big, y)], fill=a)
        cx, cy, r = SUN_C
        d.ellipse([T(cx - r), T(cy - r), T(cx + r), T(cy + r)], fill=SUN)
        for x0, x1, top, col in BUILDINGS:
            d.rectangle([T(x0), T(top), T(x1), T(BOTTOM)], fill=col)
            for x, y, s in windows(x0, x1, top):
                d.rectangle([T(x), T(y), T(x + s), T(y + s)], fill=WINDOW)
        d.rectangle([0, T(BOTTOM), big, big], fill=GROUND)
        d.rectangle([0, T(BOTTOM + 3), big, T(BOTTOM + 7)], fill=ROAD)
        for name, shape in (('ic_launcher.png', 'rounded'), ('ic_launcher_round.png', 'circle')):
            mask = Image.new('L', (big, big), 0)
            md = ImageDraw.Draw(mask)
            m = big * 0.04
            if shape == 'circle':
                md.ellipse([m, m, big - m, big - m], fill=255)
            else:
                md.rounded_rectangle([m, m, big - m, big - m], radius=big * 0.18, fill=255)
            out = Image.new('RGBA', (big, big), (0, 0, 0, 0))
            out.paste(img, (0, 0), mask)
            out = out.resize((px, px), Image.LANCZOS)
            dd = os.path.join(RES, f'mipmap-{folder}')
            os.makedirs(dd, exist_ok=True)
            out.save(os.path.join(dd, name), optimize=True)


if __name__ == '__main__':
    write_vectors()
    try:
        write_pngs()
    except ImportError:
        print('Pillow not installed: skipped PNG fallback icons')
    print('icons written to', os.path.normpath(RES))
