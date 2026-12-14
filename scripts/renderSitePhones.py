"""Renders the download page's phone pictures from real app screenshots.

    python scripts/renderSitePhones.py <screenshots dir> docs/download

Needs Pillow. Writes telefaona(-kely).jpg (hero, on #004E64) and
teny(-kely).jpg (Teny ho anao band, on #EDE3D3, the band's CSS colour).

Screenshots (1080x2280, emulator ancien_api34 with the site APK) named:
cap-bible.png (Marka 16), teny-feeling.png ("Manahoana ny toe-ponao", Kivy
chosen), teny-choice.png (Kivy sy reraka am-po, "Ohatra" open), home2.png
(home screen, widget widened to full width). Clean status bar with Android's
demo mode:
    adb shell settings put global sysui_demo_allowed 1
    adb shell am broadcast -a com.android.systemui.demo -e command enter
    ... -e command clock -e hhmm 0730
    ... -e command network -e mobile show -e level 4 -e datatype 4g
    ... -e command battery -e level 86 -e plugged false
    ... -e command notifications -e visible false
Afterwards: -e command exit, and sysui_demo_allowed 0.
"""
import sys
from collections import Counter
from PIL import Image, ImageDraw, ImageFilter

S, OUT = sys.argv[1], sys.argv[2]
lum = lambda c: 0.3 * c[0] + 0.59 * c[1] + 0.11 * c[2]


def screen(path):
    """The screenshot, with status bar icons in one readable colour for its ground."""
    im = Image.open(path).convert('RGB')
    px = im.load()
    bg = Counter(px[x, 30] for x in range(im.width)).most_common(1)[0][0]
    bl = lum(bg)
    ink = (255, 255, 255) if bl < 128 else (70, 66, 62)
    for y in range(0, 78):
        for x in range(im.width):
            l = lum(px[x, y])
            if bl >= 128 and l > bl:  # white icons drawn on a light ground
                a = min(1.0, (l - bl) / max(1.0, 255 - bl) * 1.4)
            else:
                a = min(1.0, abs(l - bl) / 70.0)
            if a > 0.05:
                px[x, y] = tuple(int(b + (i - b) * a) for b, i in zip(bg, ink))
    return im


def phone(shot, w):
    bez = int(w * 0.035)
    sw = w - 2 * bez
    sh = int(sw * shot.height / shot.width)
    h = sh + 2 * bez
    rad = int(w * 0.13)
    srad = rad - bez
    body = Image.new('RGBA', (w + 8, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(body)
    for top, ln in ((0.22, 0.09), (0.36, 0.14)):
        d.rounded_rectangle((w - 2, int(h * top), w + 5, int(h * (top + ln))), 3, fill=(22, 30, 34, 255))
    d.rounded_rectangle((0, 0, w - 1, h - 1), rad, fill=(58, 70, 76, 255))
    d.rounded_rectangle((2, 2, w - 3, h - 3), rad - 2, fill=(14, 20, 23, 255))
    scr = shot.resize((sw, sh), Image.LANCZOS)
    m = Image.new('L', (sw, sh), 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, sw - 1, sh - 1), srad, fill=255)
    body.paste(scr, (bez, bez), m)
    cr = max(5, int(w * 0.022))
    cx, cy = w // 2, bez + int(sh * 0.016)
    d.ellipse((cx - cr, cy - cr, cx + cr, cy + cr), fill=(8, 10, 12, 255))
    d.ellipse((cx - cr // 3, cy - cr // 3, cx, cy), fill=(40, 52, 70, 255))
    glare = Image.new('L', (sw, sh), 0)
    ImageDraw.Draw(glare).polygon([(0, 0), (int(sw * 0.55), 0), (0, int(sh * 0.42))], fill=26)
    glare = glare.filter(ImageFilter.GaussianBlur(int(w * 0.04)))
    glare = Image.composite(glare, Image.new('L', (sw, sh), 0), m)
    white = Image.new('RGBA', (sw, sh), (255, 255, 255, 255))
    white.putalpha(glare)
    body.alpha_composite(white, (bez, bez))
    return body


def shadow(layer, blur, alpha):
    a = layer.split()[3].point(lambda v: alpha if v else 0)
    sh = Image.new('RGBA', layer.size, (0, 0, 0, 0))
    sh.putalpha(a)
    pad = blur * 3
    big = Image.new('RGBA', (layer.width + 2 * pad, layer.height + 2 * pad), (0, 0, 0, 0))
    big.paste(sh, (pad, pad))
    return big.filter(ImageFilter.GaussianBlur(blur)), pad


def pair(back_shot, front_shot, bg, name):
    W, H = 820, 1000
    canvas = Image.new('RGBA', (W, H), bg + (255,))
    back = phone(screen(f'{S}/{back_shot}'), 330).rotate(7, resample=Image.BICUBIC, expand=True)
    front = phone(screen(f'{S}/{front_shot}'), 360)
    for layer, x, y in ((back, 40, 70), (front, 380, 150)):
        sh, pad = shadow(layer, 26, 110 if lum(bg) < 128 else 70)
        canvas.alpha_composite(sh, (x - pad + 18, y - pad + 34))
        canvas.alpha_composite(layer, (x, y))
    big = canvas.convert('RGB')
    big.save(f'{OUT}/{name}.jpg', quality=82, optimize=True, progressive=True)
    big.resize((410, 500), Image.LANCZOS).save(f'{OUT}/{name}-kely.jpg', quality=78, optimize=True, progressive=True)


pair('cap-bible.png', 'teny-feeling.png', (0, 78, 100), 'telefaona')   # hero, #004E64
pair('teny-choice.png', 'home2.png', (237, 227, 211), 'teny')           # Teny ho anao band, #EDE3D3
print('ok')
