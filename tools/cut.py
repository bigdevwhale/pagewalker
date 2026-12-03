"""Turns the Codex sheets in art/sheets into the app's pictures.

    python tools/cut.py            # everything
    python tools/cut.py icon       # only the launcher icon

st_<route>_<n>  → assets/routes/<route>/img/<n+1:02>.webp   stage pictures
cover_<route>   → assets/routes/<route>/cover.webp
map_<route>     → assets/routes/<route>/map.webp
icon_<x>        → the launcher icon (ICON_SHEET), docs/logo.png, docs/icon-512.png
"""
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy import ndimage

ROOT = Path(__file__).resolve().parent.parent
SHEETS = ROOT / "art" / "sheets"
ROUTES = ROOT / "app" / "src" / "main" / "assets" / "routes"
RES = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"


def fit(im, w):
    im = im.convert("RGB")
    return im.resize((w, round(w * im.height / im.width)), Image.LANCZOS) if im.width > w else im


def save(im, path, q=80):
    path.parent.mkdir(parents=True, exist_ok=True)
    im.save(path, "WEBP", quality=q, method=6)


def main():
    want = set(sys.argv[1:])
    for f in sorted(SHEETS.glob("*.png")):
        n = f.stem
        rid = re.sub(r"^(st|cover|map)_([a-z0-9]+?)(_\d+)?$", r"\2", n)
        if want and n not in want and rid not in want and not (want & {"all"}):
            if not ("icon" in want and n.startswith("icon")):
                continue
        if m := re.fullmatch(r"st_([a-z0-9]+)_(\d+)", n):
            save(fit(Image.open(f), 940), ROUTES / m.group(1) / "img" / f"{int(m.group(2)) + 1:02d}.webp", 78)
        elif m := re.fullmatch(r"cover_([a-z0-9]+)", n):
            save(fit(Image.open(f), 900), ROUTES / m.group(1) / "cover.webp", 82)
        elif n.startswith("obj_"):
            cutout(f, RES / f"{n[4:]}.webp")
        elif m := re.fullmatch(r"map_([a-z0-9]+)", n):
            save(fit(Image.open(f), 1080), ROUTES / m.group(1) / "map.webp", 80)
    if not want or "icon" in want:
        icon()
    print("done")


ICON_SHEET = "icon_a"
ICON_BG = (0x2F, 0x3D, 0x5C)


def cutout(src_path, dst, side=192):
    """A painted object on flat magenta → a transparent picture, trimmed and fitted in a square."""
    src = Image.open(src_path).convert("RGB")
    arr = np.array(src).astype(int)
    r, g, b = arr[..., 0], arr[..., 1], arr[..., 2]
    # how magenta a pixel is: red and blue high, green low
    mag = np.clip(((np.minimum(r, b) - g) - 60) / 90.0, 0, 1)
    lab, _ = ndimage.label(mag > 0.5)
    edge = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    back = np.isin(lab, list(edge))
    alpha = np.where(back, 0.0, 1.0 - mag * 0.9)
    alpha = np.array(Image.fromarray((alpha * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(0.8))).astype(float) / 255
    # pull the magenta fringe out of the edge colours
    rgb = arr.astype(float)
    spill = np.clip(np.minimum(r, b) - g, 0, None) * (1 - alpha)
    rgb[..., 0] -= spill * 0.6
    rgb[..., 2] -= spill * 0.6
    out = Image.fromarray(np.dstack([np.clip(rgb, 0, 255), alpha * 255]).astype(np.uint8), "RGBA")
    out = out.crop(out.getbbox())
    k = side * 0.94 / max(out.size)
    out = out.resize((max(1, round(out.width * k)), max(1, round(out.height * k))), Image.LANCZOS)
    sq = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    sq.paste(out, ((side - out.width) // 2, (side - out.height) // 2), out)
    dst.parent.mkdir(parents=True, exist_ok=True)
    sq.save(dst, "WEBP", quality=90)


def icon():
    src_path = SHEETS / f"{ICON_SHEET}.png"
    if not src_path.exists():
        return
    src = Image.open(src_path).convert("RGB")
    arr = np.array(src).astype(int)
    edge_px = np.concatenate([arr[:8].reshape(-1, 3), arr[-8:].reshape(-1, 3), arr[:, :8].reshape(-1, 3), arr[:, -8:].reshape(-1, 3)])
    bg = np.median(edge_px, axis=0)
    near = np.sqrt(((arr - bg) ** 2).sum(-1)) < 60
    lab, _ = ndimage.label(near)
    edge = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    back = np.isin(lab, list(edge))
    alpha = (~back).astype(np.uint8) * 255
    alpha = np.array(Image.fromarray(alpha).filter(ImageFilter.GaussianBlur(1.2)))
    subj = Image.fromarray(np.dstack([np.array(src), alpha]).astype(np.uint8), "RGBA")
    subj = subj.crop(subj.getbbox())
    k = 432 * 0.56 / max(subj.size)
    subj = subj.resize((round(subj.width * k), round(subj.height * k)), Image.LANCZOS)
    fg = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
    fg.paste(subj, ((432 - subj.width) // 2, (432 - subj.height) // 2), subj)
    fg.save(RES / "ic_launcher_fg.webp", "WEBP", quality=92)
    mono = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
    mono.paste(Image.new("RGBA", subj.size, (255, 255, 255, 255)), ((432 - subj.width) // 2, (432 - subj.height) // 2), subj.split()[3])
    mono.save(RES / "ic_launcher_mono.webp", "WEBP", quality=92)
    full = Image.new("RGBA", (432, 432), ICON_BG + (255,))
    full.alpha_composite(fg)
    big = full.crop((54, 54, 378, 378)).resize((512, 512), Image.LANCZOS)
    m = Image.new("L", (512, 512), 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, 511, 511), 112, fill=255)
    logo = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    logo.paste(big, (0, 0), m)
    (ROOT / "docs").mkdir(exist_ok=True)
    logo.save(ROOT / "docs/logo.png")
    big.convert("RGB").save(ROOT / "docs/icon-512.png")
    print("icon_bg #%02X%02X%02X" % ICON_BG)


if __name__ == "__main__":
    main()
