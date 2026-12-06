"""Builds the Google Play graphics in docs/google-play/graphics from the README screenshots.

    python tools/play.py

Takes docs/screenshots/<lang>/<n>-<name>.png (1080x2340 phone screenshots of the demo build) and writes the 512 px
icon, the 1024x500 feature graphics, the 1600x900 launch posts and six 1080x1920 captioned screenshots per language.
Play wants screenshots no longer than twice their width, so each screen runs off the bottom edge under its caption.
The look is the app's dusk: a deep blue-black room lit by one of the route paintings, captions in Literata ivory with
an italic line in lamplight amber. The banner and the post are Dorothy meeting the Cowardly Lion (The Wizard of Oz), fading into dusk.
Needs `pip install pillow`.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageEnhance, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs/google-play/graphics"
SHOTS = ROOT / "docs/screenshots"
RES = ROOT / "app/src/main/res"
ROUTES = ROOT / "app/src/main/assets/routes"
DISPLAY = RES / "font/literata_display.ttf"
ITALIC = RES / "font/literata_display_italic.ttf"
SERIF = RES / "font/literata_semibold.ttf"

# The dark palette (ui/kit/Theme.kt): dusk paper, moonlit ivory ink, lamplight; the icon's background from colors.xml.
DUSK = (0x14, 0x16, 0x1B)
DEEP = (0x0D, 0x0F, 0x13)
INK = (0xED, 0xE5, 0xD4)
SOFT = (0xB4, 0xAB, 0x9A)
LAMP = (0xE0, 0xAE, 0x62)
LAMP_DEEP = (0xA2, 0x64, 0x1C)
EDGE = (0x36, 0x3B, 0x46)
ICON_BG = (0x2F, 0x3D, 0x5C)

NAME = {"en": "Pagewalker", "ru": "Книгоходцы"}
LINES = {
    "en": ("A step counter that walks you", "along roads from books"),
    "ru": ("Шагомер, с которым вы идёте", "по дорогам из книг"),
}
# The banner's painting: a route, a stage, and where the figures are (the crop's centre, as a fraction of the height).
BANNER = ("oz", "06", .30)

# The order in the store, the caption (a line or two), the italic line, and the painting that lights the room.
PAGES = [
    ("1-path", ("Your steps walk", "the road of a book"), "Dorothy is already there. Catch up!",
     ("Ваши шаги идут", "по дороге из книги"), "Дороти уже там. Догоняйте!", ("oz", "06")),
    ("4-stage", ("Every stage", "opens a page"), "a painting, a passage, and the place today",
     ("Каждый этап", "открывает страницу"), "картина, отрывок и что там сейчас", ("oz", "02")),
    ("2-shelf", ("25 routes,", "from 3 to 40 000 km"), "novels, tales, chronicles and real trails",
     ("25 маршрутов:", "от 3 до 40 000 км"), "романы, сказки, хроники и тропы", ("odyssey", "01")),
    ("3-book", ("Pick a book", "and set off"), "the hero's shadow walks beside you",
     ("Возьмите книгу", "и в путь"), "тень героя идёт рядом", ("cevennes", "01")),
    ("5-diary", ("A streak", "of lanterns"), "for every day you reach your goal",
     ("Серия", "фонарей"), "за каждый день, когда пройдена норма", ("christmas", "01")),
    ("6-ticket", ("Your reader's ticket", "and postcards"), "kilometres, routes walked, stages to send",
     ("Читательский билет", "и открытки"), "километры, маршруты и этапы для друзей", ("whw", "01")),
]


def font(path, size):
    return ImageFont.truetype(str(path), size)


def fit(path, text, size, width):
    while size > 20 and font(path, size).getlength(text) > width:
        size -= 2
    return font(path, size)


def painting(route, stage):
    p = ROUTES / route / "img" / f"{stage}.webp"
    if not p.exists():
        p = ROUTES / route / "cover.webp"
    return Image.open(p).convert("RGB")


def room(W, H, art):
    """Dusk lit by a painting: the painting blurred and dimmed at the top, sinking into blue-black below."""
    g = Image.new("RGB", (W, H), DUSK)
    k = W / art.width
    glow = art.resize((W, round(art.height * k)), Image.LANCZOS).filter(ImageFilter.GaussianBlur(28))
    glow = ImageEnhance.Brightness(glow).enhance(.55)
    mask = Image.new("L", glow.size, 0)
    d = ImageDraw.Draw(mask)
    fade = round(H * .62)
    for y in range(min(fade, glow.height)):
        t = y / fade
        d.line([(0, y), (W, y)], fill=round(255 * (1 - t) ** 1.6))
    g.paste(glow, (0, 0), mask)
    return g.convert("RGBA")


def rounded(im, r):
    mask = Image.new("L", im.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, im.width - 1, im.height - 1), r, fill=255)
    out = im.convert("RGBA")
    out.putalpha(mask)
    return out


def shadow(g, box, r, blur=30, off=(0, 20), alpha=170):
    x0, y0, x1, y1 = box
    pad = blur * 3
    sh = Image.new("RGBA", (x1 - x0 + 2 * pad, y1 - y0 + 2 * pad), (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle((pad, pad, pad + x1 - x0, pad + y1 - y0), r, fill=(0, 0, 0, alpha))
    g.alpha_composite(sh.filter(ImageFilter.GaussianBlur(blur)), (x0 - pad + off[0], y0 - pad + off[1]))


def screenshot(src, lines, sub, art):
    W, H = 1080, 1920
    g = room(W, H, art)
    d = ImageDraw.Draw(g)
    f = min((fit(DISPLAY, l, 84, W - 120) for l in lines), key=lambda x: x.size)
    y = 96
    for l in lines:
        d.text((W / 2, y), l, font=f, fill=INK, anchor="ma")
        y += round(f.size * 1.16)
    sf = fit(ITALIC, sub, 50, W - 140)
    d.text((W / 2, y + 12), sub, font=sf, fill=LAMP, anchor="ma")
    top = y + 12 + sf.size + 70
    im = Image.open(src).convert("RGB")
    w, r, b = 860, 52, 10
    im = im.resize((w, round(im.height * w / im.width)), Image.LANCZOS)
    x = (W - w) // 2
    im = im.crop((0, 0, w, H - top + 120))
    # a thin dark bezel with a lamplit edge, the screen running off the bottom
    shadow(g, (x - b, top - b, x + w + b, H + 200), r + b)
    frame = Image.new("RGBA", (w + 2 * b, im.height + 2 * b), (0, 0, 0, 0))
    ImageDraw.Draw(frame).rounded_rectangle((0, 0, frame.width - 1, frame.height - 1), r + b, fill=DEEP + (255,),
                                            outline=EDGE + (255,), width=3)
    frame.alpha_composite(rounded(im, r), (b, b))
    g.alpha_composite(frame, (x - b, top - b))
    return g.convert("RGB")


def icon_square(size):
    """The adaptive icon flattened: the visible middle two thirds of the 108 dp foreground on its blue background."""
    fg = Image.open(RES / "drawable-nodpi/ic_launcher_fg.webp").convert("RGBA")
    s = fg.width
    bg = Image.new("RGBA", (s, s), ICON_BG + (255,))
    bg.alpha_composite(fg)
    k = s * 72 // 108
    o = (s - k) // 2
    return bg.crop((o, o, o + k, o + k)).resize((size, size), Image.LANCZOS)


def logo(size):
    """The icon as a launcher shows it: a rounded square."""
    sq = icon_square(size)
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size - 1, size - 1), size * .22, fill=255)
    sq.putalpha(mask)
    return sq


def banner(lang, W, H, scale):
    """The painting on the right, fading into dusk on the left under the name and the line."""
    route, stage, cy = BANNER
    art = painting(route, stage)
    pw = round(W * .66)
    k = pw / art.width
    art = art.resize((pw, round(art.height * k)), Image.LANCZOS)
    y = max(0, min(art.height - H, round(art.height * cy - H / 2)))
    g = Image.new("RGBA", (W, H), DUSK + (255,))
    g.paste(art.crop((0, y, pw, y + H)), (W - pw, 0))
    mask = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(mask)
    x0, x1 = W - pw, W - pw + round(pw * .45)
    for x in range(W):
        t = 0. if x <= x0 else min(1., (x - x0) / (x1 - x0))
        d.line([(x, 0), (x, H)], fill=round(255 * (1 - t * t * (3 - 2 * t))))
    g.paste(Image.new("RGBA", (W, H), DUSK + (255,)), (0, 0), mask)
    s = lambda v: round(v * scale)
    g.alpha_composite(logo(s(104)), (s(54), s(58)))
    d = ImageDraw.Draw(g)
    name = NAME[lang]
    d.text((s(178), s(110)), name, font=fit(DISPLAY, name, s(64), s(330)), fill=INK, anchor="lm")
    d.line((s(58), s(206), s(200), s(206)), fill=LAMP, width=s(4))
    lines = LINES[lang]
    f = min((fit(SERIF, l, s(30), s(430)) for l in lines), key=lambda x: x.size)
    d.text((s(56), s(236)), lines[0], font=f, fill=SOFT)
    d.text((s(56), s(236) + round(f.size * 1.3)), lines[1], font=fit(ITALIC, lines[1], s(40), s(440)), fill=LAMP)
    return g, d


def feature(lang):
    g, _ = banner(lang, 1024, 500, 1)
    g.convert("RGB").save(OUT / f"feature-graphic-{lang}.png", optimize=True)


def post(lang):
    """The launch post: the banner's look at 1600x900, with a «now on Google Play» plaque."""
    g, d = banner(lang, 1600, 900, 1.5)
    plaque = "Now on Google Play" if lang == "en" else "Теперь в Google Play"
    pf = font(SERIF, 44)
    tw = int(pf.getlength(plaque))
    px, py, ph = 84, 660, 96
    d.rounded_rectangle((px, py + 8, px + tw + 96, py + ph + 8), 48, fill=LAMP_DEEP)
    d.rounded_rectangle((px, py, px + tw + 96, py + ph), 48, fill=LAMP)
    d.text((px + 48, py + ph // 2), plaque, font=pf, fill=DUSK, anchor="lm")
    g.convert("RGB").save(OUT / f"post-{lang}.png", optimize=True)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    # Play wants a full square and rounds the corners itself.
    icon_square(512).convert("RGB").save(OUT / "icon-512.png", optimize=True)
    for lang in ("en", "ru"):
        feature(lang)
        post(lang)
        folder = OUT / f"screenshots-{lang}"
        folder.mkdir(exist_ok=True)
        for i, (name, en, en_sub, ru, ru_sub, art) in enumerate(PAGES, 1):
            lines, sub = (en, en_sub) if lang == "en" else (ru, ru_sub)
            shot = screenshot(SHOTS / lang / f"{name}.png", lines, sub, painting(*art))
            shot.save(folder / f"{i}.png", optimize=True)
    print("done:", OUT)


if __name__ == "__main__":
    main()
