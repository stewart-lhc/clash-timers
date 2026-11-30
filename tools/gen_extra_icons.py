#!/usr/bin/env python3
"""
Generate 64x64 square transparent-padded WebP icons for:
1) All 49 Builder Base items from clash-of-clans-data/data/builder
2) Missing helper/magic-item artwork (prospector, alchemist, study_soup, clock_tower)
3) Home Wall (1000010) so synced villages don't flag Walls as missing an icon

Replicates the exact crop/pad/resize pipeline of tools/gen_icons.cjs using Pillow.
"""
import json
import os
import sys
from PIL import Image, ImageDraw

SIZE = 64
ALPHA_THRESHOLD = 8


def last_level_image(levels):
    for lv in reversed(levels or []):
        img = lv.get("images") if isinstance(lv, dict) else None
        if isinstance(img, dict) and img.get("normal"):
            return img["normal"]
    return None


def make_icon(src_path: str, out_path: str):
    im = Image.open(src_path).convert("RGBA")
    alpha = im.getchannel("A")
    # Threshold alpha > 8 to trim faint edge halos cleanly
    mask = alpha.point(lambda a: 255 if a > ALPHA_THRESHOLD else 0)
    bbox = mask.getbbox()
    if not bbox:
        raise ValueError(f"Image is fully transparent: {src_path}")
    cropped = im.crop(bbox)
    cw, ch = cropped.size
    side = max(cw, ch)
    square = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    square.paste(cropped, ((side - cw) // 2, (side - ch) // 2), cropped)
    resized = square.resize((SIZE, SIZE), Image.Resampling.LANCZOS)
    resized.save(out_path, "WEBP", quality=90, method=6)
    return im.size, cropped.size, os.path.getsize(out_path)


def main():
    if len(sys.argv) < 2:
        print("Usage: python tools/gen_extra_icons.py <path-to-coc-data/package> [sheet_out.png]")
        sys.exit(1)

    pkg_dir = os.path.abspath(sys.argv[1])
    sheet_out = sys.argv[2] if len(sys.argv) >= 3 else None
    root_dir = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
    out_dir = os.path.join(root_dir, "app", "src", "main", "assets", "icons")
    os.makedirs(out_dir, exist_ok=True)

    targets = {}

    # 1. All Builder Base entries
    builder_data_dir = os.path.join(pkg_dir, "data", "builder")
    for dp, _, fns in os.walk(builder_data_dir):
        for fn in sorted(fns):
            if not fn.endswith(".json"):
                continue
            raw = json.load(open(os.path.join(dp, fn), encoding="utf-8"))
            for o in (raw if isinstance(raw, list) else [raw]):
                if not isinstance(o, dict) or not isinstance(o.get("dataId"), int):
                    continue
                imgs = o.get("images")
                rel = None
                if isinstance(imgs, dict) and imgs.get("icon"):
                    rel = imgs["icon"]
                elif isinstance(imgs, list) and imgs:
                    best = sorted(
                        [x for x in imgs if isinstance(x, dict) and x.get("normal")],
                        key=lambda x: x.get("toEffectiveLevel") or x.get("fromEffectiveLevel") or 0,
                        reverse=True,
                    )
                    if best:
                        rel = best[0]["normal"]
                else:
                    rel = last_level_image(o.get("levels")) or (imgs.get("normal") if isinstance(imgs, dict) else None)
                if rel:
                    targets[str(o["dataId"])] = (o.get("name", str(o["dataId"])), rel)

    # 2. Helper & magic-item artwork + Home Wall 1000010
    extra = {
        "prospector": ("Prospector", "images/home/other/helpers/prospector/normal.png"),
        "alchemist": ("Alchemist", "images/home/other/helpers/alchemist/normal.png"),
        "study_soup": ("Study Soup", "images/magic-items/snacks/study-soup.png"),
        "clock_tower": ("Clock Tower Potion", "images/magic-items/potions/clock-tower-potion.png"),
        "1000010": ("Wall (Home)", "images/home/defenses/wall/normal/level-19.png"),
    }
    targets.update(extra)

    made = []
    for base, (label, rel) in sorted(targets.items(), key=lambda kv: (not kv[0].isdigit(), kv[0])):
        src = os.path.join(pkg_dir, rel)
        if not os.path.exists(src):
            raise FileNotFoundError(f"Missing source for {base} ({label}): {src}")
        dst = os.path.join(out_dir, f"{base}.webp")
        src_sz, crop_sz, byte_sz = make_icon(src, dst)
        made.append((base, label, byte_sz))

    print(f"Generated {len(made)} icons in {out_dir} (total assets/icons: {len(os.listdir(out_dir))})")

    if sheet_out:
        samples = [
            ("1000001", "Home TH (ref)"),
            ("1000008", "Home Cannon (ref)"),
            ("28000000", "Home BK (ref)"),
        ] + [(b, lbl) for b, lbl, _ in made]
        cols = 8
        cell_w, cell_h = 112, 100
        rows = (len(samples) + cols - 1) // cols
        canvas = Image.new("RGBA", (cols * cell_w, rows * cell_h), (42, 29, 19, 255))
        draw = ImageDraw.Draw(canvas)
        for idx, (base, lbl) in enumerate(samples):
            c = idx % cols
            r = idx // cols
            x0, y0 = c * cell_w, r * cell_h
            # Wooden slot backing
            draw.rounded_rectangle([x0 + 8, y0 + 6, x0 + cell_w - 8, y0 + 76], radius=10, fill=(90, 63, 43, 255), outline=(142, 106, 68, 255))
            ic_path = os.path.join(out_dir, f"{base}.webp")
            if os.path.exists(ic_path):
                ic = Image.open(ic_path).convert("RGBA")
                canvas.paste(ic, (x0 + (cell_w - SIZE) // 2, y0 + 9), ic)
            draw.text((x0 + 8, y0 + 80), f"{base[:9]}", fill=(255, 210, 74, 255))
        canvas.save(sheet_out, "PNG")
        print(f"Wrote verification grid: {sheet_out}")


if __name__ == "__main__":
    main()
