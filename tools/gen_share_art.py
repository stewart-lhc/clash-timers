#!/usr/bin/env python3
"""
Post-process Nano Banana hero art + official Clash of Clans sprites into
optimized app/src/main/assets/share_art/*.webp assets and generate a QA sheet.
"""
import collections
import math
import os
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance, ImageFilter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
ART_DIR = os.path.join(ROOT, "app", "src", "main", "assets", "share_art")
ICONS_DIR = os.path.join(ROOT, "app", "src", "main", "assets", "icons")

BRAIN_DIR = r"C:\Users\mi\.gemini\antigravity\brain\eb53f883-4fbf-408a-908a-9f95a811df25"
RAW_LEGEND = os.path.join(BRAIN_DIR, "raw_bg_legend_arena_1796823232919.jpg")
RAW_VILLAGE = os.path.join(BRAIN_DIR, "raw_bg_village_chief_1796823242147.jpg")
RAW_CORNER = os.path.join(BRAIN_DIR, "raw_frame_corner_gold_1796823249387.jpg")
QA_SHEET = os.path.join(BRAIN_DIR, "scratch", "share_art_qa_sheet.png")


def crop_to_aspect_and_resize(im: Image.Image, target_w: int, target_h: int, y_bias: float = 0.45, x_bias: float = 0.5) -> Image.Image:
    sw, sh = im.size
    target_ratio = target_w / target_h
    src_ratio = sw / sh
    if src_ratio > target_ratio:
        crop_h = sh
        crop_w = int(round(sh * target_ratio))
    else:
        crop_w = sw
        crop_h = int(round(sw / target_ratio))
    x0 = int(round((sw - crop_w) * x_bias))
    y0 = int(round((sh - crop_h) * y_bias))
    x0 = max(0, min(sw - crop_w, x0))
    y0 = max(0, min(sh - crop_h, y0))
    return im.crop((x0, y0, x0 + crop_w, y0 + crop_h)).resize((target_w, target_h), Image.Resampling.LANCZOS)


def apply_bottom_scrim(im: Image.Image, bottom_rgb=(25, 18, 13), start_frac=0.58, max_alpha=0.82) -> Image.Image:
    arr = np.array(im.convert("RGB"), dtype=np.float32)
    h, w, _ = arr.shape
    yy = np.linspace(0.0, 1.0, h, dtype=np.float32)[:, None, None]
    t = np.clip((yy - start_frac) / (1.0 - start_frac), 0.0, 1.0)
    t = (t ** 1.45) * max_alpha
    target = np.array(bottom_rgb, dtype=np.float32)[None, None, :]
    out = arr * (1.0 - t) + target * t
    return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), mode="RGB")


def build_bg_village_chief() -> Image.Image:
    im = Image.open(RAW_VILLAGE).convert("RGB")
    cropped = crop_to_aspect_and_resize(im, 1080, 420, y_bias=0.52, x_bias=0.50)
    cropped = ImageEnhance.Color(cropped).enhance(1.08)
    cropped = ImageEnhance.Contrast(cropped).enhance(1.06)
    return apply_bottom_scrim(cropped, bottom_rgb=(28, 21, 15), start_frac=0.55, max_alpha=0.85)


def build_bg_legend_arena() -> Image.Image:
    im = Image.open(RAW_LEGEND).convert("RGB")
    cropped = crop_to_aspect_and_resize(im, 1080, 400, y_bias=0.38, x_bias=0.50)
    cropped = ImageEnhance.Color(cropped).enhance(1.10)
    cropped = ImageEnhance.Contrast(cropped).enhance(1.08)
    return apply_bottom_scrim(cropped, bottom_rgb=(24, 14, 38), start_frac=0.55, max_alpha=0.88)


def build_bg_war_clash() -> Image.Image:
    # Combine flipped fortress silhouette from village + citadel arches for a distinct dusk battlefield
    v = Image.open(RAW_VILLAGE).convert("RGB").transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    # Zoom onto the wooden/stone fortresses at bottom-middle
    vw, vh = v.size
    v_zoom = v.crop((int(vw * 0.06), int(vh * 0.18), int(vw * 0.94), int(vh * 0.92)))
    base = crop_to_aspect_and_resize(v_zoom, 1080, 420, y_bias=0.48, x_bias=0.50)
    arr = np.array(base, dtype=np.float32) / 255.0

    # Re-grade to dramatic dark stormy war dusk (preserve luminance structure)
    lum = 0.299 * arr[:, :, 0] + 0.587 * arr[:, :, 1] + 0.114 * arr[:, :, 2]
    h, w = lum.shape
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    nx = xx / w
    ny = yy / h

    # Base storm slate/bronze tone
    storm = np.stack([
        0.16 + lum * 0.44,
        0.13 + lum * 0.34,
        0.18 + lum * 0.36,
    ], axis=-1)

    # Left horizon Allied Royal Cobalt Blue glow (#2B7BFF)
    left_glow = np.exp(-(((nx - 0.14) / 0.28) ** 2 + ((ny - 0.42) / 0.38) ** 2))[..., None]
    # Right horizon Enemy Molten Crimson-Orange glow (#FF3A24)
    right_glow = np.exp(-(((nx - 0.86) / 0.28) ** 2 + ((ny - 0.42) / 0.38) ** 2))[..., None]
    # Center fiery warm clash glow
    center_warm = np.exp(-(((nx - 0.50) / 0.22) ** 2 + ((ny - 0.36) / 0.28) ** 2))[..., None]

    # Blend atmospheric light onto sky & highlighted stonework
    sky_weight = (0.35 + 0.65 * np.clip(lum * 1.25, 0.0, 1.0))[..., None]
    out = storm.copy()
    out += left_glow * sky_weight * np.array([0.14, 0.42, 0.95], dtype=np.float32) * 0.85
    out += right_glow * sky_weight * np.array([0.98, 0.26, 0.10], dtype=np.float32) * 0.92
    out += center_warm * sky_weight * np.array([0.95, 0.55, 0.15], dtype=np.float32) * 0.35

    # Crisp dark sky gradient on upper top edge for contrast
    top_dark = np.clip(1.0 - ny * 2.2, 0.0, 1.0)[..., None] * 0.35
    out = out * (1.0 - top_dark) + np.array([0.08, 0.06, 0.09]) * top_dark

    war_img = Image.fromarray(np.clip(out * 255.0, 0, 255).astype(np.uint8), mode="RGB").convert("RGBA")

    # Add deterministic rising fiery battle embers & sparks (organic micro-sparks)
    rng = np.random.default_rng(42)
    ember_layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    draw = ImageDraw.Draw(ember_layer)
    for _ in range(110):
        ex = float(rng.uniform(35, w - 35))
        ey = float(rng.uniform(22, h * 0.76))
        rad = float(rng.uniform(0.9, 2.5))
        is_blue = ex < w * 0.28 and rng.random() < 0.45
        if is_blue:
            col_outer = (70, 165, 255, int(rng.uniform(60, 125)))
            col_core = (210, 240, 255, int(rng.uniform(140, 220)))
        else:
            col_outer = (255, int(rng.uniform(80, 145)), 24, int(rng.uniform(70, 145)))
            col_core = (255, 238, 170, int(rng.uniform(150, 235)))
        draw.ellipse([ex - rad * 2.0, ey - rad * 2.0, ex + rad * 2.0, ey + rad * 2.0], fill=col_outer)
        draw.ellipse([ex - rad * 0.7, ey - rad * 0.7, ex + rad * 0.7, ey + rad * 0.7], fill=col_core)
        if rng.random() < 0.4:
            dx = float(rng.uniform(-3.0, 3.0))
            dy = float(rng.uniform(5.0, 14.0))
            draw.line([ex, ey, ex + dx, ey + dy], fill=(255, 170, 60, 95), width=1)

    ember_soft = ember_layer.filter(ImageFilter.GaussianBlur(1.2))
    war_img = Image.alpha_composite(war_img, ember_soft)
    war_img = Image.alpha_composite(war_img, ember_layer)
    return apply_bottom_scrim(war_img.convert("RGB"), bottom_rgb=(28, 20, 15), start_frac=0.52, max_alpha=0.88)


def build_bg_cwl_championship() -> Image.Image:
    # Use upper architectural spires & stone arches from legend arena, flipped & shifted
    im = Image.open(RAW_LEGEND).convert("RGB").transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    iw, ih = im.size
    upper_crop = im.crop((int(iw * 0.08), 0, int(iw * 0.92), int(ih * 0.68)))
    base = crop_to_aspect_and_resize(upper_crop, 1080, 360, y_bias=0.35, x_bias=0.50)
    arr = np.array(base, dtype=np.float32) / 255.0

    # Shift amethyst/sky tones toward Imperial Sunlit Gold & Royal Crimson Championship Colosseum
    lum = 0.299 * arr[:, :, 0] + 0.587 * arr[:, :, 1] + 0.114 * arr[:, :, 2]
    r, g, b = arr[:, :, 0], arr[:, :, 1], arr[:, :, 2]
    h, w = lum.shape
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    nx, ny = xx / w, yy / h

    # Warm sandstone + royal gold palette
    gold_r = np.clip(0.32 + lum * 0.78 + (r - b) * 0.16, 0.0, 1.0)
    gold_g = np.clip(0.20 + lum * 0.58 + (r - b) * 0.06, 0.0, 1.0)
    gold_b = np.clip(0.10 + lum * 0.25, 0.0, 1.0)
    out = np.stack([gold_r, gold_g, gold_b], axis=-1)

    # Radiant sunbeams from top-center trophy hall glow
    sun = np.exp(-(((nx - 0.50) / 0.26) ** 2 + ((ny - 0.20) / 0.42) ** 2))[..., None]
    out += sun * np.array([0.45, 0.34, 0.12], dtype=np.float32)
    # Subtle royal crimson championship warmth on left/right edges
    edge_crimson = (np.exp(-((nx / 0.20) ** 2)) + np.exp(-(((1.0 - nx) / 0.20) ** 2)))[..., None]
    out += edge_crimson * np.array([0.28, 0.06, 0.04], dtype=np.float32) * 0.55

    cwl_img = Image.fromarray(np.clip(out * 255.0, 0, 255).astype(np.uint8), mode="RGB").convert("RGBA")

    # Floating golden celebration motes
    rng = np.random.default_rng(77)
    mote_layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    draw = ImageDraw.Draw(mote_layer)
    for _ in range(70):
        mx = float(rng.uniform(35, w - 35))
        my = float(rng.uniform(20, h * 0.72))
        mr = float(rng.uniform(1.5, 4.0))
        draw.ellipse([mx - mr * 2, my - mr * 2, mx + mr * 2, my + mr * 2], fill=(255, 210, 75, int(rng.uniform(55, 115))))
        draw.ellipse([mx - mr * 0.7, my - mr * 0.7, mx + mr * 0.7, my + mr * 0.7], fill=(255, 248, 200, int(rng.uniform(150, 225))))

    cwl_img = Image.alpha_composite(cwl_img, mote_layer.filter(ImageFilter.GaussianBlur(0.8)))
    return apply_bottom_scrim(cwl_img.convert("RGB"), bottom_rgb=(28, 20, 14), start_frac=0.52, max_alpha=0.88)


def build_bg_tactics_scroll() -> Image.Image:
    # 2x supersampled carved dark-walnut & brass Clash Master Tactician War Table
    W, H = 2160, 720
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    nx = xx / W
    ny = yy / H

    # Wood plank grain along X with subtle wave modulation
    rng = np.random.default_rng(108)
    grain_noise = rng.normal(0.0, 1.0, (H // 4, W // 16)).astype(np.float32)
    grain_img = Image.fromarray(np.clip(128 + grain_noise * 42, 0, 255).astype(np.uint8), mode="L")
    grain_img = grain_img.resize((W, H), Image.Resampling.BICUBIC)
    grain = (np.array(grain_img, dtype=np.float32) - 128.0) / 128.0

    # Periodic fine wood fibers
    wave = np.sin(ny * 46.0 + np.sin(nx * 9.0) * 1.4 + grain * 1.8) * 0.5 + 0.5
    plank_idx = np.floor(ny * 5.0)
    plank_tint = ((plank_idx % 3) - 1.0) * 0.025
    seam = np.exp(-((np.abs((ny * 5.0) - np.round(ny * 5.0)) * H / 5.0) / 2.2) ** 2)

    base_r = 0.25 + wave * 0.065 + grain * 0.025 + plank_tint - seam * 0.14
    base_g = 0.16 + wave * 0.045 + grain * 0.018 + plank_tint * 0.7 - seam * 0.10
    base_b = 0.10 + wave * 0.028 + grain * 0.012 + plank_tint * 0.4 - seam * 0.06

    # Warm candlelit amber lantern pool centered upper-left/mid
    lantern = np.exp(-(((nx - 0.48) / 0.42) ** 2 + ((ny - 0.30) / 0.52) ** 2))
    r = base_r + lantern * 0.24
    g = base_g + lantern * 0.17
    b = base_b + lantern * 0.07

    # Outer dark vignette
    dist_edge = np.sqrt(((nx - 0.5) / 0.55) ** 2 + ((ny - 0.35) / 0.65) ** 2)
    vig = np.clip(1.0 - (dist_edge ** 2.2) * 0.55, 0.25, 1.0)
    table = np.stack([r * vig, g * vig, b * vig], axis=-1)
    img = Image.fromarray(np.clip(table * 255.0, 0, 255).astype(np.uint8), mode="RGB").convert("RGBA")

    # Delicate brass compass rose & tactical arcs etched on table surface
    overlay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(overlay)
    cx, cy = W * 0.76, H * 0.42
    brass = (232, 185, 96, 36)
    brass_soft = (232, 185, 96, 20)
    for rad in (220, 175, 110, 42):
        d.ellipse([cx - rad, cy - rad, cx + rad, cy + rad], outline=brass if rad in (220, 110) else brass_soft, width=3)
    for deg in range(0, 360, 15):
        ang = math.radians(deg)
        r0 = 42 if deg % 45 == 0 else 175
        r1 = 235 if deg % 90 == 0 else 220
        d.line([cx + math.cos(ang) * r0, cy + math.sin(ang) * r0,
                cx + math.cos(ang) * r1, cy + math.sin(ang) * r1],
               fill=brass if deg % 45 == 0 else brass_soft, width=3 if deg % 45 == 0 else 2)
    # Left tactical grid corner lines
    d.arc([-180, -180, 460, 460], start=0, end=90, fill=brass_soft, width=3)
    d.arc([-120, -120, 380, 380], start=0, end=90, fill=brass_soft, width=2)

    img = Image.alpha_composite(img, overlay)
    resized = img.convert("RGB").resize((1080, 360), Image.Resampling.LANCZOS)
    return apply_bottom_scrim(resized, bottom_rgb=(25, 17, 12), start_frac=0.58, max_alpha=0.86)


def extract_frame_corner_gold() -> Image.Image:
    im = Image.open(RAW_CORNER).convert("RGB")
    rgb = np.array(im, dtype=np.int16)
    h, w, _ = rgb.shape
    r, g, b = rgb[:, :, 0], rgb[:, :, 1], rgb[:, :, 2]

    # Pure #00FF00 chroma green detector
    is_green = (g - np.maximum(r, b) > 26) & (g > 90)
    visited = np.zeros((h, w), dtype=bool)
    q = collections.deque()
    for x in range(w):
        if is_green[0, x]:
            visited[0, x] = True
            q.append((0, x))
        if is_green[h - 1, x]:
            visited[h - 1, x] = True
            q.append((h - 1, x))
    for y in range(h):
        if is_green[y, 0]:
            visited[y, 0] = True
            q.append((y, 0))
        if is_green[y, w - 1]:
            visited[y, w - 1] = True
            q.append((y, w - 1))

    while q:
        cy, cx = q.popleft()
        for ny, nx in ((cy - 1, cx), (cy + 1, cx), (cy, cx - 1), (cy, cx + 1)):
            if 0 <= ny < h and 0 <= nx < w and not visited[ny, nx] and is_green[ny, nx]:
                visited[ny, nx] = True
                q.append((ny, nx))

    alpha = np.where(visited, 0, 255).astype(np.uint8)
    alpha_img = Image.fromarray(alpha, mode="L").filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(0.85))
    a_arr = np.array(alpha_img, dtype=np.float32) / 255.0

    # Decontaminate any residual green fringe on edges
    out_rgb = np.array(im, dtype=np.float32)
    fringe = (a_arr > 0.01) & (a_arr < 0.98)
    max_rb = np.maximum(out_rgb[:, :, 0], out_rgb[:, :, 2])
    spill = fringe & (out_rgb[:, :, 1] > max_rb)
    out_rgb[:, :, 1] = np.where(spill, max_rb * 0.92, out_rgb[:, :, 1])

    rgba = np.dstack([np.clip(out_rgb, 0, 255).astype(np.uint8), np.array(alpha_img, dtype=np.uint8)])
    extracted = Image.fromarray(rgba, mode="RGBA")

    # Tight bounding box crop anchored symmetrically
    bbox = extracted.getchannel("A").point(lambda v: 255 if v > 10 else 0).getbbox()
    cropped = extracted.crop(bbox)
    cw, ch = cropped.size
    side = max(cw, ch)
    square = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    square.paste(cropped, (0, 0), cropped)
    return square.resize((128, 128), Image.Resampling.LANCZOS)


def recolor_official_war_star(gold: bool) -> Image.Image:
    src = Image.open(os.path.join(ICONS_DIR, "ui_war_star.webp")).convert("RGBA")
    arr = np.array(src, dtype=np.float32) / 255.0
    r, g, b, a = arr[:, :, 0], arr[:, :, 1], arr[:, :, 2], arr[:, :, 3]
    lum = 0.299 * r + 0.587 * g + 0.114 * b

    # Keep dark outline pixels untouched/warm-darkened; map interior silver facets via piecewise LUT
    is_outline = lum < 0.22
    t = np.clip((lum - 0.22) / 0.78, 0.0, 1.0)

    if gold:
        # Deep bronze (#8F4500) -> vibrant COC Gold (#FFC118) -> butter specular (#FFF7B2)
        c0 = np.array([0.56, 0.27, 0.00], dtype=np.float32)
        c1 = np.array([1.00, 0.75, 0.09], dtype=np.float32)
        c2 = np.array([1.00, 0.97, 0.70], dtype=np.float32)
        outline_col = np.array([0.18, 0.08, 0.02], dtype=np.float32)
    else:
        # Carved dark recessed iron/stone (#241E1A) -> mid stone (#4D433B) -> bevel rim (#786B5E)
        c0 = np.array([0.14, 0.11, 0.10], dtype=np.float32)
        c1 = np.array([0.30, 0.26, 0.23], dtype=np.float32)
        c2 = np.array([0.48, 0.43, 0.38], dtype=np.float32)
        outline_col = np.array([0.08, 0.06, 0.05], dtype=np.float32)

    low_t = np.clip(t / 0.58, 0.0, 1.0)[..., None]
    high_t = np.clip((t - 0.58) / 0.42, 0.0, 1.0)[..., None]
    interior = c0 * (1.0 - low_t) + c1 * low_t
    interior = interior * (1.0 - high_t) + c2 * high_t

    out_rgb = np.where(is_outline[..., None], outline_col[None, None, :] * (lum[..., None] / 0.22), interior)
    rgba = np.dstack([
        np.clip(out_rgb[:, :, 0] * 255.0, 0, 255).astype(np.uint8),
        np.clip(out_rgb[:, :, 1] * 255.0, 0, 255).astype(np.uint8),
        np.clip(out_rgb[:, :, 2] * 255.0, 0, 255).astype(np.uint8),
        np.clip(a * 255.0, 0, 255).astype(np.uint8),
    ])
    star = Image.fromarray(rgba, mode="RGBA")
    # Center in 128x128 square then resize to 96x96
    side = max(star.size) + 6
    sq = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    sq.paste(star, ((side - star.width) // 2, (side - star.height) // 2), star)
    return sq.resize((96, 96), Image.Resampling.LANCZOS)


def build_emblem_vs_clash() -> Image.Image:
    # 2x supersampled 480x480 -> 240x240 Battle Shield Medallion with official crossed swords
    S = 480
    cx, cy = S // 2, S // 2
    yy, xx = np.mgrid[0:S, 0:S].astype(np.float32)
    dist = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2)

    # Subtle fiery-gold outer glow halo (smoothly clamped to zero well before canvas edges)
    edge_fade = np.clip(1.0 - (dist / 225.0), 0.0, 1.0) ** 1.6
    glow = np.exp(-((dist / 135.0) ** 2)) * edge_fade
    glow_rgba = np.zeros((S, S, 4), dtype=np.uint8)
    glow_rgba[:, :, 0] = 255
    glow_rgba[:, :, 1] = 148
    glow_rgba[:, :, 2] = 36
    glow_rgba[:, :, 3] = np.clip(glow * 135.0, 0, 255).astype(np.uint8)
    canvas = Image.fromarray(glow_rgba, mode="RGBA")

    # Official crossed swords shield (ui_cwl.webp) upscaled nicely behind/inside medallion
    swords = Image.open(os.path.join(ICONS_DIR, "ui_cwl.webp")).convert("RGBA")
    swords = ImageEnhance.Color(swords).enhance(1.18)
    swords = ImageEnhance.Contrast(swords).enhance(1.10)
    sw_size = 336
    sw_h = int(round(sw_size * swords.height / swords.width))
    swords_up = swords.resize((sw_size, sw_h), Image.Resampling.LANCZOS)

    # Sculpted dark bronze/iron circular crest ring with rivets
    ring_layer = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(ring_layer)
    # Dark outer outline
    r_out = 148
    d.ellipse([cx - r_out - 8, cy - r_out - 8, cx + r_out + 8, cy + r_out + 8], fill=(24, 12, 6, 245))
    # Bronze-gold outer bevel ring
    d.ellipse([cx - r_out, cy - r_out, cx + r_out, cy + r_out], fill=(182, 118, 28, 255))
    d.arc([cx - r_out + 4, cy - r_out + 4, cx + r_out - 4, cy + r_out - 4], start=200, end=340, fill=(255, 224, 124, 230), width=10)
    # Inner dark battle pit
    r_in = 122
    d.ellipse([cx - r_in, cy - r_in, cx + r_in, cy + r_in], fill=(38, 22, 16, 255), outline=(92, 54, 20, 255), width=6)

    # 8 metallic rivets around the ring
    for deg in range(0, 360, 45):
        ang = math.radians(deg + 22.5)
        rx = cx + math.cos(ang) * 135.0
        ry = cy + math.sin(ang) * 135.0
        d.ellipse([rx - 7, ry - 7, rx + 7, ry + 7], fill=(42, 24, 12, 255))
        d.ellipse([rx - 5, ry - 5, rx + 5, ry + 5], fill=(245, 205, 110, 255))
        d.ellipse([rx - 3, ry - 4, rx, ry - 1], fill=(255, 250, 220, 255))

    canvas = Image.alpha_composite(canvas, ring_layer)
    # Paste official crossed swords on top so hilts & blades burst past the circular crest!
    canvas.paste(swords_up, ((S - sw_size) // 2, (S - sw_h) // 2 - 4), swords_up)
    return canvas.resize((240, 240), Image.Resampling.LANCZOS)


def build_emblem_crown_gold() -> Image.Image:
    # 4x supersampled 512x512 -> 128x128 Supercell-style chunky 3D Golden Champion Crown
    S = 512
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    # Crimson velvet inner backing dome
    velvet_poly = [(118, 320), (132, 185), (256, 130), (380, 185), (394, 320)]
    d.polygon(velvet_poly, fill=(138, 22, 28, 255), outline=(42, 14, 10, 255), width=14)

    # Prong silhouette (3 bold tapered curved prongs)
    crown_pts = [
        (96, 336),
        (68, 152),
        (166, 242),
        (256, 98),
        (346, 242),
        (444, 152),
        (416, 336),
    ]
    # Thick dark cartoon outline pass
    d.polygon(crown_pts, fill=(36, 18, 6, 255))
    d.line(crown_pts + [crown_pts[0]], fill=(36, 18, 6, 255), width=26, joint="curve")

    # Metallic gold gradient inside crown polygon
    grad = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    g_arr = np.zeros((S, S, 4), dtype=np.uint8)
    yy = np.linspace(0.0, 1.0, S, dtype=np.float32)[:, None]
    t = np.clip((yy - 0.18) / 0.55, 0.0, 1.0)
    top_col = np.array([255, 244, 156], dtype=np.float32)
    mid_col = np.array([255, 184, 28], dtype=np.float32)
    bot_col = np.array([196, 110, 0], dtype=np.float32)
    t1 = np.clip(t * 2.0, 0.0, 1.0)[..., None]
    t2 = np.clip((t - 0.5) * 2.0, 0.0, 1.0)[..., None]
    col = top_col * (1.0 - t1) + mid_col * t1
    col = col * (1.0 - t2) + bot_col * t2
    g_arr[:, :, :3] = np.clip(col, 0, 255).astype(np.uint8)
    g_arr[:, :, 3] = 255
    grad = Image.fromarray(g_arr, mode="RGBA")

    mask = Image.new("L", (S, S), 0)
    ImageDraw.Draw(mask).polygon(crown_pts, fill=255)
    crown_fill = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    crown_fill.paste(grad, (0, 0), mask)
    img = Image.alpha_composite(img, crown_fill)

    d = ImageDraw.Draw(img)
    # Inner bevel highlight along left/top prong ridges
    d.line([(106, 318), (82, 168), (168, 252), (256, 118), (344, 252)], fill=(255, 248, 195, 190), width=8)

    # 3 golden crown tip orbs with dark outline & bright specular dot
    for ox, oy, r in ((68, 146, 26), (256, 92, 32), (444, 146, 26)):
        d.ellipse([ox - r - 8, oy - r - 8, ox + r + 8, oy + r + 8], fill=(36, 18, 6, 255))
        d.ellipse([ox - r, oy - r, ox + r, oy + r], fill=(255, 200, 42, 255))
        d.ellipse([ox - r + 4, oy - r + 3, ox + r - 6, oy + r - 8], fill=(255, 238, 130, 230))
        d.ellipse([ox - r * 0.45, oy - r * 0.52, ox + r * 0.05, oy - r * 0.05], fill=(255, 255, 240, 255))

    # Thick curved golden base band
    band_rect = [88, 312, 424, 396]
    d.rounded_rectangle([band_rect[0] - 10, band_rect[1] - 10, band_rect[2] + 10, band_rect[3] + 10], radius=34, fill=(36, 18, 6, 255))
    d.rounded_rectangle(band_rect, radius=26, fill=(235, 152, 16, 255))
    d.rounded_rectangle([94, 316, 418, 354], radius=16, fill=(255, 224, 96, 220))
    d.rounded_rectangle([94, 366, 418, 390], radius=10, fill=(168, 86, 4, 210))

    # Center faceted Ruby Gem + 2 Emerald/Sapphire side studs
    gx, gy = 256, 354
    d.ellipse([gx - 34, gy - 30, gx + 34, gy + 30], fill=(42, 16, 6, 255))
    d.ellipse([gx - 26, gy - 22, gx + 26, gy + 22], fill=(224, 24, 42, 255))
    d.polygon([(gx, gy - 16), (gx + 16, gy), (gx, gy + 16), (gx - 16, gy)], fill=(255, 76, 92, 255))
    d.ellipse([gx - 12, gy - 14, gx - 2, gy - 4], fill=(255, 225, 225, 240))

    for sx, col in ((146, (44, 198, 108, 255)), (366, (64, 164, 255, 255))):
        d.ellipse([sx - 20, gy - 18, sx + 20, gy + 18], fill=(42, 16, 6, 255))
        d.ellipse([sx - 14, gy - 12, sx + 14, gy + 12], fill=col)
        d.ellipse([sx - 7, gy - 8, sx - 1, gy - 2], fill=(240, 255, 245, 235))

    return img.resize((128, 128), Image.Resampling.LANCZOS)


def build_qa_sheet(saved_paths: dict[str, str]) -> None:
    W, H = 1440, 1280
    sheet = Image.new("RGB", (W, H), (22, 17, 14))
    d = ImageDraw.Draw(sheet)

    # Top half: 5 Hero Backdrops
    bgs = [
        "bg_war_clash.webp",
        "bg_village_chief.webp",
        "bg_cwl_championship.webp",
        "bg_legend_arena.webp",
        "bg_tactics_scroll.webp",
    ]
    for i, name in enumerate(bgs):
        col = i % 2
        row = i // 2
        x = 24 + col * 704
        y = 24 + row * 260
        im = Image.open(saved_paths[name]).convert("RGB").resize((680, 232), Image.Resampling.LANCZOS)
        sheet.paste(im, (x, y))
        d.rectangle([x, y, x + 680, y + 232], outline=(230, 180, 72), width=2)
        d.text((x + 12, y + 8), name, fill=(255, 230, 140))

    # Bottom section: 5 RGBA emblems on BOTH Dark Obsidian and Warm Cream Parchment
    emblems = [
        "frame_corner_gold.webp",
        "star_gold_3d.webp",
        "star_empty_3d.webp",
        "emblem_vs_clash.webp",
        "emblem_crown_gold.webp",
    ]
    y_dark = 820
    y_light = 1040
    d.rectangle([24, y_dark, W - 24, y_dark + 196], fill=(30, 22, 18), outline=(140, 102, 42), width=2)
    d.rectangle([24, y_light, W - 24, y_light + 196], fill=(245, 233, 206), outline=(140, 102, 42), width=2)
    d.text((36, y_dark + 8), "RGBA Emblems on Dark Obsidian (#1E1612)", fill=(245, 210, 120))
    d.text((36, y_light + 8), "RGBA Emblems on Cream Parchment (#F5E9CE)", fill=(50, 32, 18))

    for i, name in enumerate(emblems):
        em = Image.open(saved_paths[name]).convert("RGBA")
        # Fit into 136x136
        scale = min(136 / em.width, 136 / em.height)
        ew, eh = int(round(em.width * scale)), int(round(em.height * scale))
        em_r = em.resize((ew, eh), Image.Resampling.LANCZOS)
        cx = 160 + i * 276
        sheet.paste(em_r, (cx - ew // 2, y_dark + 106 - eh // 2), em_r)
        sheet.paste(em_r, (cx - ew // 2, y_light + 106 - eh // 2), em_r)
        d.text((cx - 60, y_light + 174), name, fill=(60, 40, 22))

    os.makedirs(os.path.dirname(QA_SHEET), exist_ok=True)
    sheet.save(QA_SHEET, "PNG")


def main():
    os.makedirs(ART_DIR, exist_ok=True)
    outputs = {
        "bg_village_chief.webp": (build_bg_village_chief(), 88, False),
        "bg_legend_arena.webp": (build_bg_legend_arena(), 88, False),
        "bg_war_clash.webp": (build_bg_war_clash(), 88, False),
        "bg_cwl_championship.webp": (build_bg_cwl_championship(), 88, False),
        "bg_tactics_scroll.webp": (build_bg_tactics_scroll(), 88, False),
        "frame_corner_gold.webp": (extract_frame_corner_gold(), 92, True),
        "star_gold_3d.webp": (recolor_official_war_star(gold=True), 94, True),
        "star_empty_3d.webp": (recolor_official_war_star(gold=False), 94, True),
        "emblem_vs_clash.webp": (build_emblem_vs_clash(), 92, True),
        "emblem_crown_gold.webp": (build_emblem_crown_gold(), 92, True),
    }

    saved_paths = {}
    total_bytes = 0
    for filename, (img, quality, lossless_hint) in outputs.items():
        dst = os.path.join(ART_DIR, filename)
        if lossless_hint:
            img.save(dst, "WEBP", quality=quality, method=6)
        else:
            img.save(dst, "WEBP", quality=quality, method=6)
        sz = os.path.getsize(dst)
        total_bytes += sz
        saved_paths[filename] = dst
        print(f"  {filename:26s} {img.size[0]:4d}x{img.size[1]:<4d} {img.mode:4s}  {sz:7d} B")

    print(f"Total share_art pack size: {total_bytes / 1024:.1f} KB")
    build_qa_sheet(saved_paths)
    print(f"QA sheet -> {QA_SHEET}")


if __name__ == "__main__":
    main()
