#!/usr/bin/env python3
"""
Fetch official Town Hall 19 (TH19) sprites from Clash of Clans Wiki and bundle them
into app/src/main/assets/icons/ alongside the 11 staged Supercell Fan Kit squad icons.

Outputs:
  - th_19.webp       (aspect-preserved, max side 128 px, matching th_1..th_18.webp)
  - 1000001.webp     (64x64 square transparent-padded WebP, replacing TH18 with TH19)
  - 1000010.webp     (64x64 square transparent-padded WebP, replacing Wall Lv19 with Wall Lv20)
  - 1000105.webp     (64x64 square transparent-padded WebP, Guardian Shrine)
  - 26000153.webp    (64x64 square transparent-padded WebP, Heroic Spell)
  - 4000196..4000206.webp (copied from tools/icon_staging/squads/)
"""
from __future__ import annotations

import io
import os
import shutil
import urllib.request
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ICONS_DIR = ROOT / "app" / "src" / "main" / "assets" / "icons"
SQUADS_STAGING_DIR = ROOT / "tools" / "icon_staging" / "squads"

ALPHA_THRESHOLD = 8
USER_AGENT = "Mozilla/5.0"

URLS = {
    "town_hall_19": "https://static.wikia.nocookie.net/clashofclans/images/7/77/Town_Hall19.png/revision/latest?cb=20261113134226",
    "wall_20": "https://static.wikia.nocookie.net/clashofclans/images/6/6d/Wall20.png/revision/latest?cb=20261115165822",
    "guardian_shrine": "https://static.wikia.nocookie.net/clashofclans/images/4/4d/Guardian_Shrine.png/revision/latest?cb=20261115165801",
    "heroic_spell": "https://static.wikia.nocookie.net/clashofclans/images/9/90/Heroic_Spell_info.png/revision/latest?cb=20261114135101",
}

SQUAD_COPIES = {
    "squad_giant_wizard.webp": "4000196.webp",
    "squad_wall_breaker.webp": "4000197.webp",
    "squad_minion.webp": "4000198.webp",
    "squad_balloon.webp": "4000199.webp",
    "squad_golem_witch.webp": "4000200.webp",
    "squad_hog_rider.webp": "4000201.webp",
    "squad_miner.webp": "4000202.webp",
    "squad_healer.webp": "4000203.webp",
    "squad_pekka_etitan.webp": "4000204.webp",
    "squad_dragon.webp": "4000205.webp",
    "squad_baby_dragon.webp": "4000206.webp",
}


def download_bytes(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=30) as resp:
        return resp.read()


def crop_alpha(im: Image.Image) -> Image.Image:
    rgba = im.convert("RGBA")
    alpha = rgba.getchannel("A")
    mask = alpha.point(lambda a: 255 if a > ALPHA_THRESHOLD else 0)
    bbox = mask.getbbox()
    if not bbox:
        raise ValueError("Image is fully transparent after alpha thresholding")
    return rgba.crop(bbox)


def save_aspect_max(im: Image.Image, out_path: Path, max_side: int = 128) -> tuple[tuple[int, int], int]:
    cropped = crop_alpha(im)
    cw, ch = cropped.size
    scale = max_side / max(cw, ch)
    nw = max(1, round(cw * scale))
    nh = max(1, round(ch * scale))
    resized = cropped.resize((nw, nh), Image.Resampling.LANCZOS)
    resized.save(out_path, "WEBP", quality=90, method=6)
    return resized.size, os.path.getsize(out_path)


def save_square_icon(im: Image.Image, out_path: Path, size: int = 64) -> tuple[tuple[int, int], int]:
    cropped = crop_alpha(im)
    cw, ch = cropped.size
    side = max(cw, ch)
    square = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    square.paste(cropped, ((side - cw) // 2, (side - ch) // 2), cropped)
    resized = square.resize((size, size), Image.Resampling.LANCZOS)
    resized.save(out_path, "WEBP", quality=90, method=6)
    return resized.size, os.path.getsize(out_path)


def main() -> None:
    ICONS_DIR.mkdir(parents=True, exist_ok=True)

    downloaded: dict[str, Image.Image] = {}
    for key, url in URLS.items():
        raw = download_bytes(url)
        im = Image.open(io.BytesIO(raw)).convert("RGBA")
        downloaded[key] = im
        print(f"Downloaded {key}: {im.size} {im.mode} ({len(raw)} bytes)")

    sz, b = save_aspect_max(downloaded["town_hall_19"], ICONS_DIR / "th_19.webp", max_side=128)
    print(f"Wrote th_19.webp: {sz} ({b} bytes)")

    for fname, key in [
        ("1000001.webp", "town_hall_19"),
        ("1000010.webp", "wall_20"),
        ("1000105.webp", "guardian_shrine"),
        ("26000153.webp", "heroic_spell"),
    ]:
        sz, b = save_square_icon(downloaded[key], ICONS_DIR / fname, size=64)
        print(f"Wrote {fname}: {sz} ({b} bytes)")

    for src_name, dst_name in SQUAD_COPIES.items():
        src = SQUADS_STAGING_DIR / src_name
        dst = ICONS_DIR / dst_name
        if not src.is_file():
            raise FileNotFoundError(f"Missing staged squad icon: {src}")
        shutil.copy2(src, dst)
        with Image.open(dst) as im:
            print(f"Copied {src_name} -> {dst_name}: {im.size} {im.mode} ({os.path.getsize(dst)} bytes)")

    print(f"Done. Total files in {ICONS_DIR}: {len(list(ICONS_DIR.iterdir()))}")


if __name__ == "__main__":
    main()
