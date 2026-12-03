"""Generates the art for «Книгоходцы» (Pagewalker) with the Codex CLI image tool.

Codex saves images into ~/.codex/generated_images/<session>/; the newest image of the session named
in the run's output is copied to art/sheets/<id>.png. Sheets that already exist are skipped.

    python tools/gen_art.py                  # everything missing
    python tools/gen_art.py cover_redcap     # only these

The look: an illustration from an old 19th-century book – fine etched line work with a light transparent
watercolour tint, muted vintage palette, warm paper, one subject, lots of calm empty paper. No text ever.
"""
import re
import shutil
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "art" / "sheets"
GEN = Path.home() / ".codex" / "generated_images"

STYLE = (
    "Style: an atmospheric painted illustration from a golden-age storybook, gouache and oil on paper: soft painterly "
    "edges, visible brush texture, deep atmospheric perspective, mist and haze between near and far, one strong source "
    "of light (low sun, lamplight, moonlight) with long soft shadows and glowing air. Muted, natural, slightly desaturated "
    "palette: dusky blues, moss greens, warm umber, faded gold, smoky rose; no saturated or candy colours, not glossy, "
    "not digital-looking, not anime, not 3D. Feels quiet and immersive, as if you are standing inside the picture. "
    "Original composition, not a copy of any existing illustration. Every person has exactly two arms and two hands. "
    "Absolutely NO text, NO letters, NO numbers, NO labels, NO captions, NO signatures anywhere."
)
HEAD = "Use your image generation tool to create ONE image. Do nothing else (no file copying).\n\n"


def stage(what):
    return (HEAD + "Image (tall portrait 9:16, a full phone screen): " + what + "\n" + STYLE
            + " The picture fills the whole image edge to edge. Composition for a phone screen: the scene and its subject "
              "sit in the upper two thirds; the bottom third is calm, darker ground (road, grass, water, floor) with no "
              "important details, because text will lie over it.")


def cover(what):
    return (HEAD + "Image (portrait 2:3): the cover painting for a book: " + what + "\n" + STYLE
            + " The picture fills the whole image edge to edge; keep the top quarter calm (sky or plain background), "
              "the title will be printed over it later.")


def endpaper(what):
    return (HEAD + "Image (tall portrait 9:16): a painted bird's-eye storybook map of a land, as if seen from a hill high above in "
            "soft evening light: real painted landscape seen from above at an angle (not a flat diagram), small painted villages, "
            "woods, rivers, hills with long shadows and haze in the distance. " + what + "\n"
            "Painted in gouache and oil like a golden-age storybook illustration, soft painterly edges, atmospheric haze, muted natural "
            "palette (dusky blue, moss green, umber, faded gold). IMPORTANT: NO roads, NO paths, NO tracks, NO dotted lines, NO route, "
            "NO compass, NO cartouche, NO frame, NO text, NO labels, NO letters, NO numbers. Keep open quiet ground (fields, moor, meadow) "
            "between the places so a path can be drawn over it later. The picture fills the image edge to edge.")


GIRL = ("a small girl of about seven in a little round red velvet cap, a plain grey-blue dress and a white apron, "
        "carrying a small wicker basket with a cake and a bottle")
WOLF = "a big grey wolf, sly and lanky, more comic than scary, no blood"
DAVID = "a thin boy of about ten with tousled brown hair, no hat, dusty and tired"
WALKER = "a single tiny walker with a backpack and a stick, very small in the landscape"

REDCAP = {
    "0": f"a cottage doorway in a small village in the early morning; a mother in a white cap hands {GIRL}; hollyhocks, a wooden fence, a path leading away towards a distant wood.",
    "1": f"the edge of a beech wood in the morning; {GIRL} meets {WOLF} who bows politely to her on the path; sunbeams between trunks.",
    "2": f"a forest glade full of wild flowers and butterflies; {GIRL} picks flowers, the {WOLF} stands a little behind her pointing at the flowers with a paw; birds in the branches.",
    "3": f"deep in an old forest, tall trunks and ferns; {GIRL} wanders away from the path, carrying a big bunch of flowers, looking at another flower further on.",
    "4": "a small half-timbered cottage under three huge old oak trees with a hazel hedge around it; the door stands half open; quiet, a little uneasy morning light. No people.",
    "5": f"inside a cosy cottage room: an old grandmother in a nightcap sits up in bed eating cake, {GIRL} sits beside her holding her hand, a kind huntsman in green with a hat stands at the door smiling. Warm and happy, no wolf.",
}

DOVER = {
    "0": f"a London street at dusk in the 1820s, the Old Kent Road: {DAVID} in a short jacket sits exhausted on a doorstep of a terrace, a small pond with a stone statue blowing a shell in front of the houses.",
    "1": f"a dim second-hand clothes shop at night lit by two candles, coats and trousers hanging from the low ceiling; a man in shirt-sleeves holds up a small waistcoat to the light, {DAVID} waits at the counter.",
    "2": f"night on Blackheath: a haystack in the corner by the back wall of an old boarding school, dark windows; {DAVID} lies curled by the haystack looking up at the stars.",
    "3": f"a Sunday morning on the long dusty Dover Road, a village church with people going in, a beadle under a yew tree; {DAVID} plods by in the dust.",
    "4": f"evening over the old stone bridge at Rochester with the castle keep and cathedral beyond; {DAVID} walks over the bridge eating a piece of bread, footsore.",
    "5": f"night at Chatham: a grassy old battery above a lane, a cannon, a sentry walking with a musket in the moonlight; {DAVID} sleeps beside the cannon; mastless old ships in a muddy river below.",
    "6": f"a cluttered junk shop in Chatham, a wild old man with a grey beard in a dirty flannel waistcoat behind the counter, {DAVID} in his shirt sleeves holds out his small jacket to sell.",
    "7": f"Kent hop gardens and apple orchards in late summer, long rows of hop poles with twining leaves, ripe red apples; {DAVID} in shirt sleeves walks along a lane, limping.",
    "8": "the sunny street of old Canterbury dozing in hot light, old timbered houses and a stone gateway, the grey cathedral towers with rooks circling. No people in the foreground.",
    "9": f"the bare wide chalk downs above Dover, the sea and white cliffs beyond, a small harbour town below; {DAVID}, ragged and sunburnt, barefoot, stands on the hill looking at the sea.",
}

WHW = {
    "0": f"a quiet small Scottish town street at dawn with a stone granite obelisk at its end, a little river and woods beyond; {WALKER} sets off.",
    "1": "rolling green farmland of Scotland with drystone walls, sheep, a small village with whitewashed houses and a church spire, a gentle morning.",
    "2": f"the ridge of a bare rounded hill above a great loch dotted with wooded islands, wide view, wind in the grass; {WALKER} on the ridge.",
    "3": "the wooded eastern shore of Loch Lomond, old oaks down to the water, a little white inn and a jetty, a big mountain above with cloud on its top. Soft grey rain, overcast sky, no sun visible, wet leaves glistening.",
    "4": "a waterfall tumbling down between rocks and birches into Loch Lomond, an old white inn by a small pier, wet ferns, mist.",
    "5": "a long old drovers' inn of rough stone in a green glen, a river beside it, Highland cattle with long horns grazing nearby. Cool early morning, pale blue mist lying in the glen, no sun visible.",
    "6": f"a wide open glen with a small village of a few houses and a railway viaduct, mountains rising on both sides; {WALKER} on the old military road.",
    "7": "a lonely stone bridge over a rocky river at the foot of big bare mountains, a small hotel and a railway station, grey-blue sky. Low heavy clouds on the mountain tops, cold grey-blue daylight, no sun visible.",
    "8": f"the vast empty Rannoch Moor: bog, heather, countless small lochans reflecting the sky, scattered boulders, mountains far away; {WALKER}. Night under a big moon and stars, silver light on the lochans, no sun.",
    "9": "the dark steep mountains of Glen Coe with a zigzag stony pass climbing up, a white old inn at the foot, a red deer stag looking on.",
    "11": "Kinlochleven: a small village of grey houses at the head of a long narrow sea loch, deep in a steep wooded glen between high mountains, a white waterfall above, evening mist on the water.",
    "10": "a small town at the head of a long sea loch below the huge rounded bulk of Ben Nevis with snow patches near its top, evening light, a sense of arrival.",
}

JOBS = {}
for k, v in REDCAP.items():
    JOBS[f"st_redcap_{k}"] = stage(v)
for k, v in DOVER.items():
    JOBS[f"st_dover_{k}"] = stage(v)
for k, v in WHW.items():
    JOBS[f"st_whw_{k}"] = stage(v)

JOBS.update({
    "cover_redcap": cover(f"{GIRL} walking along a forest path among tall beech trunks and wild flowers, seen from behind and the side, the {WOLF} peeping from behind a tree in the distance."),
    "cover_dover": cover(f"{DAVID}, in shirt sleeves, walking away along a long white country road over the green Kent hills towards a distant sea, a small bundle in his hand."),
    "cover_whw": cover(f"a Scottish Highland glen with a long loch, heather and mountains, {WALKER} on a path in the middle distance, a thistle in the foreground."),
    "map_redcap": endpaper("A tiny storybook land. At the very bottom: a small village of five thatched cottages with gardens and a well. "
                           "Above it: fields and a meadow. In the middle: the edge of a big beech forest that fills the upper two thirds, "
                           "with a few sunny glades full of flowers, a brook, ferns. At the very top: a small cottage under three huge oaks with a hazel hedge."),
    "map_dover": endpaper("South-east England from London to Dover, drawn diagonally: at the BOTTOM-LEFT corner a cluster of old London roofs, "
                          "church spires and St Paul's dome by the river Thames which runs off to the left edge; above London a wide heath. "
                          "In the middle of the map the river Medway with an old bridge, a castle keep and a cathedral (Rochester) and a fortified dockyard town with old ships (Chatham). "
                          "Then towards the upper right: orchards and hop gardens with rows of poles, small villages, then a cathedral city with big towers (Canterbury). "
                          "At the TOP-RIGHT corner: white chalk cliffs, the sea with a sailing ship and a small harbour town with a castle on the hill (Dover). "
                          "The Thames estuary and the sea fill the top-left area."),
    "map_whw": endpaper("The Scottish Highlands from south (bottom) to north (top). At the very bottom: gentle green hills and a small town. "
                        "Above it, slightly to the left of centre: the long narrow Loch Lomond running from the lower part up to the middle of the map, "
                        "wide with wooded islands at its south end, narrow at its north end; a rounded hill just east of its south end; mountains along its east shore. "
                        "North of the loch: a glen with a river and a small village. In the upper middle: the wide flat Rannoch Moor with many small lochans; "
                        "to the left of the moor: the dark steep mountains of Glen Coe. Upper left: a long sea loch reaching inland. "
                        "At the very top: the huge rounded mountain Ben Nevis and a small town on a sea loch at its foot."),
    "_paper": HEAD + "Image (portrait 9:16): a single sheet of old warm off-white book paper, faint fibres, very faint foxing spots near the edges, "
             "completely empty and even, no text, no marks, no fold, no frame. Seen flat from above, evenly lit.",
})
OBJ = (HEAD + "Image (square 1:1): {} Painted in gouache and oil like a golden-age storybook illustration, soft painterly "
       "light from the upper left, warm and atmospheric, muted natural colours, clear simple silhouette readable at a tiny size, "
       "seen slightly from above. ONE object only, centred, filling about 70% of the square. The background is ONE perfectly flat "
       "solid pure magenta colour (#FF00FF) edge to edge: no shadow on the background, no floor, no gradient, no frame. "
       "No text, no letters, no numbers.")
JOBS.update({
    "obj_tab_path": OBJ.format("an old pair of worn brown leather walking boots, laces loose, dusty from the road."),
    "obj_tab_shelf": OBJ.format("a small stack of three old cloth-bound books in faded blue, green and red, with a silk ribbon bookmark hanging out."),
    "obj_tab_ticket": OBJ.format("an old cream library reader's card with a round faded red ink stamp on it, slightly bent, seen at an angle."),
    "obj_lamp_on": OBJ.format("a small old brass hand lantern with a glass window and a warm burning candle inside, glowing golden."),
    "obj_lamp_off": OBJ.format("a small old brass hand lantern with a glass window, unlit, cold and dark, a little dusty."),
})

ICON = (HEAD + "Image (square, 1:1): a launcher app icon: {}. Old book engraving style with a light watercolour tint, "
        "bold clear shapes and dark ink outlines readable at a tiny size, one subject only, no small details, no text, no letters. "
        "The background is ONE flat solid colour filling the whole square edge to edge (no frame, no border, no vignette, no rounded corners). "
        "The subject is centred and fits inside the central 60% of the square, with generous empty background around it.")
JOBS.update({
    "icon_a": ICON.format("an open old book seen from the front; from its pages a winding country path runs up into small green hills, "
                          "with one tiny walker with a stick on the path; on a flat deep indigo-blue background"),
    "icon_b": ICON.format("an old leather walking boot standing on top of a closed old cloth-bound book with a red ribbon bookmark hanging out; "
                          "on a flat warm ochre background"),
})


# routes written as art/prompts/<id>.json: {"hero", "cover", "map", "stages": {"0": ...}}
import json
for _pf in sorted((ROOT / "art" / "prompts").glob("*.json")):
    _d = json.loads(_pf.read_text(encoding="utf-8"))
    for _k, _v in _d["stages"].items():
        JOBS[f"st_{_pf.stem}_{_k}"] = stage(_v)
    JOBS[f"cover_{_pf.stem}"] = cover(_d["cover"])
    JOBS[f"map_{_pf.stem}"] = endpaper(_d["map"])


def image_of(output):
    m = re.search(r"session id:\s*([0-9a-f-]+)", output)
    if not m:
        return None
    pngs = sorted((GEN / m.group(1)).glob("*.png"), key=lambda p: p.stat().st_mtime)
    return pngs[-1] if pngs else None


def run(job):
    name, prompt = job
    dst = OUT / f"{name}.png"
    if dst.exists():
        return f"{name}: exists"
    r = subprocess.run([shutil.which("codex.cmd") or "codex", "exec", "--skip-git-repo-check", "--sandbox", "read-only", "-"],
                       input=prompt, text=True, encoding="utf-8", errors="replace", capture_output=True, cwd=str(ROOT))
    p = image_of((r.stdout or "") + (r.stderr or ""))
    if p is None:
        return f"{name}: FAILED\n{(r.stdout or '')[-600:]}{(r.stderr or '')[-600:]}"
    shutil.copy(p, dst)
    return f"{name}: ok"


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    # a name is a job, or a route id meaning all of its pictures
    names = []
    for a in sys.argv[1:] or list(JOBS):
        names += [a] if a in JOBS else [n for n in JOBS if re.fullmatch(rf"(st_{a}_\d+|cover_{a}|map_{a})", n)]
    with ThreadPoolExecutor(6) as ex:
        for line in ex.map(run, [(n, JOBS[n]) for n in names]):
            print(line, flush=True)
