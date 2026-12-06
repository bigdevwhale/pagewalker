"""Checks the built-in routes the way the app will read them, before any Gradle run.

    python tools/check_routes.py            # all routes
    python tools/check_routes.py hansel oz  # only these

Checks: JSON parses; id matches its folder; kind/basis known; stages start at km 0 and grow; every stage has
ru+en titles; texts under 4000 chars; map points in 0..1; every stage has a pt inside the points and pts grow;
the last stage sits on the last point; images named img/NN.webp in order. Missing image files are only a warning
(the art comes later). Russian copy uses «–», never «—».
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ROUTES = ROOT / "app" / "src" / "main" / "assets" / "routes"
KINDS = {"novel", "guide", "chronicle", "legend", "game", "film", "series"}
BASES = {"real", "text", "author"}


def txt_ok(t, both=True):
    if isinstance(t, str):
        return bool(t.strip())
    if isinstance(t, dict):
        return bool(t.get("ru", "").strip()) and (bool(t.get("en", "").strip()) if both else True)
    return False


def check(rid):
    errs, warns = [], []
    p = ROUTES / rid / "route.json"
    try:
        d = json.loads(p.read_text(encoding="utf-8"))
    except Exception as e:
        return [f"cannot read: {e}"], []
    if d.get("id") != rid:
        errs.append("id differs from the folder name")
    if not re.fullmatch(r"\d{4}-\d\d-\d\d", str(d.get("added", ""))):
        errs.append("added: the day the route came out, YYYY-MM-DD")
    if d.get("kind") not in KINDS:
        errs.append(f"kind {d.get('kind')!r}")
    if d.get("distance", {}).get("basis") not in BASES:
        errs.append("distance.basis")
    for k in ("title", "author", "about"):
        if not txt_ok(d.get(k)):
            errs.append(f"{k} needs ru and en")
    st = d.get("stages") or []
    if len(st) < 2:
        errs.append("fewer than two stages")
    pts = (d.get("map") or {}).get("points") or []
    if not pts:
        errs.append("no map.points")
    for x, y in pts:
        if not (0 <= x <= 1 and 0 <= y <= 1):
            errs.append(f"point out of 0..1: {x},{y}")
    last_km, last_pt = -1, -1
    for i, s in enumerate(st):
        km = s.get("km")
        if i == 0 and km != 0:
            errs.append("first stage km must be 0")
        if km is None or km <= last_km:
            errs.append(f"stage {i}: km must grow")
        last_km = km if km is not None else last_km
        if not txt_ok(s.get("title")):
            errs.append(f"stage {i}: title needs ru and en")
        for k in ("text", "note"):
            t = s.get(k)
            if t is None:
                continue
            for lang in ("ru", "en"):
                v = t.get(lang, "") if isinstance(t, dict) else t
                if len(v) > 4000:
                    errs.append(f"stage {i}: {k}.{lang} too long")
        pt = s.get("pt")
        if not isinstance(pt, int) or not (0 <= pt < len(pts)) or pt <= last_pt:
            errs.append(f"stage {i}: pt {pt!r} must be a growing index into map.points")
        last_pt = pt if isinstance(pt, int) else last_pt
        img = s.get("image")
        if not re.fullmatch(r"img/\d\d\.webp", img or ""):
            errs.append(f"stage {i}: image must be img/NN.webp (new routes: img/{i + 1:02d}.webp)")
        elif not (ROUTES / rid / img).exists():
            warns.append(f"stage {i}: {img} not drawn yet")
    if st and pts and st[0].get("pt") != 0:
        errs.append("first stage must be on point 0")
    if st and pts and st[-1].get("pt") != len(pts) - 1:
        errs.append("last stage must be on the last point")
    text = p.read_text(encoding="utf-8")
    ru = " ".join(re.findall(r'"ru":\s*"((?:[^"\\]|\\.)*)"', text))
    if "—" in ru:
        errs.append("Russian text uses «—»; use «–»")
    for f in ("cover.webp", "map.webp"):
        if not (ROUTES / rid / f).exists():
            warns.append(f"{f} not drawn yet")
    return errs, warns


if __name__ == "__main__":
    ids = sys.argv[1:] or sorted(p.name for p in ROUTES.iterdir() if (p / "route.json").exists())
    bad = 0
    for rid in ids:
        errs, warns = check(rid)
        print(f"{rid}: {'OK' if not errs else 'ERRORS'}" + (f" ({len(warns)} art warnings)" if warns else ""))
        for e in errs:
            print("   x", e)
        bad += bool(errs)
    sys.exit(1 if bad else 0)
