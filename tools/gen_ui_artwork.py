#!/usr/bin/env python3
"""
Extract 20 official Clash of Clans UI/magic-item/ore/resource/event icons directly
from clash-of-clans-data@0.19.1 into app/src/main/assets/icons/ as 64x64 transparent WebPs.
"""
import io
import os
import tarfile
import urllib.request
from PIL import Image

TARBALL_URL = "https://registry.npmjs.org/clash-of-clans-data/-/clash-of-clans-data-0.19.1.tgz"
SIZE = 64
ALPHA_THRESHOLD = 8

TARGETS = {
    "book_building": "package/images/magic-items/books/book-of-building.png",
    "book_fighting": "package/images/magic-items/books/book-of-fighting.png",
    "book_spells": "package/images/magic-items/books/book-of-spells.png",
    "book_heroes": "package/images/magic-items/books/book-of-heroes.png",
    "book_everything": "package/images/magic-items/books/book-of-everything.png",
    "ore_shiny": "package/images/other/ore/shiny-ore.png",
    "ore_glowy": "package/images/other/ore/glowy-ore.png",
    "ore_starry": "package/images/other/ore/starry-ore.png",
    "res_gold": "package/images/other/gold.png",
    "res_elixir": "package/images/other/elixir.png",
    "res_dark_elixir": "package/images/other/dark-elixir.png",
    "res_gem": "package/images/other/gem.png",
    "ui_gold_pass": "package/images/season-pass/other/season-challenges-gold.png",
    "ui_clan_games": "package/images/other/clan-games.png",
    "ui_capital_hall": "package/images/clan-capital/halls/capital-hall/normal/level-10.png",
    "ui_super_potion": "package/images/magic-items/potions/super-potion.png",
    "ui_trader": "package/images/other/treasure-chest-common.png",
    "ui_helper_hut": "package/images/home/other/helper-hut/normal/level-1.png",
    "ui_wall_ring": "package/images/magic-items/utilities/wall-ring.png",
    "ui_star_bonus": "package/images/season-pass/challenges/star-bonus.png",
}


def make_webp(im_bytes: bytes, out_path: str) -> int:
    im = Image.open(io.BytesIO(im_bytes)).convert("RGBA")
    alpha = im.getchannel("A")
    mask = alpha.point(lambda a: 255 if a > ALPHA_THRESHOLD else 0)
    bbox = mask.getbbox()
    if not bbox:
        raise ValueError(f"Fully transparent image for {out_path}")
    cropped = im.crop(bbox)
    cw, ch = cropped.size
    side = max(cw, ch)
    square = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    square.paste(cropped, ((side - cw) // 2, (side - ch) // 2), cropped)
    resized = square.resize((SIZE, SIZE), Image.Resampling.LANCZOS)
    resized.save(out_path, "WEBP", quality=90, method=6)
    return os.path.getsize(out_path)


def main():
    root = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
    out_dir = os.path.join(root, "app", "src", "main", "assets", "icons")
    os.makedirs(out_dir, exist_ok=True)

    print(f"Downloading {TARBALL_URL} ...")
    data = urllib.request.urlopen(TARBALL_URL, timeout=30).read()
    tf = tarfile.open(fileobj=io.BytesIO(data), mode="r:gz")
    members = {m.name: m for m in tf.getmembers()}

    for name, src_path in TARGETS.items():
        member = members.get(src_path)
        if member is None:
            raise FileNotFoundError(f"Missing in tarball: {src_path}")
        raw_bytes = tf.extractfile(member).read()
        dst = os.path.join(out_dir, f"{name}.webp")
        byte_sz = make_webp(raw_bytes, dst)
        print(f"  {name}.webp <- {src_path} ({byte_sz} B)")

    print(f"Done: generated {len(TARGETS)} icons cleanly.")


if __name__ == "__main__":
    main()
