# Genera todos los iconos de Mix-top (web, escritorio y Android): azul + verde + detalle rojo con la letra M.
# Uso: python3 scripts/make-icons.py   (desde la raíz del proyecto)
from PIL import Image, ImageDraw, ImageChops, ImageFont, ImageFilter
import os, shutil

NAVY = (10, 13, 20, 255); NAVY2 = (17, 27, 48, 255)
BLUE = (77, 155, 255, 255); GREEN = (52, 217, 133, 255); WHITE = (238, 242, 250, 255); RED = (255, 59, 79, 255)
FONT = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'

def art(S):
    """Dibujo del icono sobre lienzo transparente SxS (sin fondo)."""
    im = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    cx, cy = S // 2, int(S * 0.43); r = int(S * 0.235); off = int(S * 0.125)
    # sombra suave bajo los discos
    sh = Image.new('RGBA', (S, S), (0, 0, 0, 0)); d = ImageDraw.Draw(sh)
    d.ellipse((cx - off - r, cy - r + S * 0.02, cx + off + r, cy + r + S * 0.02 + 0), fill=(0, 0, 0, 90))
    im = Image.alpha_composite(im, sh.filter(ImageFilter.GaussianBlur(S * 0.02)))
    for (x, col) in ((cx - off, BLUE), (cx + off, GREEN)):
        l = Image.new('RGBA', (S, S), (0, 0, 0, 0)); ImageDraw.Draw(l).ellipse((x - r, cy - r, x + r, cy + r), fill=col)
        im = Image.alpha_composite(im, l)
    m1 = Image.new('L', (S, S), 0); ImageDraw.Draw(m1).ellipse((cx - off - r, cy - r, cx - off + r, cy + r), fill=255)
    m2 = Image.new('L', (S, S), 0); ImageDraw.Draw(m2).ellipse((cx + off - r, cy - r, cx + off + r, cy + r), fill=255)
    im.paste(Image.new('RGBA', (S, S), WHITE), (0, 0), ImageChops.multiply(m1, m2))
    d = ImageDraw.Draw(im)
    # ecualizador
    bw = int(S * 0.038); gap = int(S * 0.026); hs = [0.05, 0.09, 0.14, 0.08, 0.12, 0.06]
    tot = len(hs) * bw + (len(hs) - 1) * gap; x = cx - tot // 2 - int(S * 0.075); base = int(S * 0.80)
    for h in hs:
        hh = int(S * h); d.rounded_rectangle((x, base - hh, x + bw, base), radius=bw // 2, fill=WHITE); x += bw + gap
    # insignia roja con la M
    bx, by, br = int(S * 0.745), int(S * 0.745), int(S * 0.165)
    d.ellipse((bx - br - S * 0.022, by - br - S * 0.022, bx + br + S * 0.022, by + br + S * 0.022), fill=NAVY)
    d.ellipse((bx - br, by - br, bx + br, by + br), fill=RED)
    f = ImageFont.truetype(FONT, int(br * 1.25))
    d.text((bx, by + int(br * 0.04)), 'M', font=f, fill=(255, 255, 255, 255), anchor='mm')
    return im

def bg(S, round_corner=True):
    im = Image.new('RGBA', (S, S), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    g = Image.new('RGBA', (S, S)); gd = ImageDraw.Draw(g)
    for y in range(S):
        t = y / S; gd.line((0, y, S, y), fill=tuple(int(NAVY2[i] * (1 - t) + NAVY[i] * t) for i in range(3)) + (255,))
    mask = Image.new('L', (S, S), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, S - 1, S - 1), radius=int(S * 0.22) if round_corner else 0, fill=255)
    im.paste(g, (0, 0), mask); return im

def icon(size, kind='normal'):
    S = size * 4
    a = art(S)
    if kind == 'normal':
        out = Image.alpha_composite(bg(S), a)
    elif kind == 'maskable':          # sin esquinas redondeadas y con margen de seguridad
        out = bg(S, False); sm = a.resize((int(S * .78), int(S * .78)), Image.LANCZOS); out.alpha_composite(sm, ((S - sm.width) // 2, (S - sm.height) // 2))
    elif kind == 'round':
        out = Image.alpha_composite(bg(S, False), a); m = Image.new('L', (S, S), 0); ImageDraw.Draw(m).ellipse((0, 0, S - 1, S - 1), fill=255)
        out.putalpha(ImageChops.multiply(out.getchannel('A'), m))
    elif kind == 'foreground':        # capa de primer plano de icono adaptable (zona segura ~61 %)
        out = Image.new('RGBA', (S, S), (0, 0, 0, 0)); sm = a.resize((int(S * .64), int(S * .64)), Image.LANCZOS)
        out.alpha_composite(sm, ((S - sm.width) // 2, (S - sm.height) // 2))
    return out.resize((size, size), Image.LANCZOS)

os.makedirs('www/icons', exist_ok=True); os.makedirs('assets', exist_ok=True); os.makedirs('desktop/build', exist_ok=True)
icon(192).save('www/icons/icon-192.png'); icon(512).save('www/icons/icon-512.png'); icon(512, 'maskable').save('www/icons/icon-maskable-512.png')
icon(1024).save('assets/icon.png'); icon(1024).save('desktop/build/icon.png'); icon(256).save('desktop/icon.png')
res = 'android/app/src/main/res'
for d, s, fg in (('mdpi', 48, 108), ('hdpi', 72, 162), ('xhdpi', 96, 216), ('xxhdpi', 144, 324), ('xxxhdpi', 192, 432)):
    icon(s).save(f'{res}/mipmap-{d}/ic_launcher.png'); icon(s, 'round').save(f'{res}/mipmap-{d}/ic_launcher_round.png')
    icon(fg, 'foreground').save(f'{res}/mipmap-{d}/ic_launcher_foreground.png')
os.makedirs(f'{res}/mipmap-anydpi-v26', exist_ok=True)
for n in ('ic_launcher', 'ic_launcher_round'):
    open(f'{res}/mipmap-anydpi-v26/{n}.xml', 'w').write('<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n    <background android:drawable="@color/ic_launcher_background"/>\n    <foreground android:drawable="@mipmap/ic_launcher_foreground"/>\n</adaptive-icon>\n')
open(f'{res}/values/ic_launcher_background.xml', 'w').write('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">#0A0D14</color>\n</resources>\n')
for p in (f'{res}/drawable-v24/ic_launcher_foreground.xml', f'{res}/drawable/ic_launcher_background.xml'):
    if os.path.exists(p): os.remove(p)
# vista previa
prev = Image.new('RGBA', (1180, 560), (30, 34, 44, 255)); prev.alpha_composite(icon(512), (20, 24)); prev.alpha_composite(icon(256, 'round'), (560, 24)); prev.alpha_composite(icon(256, 'maskable'), (840, 24)); prev.alpha_composite(icon(96), (560, 330)); prev.alpha_composite(icon(48), (700, 354))
prev.save(os.environ.get('PREVIEW', '/tmp/icon_preview.png')); print('iconos listos')
