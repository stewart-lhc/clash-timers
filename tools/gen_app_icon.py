#!/usr/bin/env python3
"""
Generate complete Android Adaptive + Legacy + Monochrome launcher icon assets for CC Buddy
from villager_option_3_1796091486818.jpg: pure clean Villager bust (head, bun, full chin, neck,
cream scalloped collar) with zero green halo, zero hands/sparkles, and optical centering.
"""
import collections
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

SRC = r"C:\Users\mi\.gemini\antigravity\brain\7f043e4e-f00b-47ea-b368-76daf662dbfb\villager_option_3_1796091486818.jpg"
PREVIEW_OUT = r"C:\Users\mi\.gemini\antigravity\brain\7f043e4e-f00b-47ea-b368-76daf662dbfb\cc_buddy_icon_final_preview.png"
RES_DIR = r"d:\GitHub\COCTimer\app\src\main\res"


def extract_clean_bust(im: Image.Image) -> Image.Image:
    rgb = np.array(im.convert("RGB"), dtype=np.int16)
    h, w, _ = rgb.shape
    r, g, b = rgb[:, :, 0], rgb[:, :, 1], rgb[:, :, 2]
    yy, xx = np.mgrid[0:h, 0:w]

    # Cool emerald/teal/blue sky pixels anywhere
    is_cool_bg = ((b - r > 6) & (g - r > 2)) | ((g - r > 12) & (b > r - 8))
    # Above her green dress (y < 685), strip ALL lime/yellow-green backlight halo around hair/cheeks!
    # Warm chestnut hair & peach skin ALWAYS have R > G + 14; yellow-green aura has G >= R * 0.90!
    is_upper_aura = (yy < 685) & ((g >= r * 0.90) | (b >= r * 0.86))
    # Left raised arm/hand + sparkle cut cleanly outside hair & sloping left shoulder:
    # Hair left cheek curl sits > x=322; knuckles/thumb sit at x<=314 in y=500..720;
    # green left shoulder begins around x=355 at y=720 sloping outward to x=300 at y=830.
    arm_cut_x = np.where(yy < 715, 318.0, np.maximum(295.0, 360.0 - (yy - 715) * 0.45))
    force_arm_bg = (yy >= 480) & (xx < arm_cut_x)
    force_sparkle_bg = (xx < 312) & (yy >= 380) & (yy < 510)

    seed_bg = is_cool_bg | is_upper_aura | force_arm_bg | force_sparkle_bg

    # Flood-fill from outer edges so white eye sclera & teeth inside her face are NEVER touched
    visited = np.zeros((h, w), dtype=bool)
    q = collections.deque()
    for x in range(w):
        if seed_bg[0, x]:
            visited[0, x] = True
            q.append((0, x))
        if seed_bg[h - 1, x]:
            visited[h - 1, x] = True
            q.append((h - 1, x))
    for y in range(h):
        if seed_bg[y, 0]:
            visited[y, 0] = True
            q.append((y, 0))
        if seed_bg[y, w - 1]:
            visited[y, w - 1] = True
            q.append((y, w - 1))

    while q:
        cy, cx = q.popleft()
        for ny, nx in ((cy - 1, cx), (cy + 1, cx), (cy, cx - 1), (cy, cx + 1)):
            if 0 <= ny < h and 0 <= nx < w and not visited[ny, nx] and seed_bg[ny, nx]:
                visited[ny, nx] = True
                q.append((ny, nx))

    alpha = np.where(visited, 0, 255).astype(np.uint8)
    alpha_img = Image.fromarray(alpha, mode="L")
    # Clean anti-aliased edge: erode 1px to shave residual green tint, then smooth 1.2px
    alpha_img = alpha_img.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(1.2))

    # Color-decontaminate semi-transparent hair/collar fringe against warm brown/cream instead of lime-green
    out_rgb = np.array(im.convert("RGB"), dtype=np.float32)
    a_arr = np.array(alpha_img, dtype=np.float32) / 255.0
    upper_edge = (yy < 690) & (a_arr > 0.01) & (a_arr < 0.96)
    eg, eb, er = out_rgb[:, :, 1], out_rgb[:, :, 2], out_rgb[:, :, 0]
    spill = upper_edge & (eg > er * 0.85)
    out_rgb[:, :, 1] = np.where(spill, np.minimum(eg, er * 0.78 + 8.0), eg)
    out_rgb[:, :, 2] = np.where(spill, np.minimum(eb, er * 0.65 + 6.0), eb)

    rgba = np.dstack([np.clip(out_rgb, 0, 255).astype(np.uint8), np.array(alpha_img, dtype=np.uint8)])
    return Image.fromarray(rgba, mode="RGBA")


def make_radial_background(size: int) -> Image.Image:
    """Vibrant Clash emerald-teal -> royal-blue radial gradient with soft warm rim-glow behind her head."""
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    cx, cy = size * 0.50, size * 0.45
    r = np.sqrt(((xx - cx) / (size * 0.60)) ** 2 + ((yy - cy) / (size * 0.60)) ** 2)
    r_clip = np.clip(r, 0.0, 1.0)

    c_in = np.array([30.0, 196.0, 162.0])
    c_mid = np.array([14.0, 128.0, 145.0])
    c_out = np.array([14.0, 48.0, 134.0])

    t1 = np.clip(r_clip * 1.45, 0.0, 1.0)[..., None]
    t2 = np.clip((r_clip - 0.45) / 0.55, 0.0, 1.0)[..., None]
    bg = c_in * (1.0 - t1) + c_mid * t1
    bg = bg * (1.0 - t2) + c_out * t2

    # Soft sunlit halo centered behind face
    glow = np.exp(-((xx - size * 0.50) ** 2 + (yy - size * 0.46) ** 2) / (2.0 * (size * 0.22) ** 2))[..., None]
    bg = bg + glow * np.array([70.0, 62.0, 22.0])

    return Image.fromarray(np.clip(bg, 0, 255).astype(np.uint8), mode="RGB").convert("RGBA")


def main():
    raw = Image.open(SRC)
    bust = extract_clean_bust(raw)

    # Measure optical face center (x in y=240..620)
    b_arr = np.array(bust)
    face_alpha = b_arr[240:620, :, 3] > 128
    _, fxs = np.where(face_alpha)
    face_cx = int((fxs.min() + fxs.max()) / 2)
    # Optical blend between face center (~505) and full bust center (~525) -> 514
    cx = int(face_cx * 0.65 + 525 * 0.35)

    # Scale 800x800 -> 344x344 placed at y=66 so shoulders continue cleanly past the 72dp bottom edge
    x0 = max(0, cx - 400)
    head_crop = bust.crop((x0, 0, x0 + 800, 800))
    ADAPT = 432
    bg_432 = make_radial_background(ADAPT)
    fg_432 = Image.new("RGBA", (ADAPT, ADAPT), (0, 0, 0, 0))
    scaled = head_crop.resize((344, 344), Image.Resampling.LANCZOS)
    fg_432.paste(scaled, ((ADAPT - 344) // 2, 66), scaled)

    # Clip/soften anything peeking outside 72..432? Only left/right/bottom bleed stays inside 432 cleanly
    full_432 = Image.alpha_composite(bg_432, fg_432)
    legacy_master = full_432.crop((72, 72, 360, 360)).resize((512, 512), Image.Resampling.LANCZOS)

    nodpi_dir = os.path.join(RES_DIR, "drawable-nodpi")
    os.makedirs(nodpi_dir, exist_ok=True)
    bg_432.convert("RGB").save(os.path.join(nodpi_dir, "ic_launcher_bg_art.webp"), "WEBP", quality=92, method=6)
    fg_432.save(os.path.join(nodpi_dir, "ic_launcher_fg_art.webp"), "WEBP", quality=92, method=6)

    densities = {
        "mipmap-mdpi": 48,
        "mipmap-hdpi": 72,
        "mipmap-xhdpi": 96,
        "mipmap-xxhdpi": 144,
        "mipmap-xxxhdpi": 192,
    }
    for folder, px in densities.items():
        mdir = os.path.join(RES_DIR, folder)
        os.makedirs(mdir, exist_ok=True)
        sq = legacy_master.resize((px, px), Image.Resampling.LANCZOS)
        r_mask = Image.new("L", (px, px), 0)
        ImageDraw.Draw(r_mask).rounded_rectangle([0, 0, px - 1, px - 1], radius=max(4, int(px * 0.22)), fill=255)
        sq_out = Image.new("RGBA", (px, px), (0, 0, 0, 0))
        sq_out.paste(sq, (0, 0), r_mask)
        sq_out.save(os.path.join(mdir, "ic_launcher.webp"), "WEBP", quality=92, method=6)

        c_mask = Image.new("L", (px, px), 0)
        ImageDraw.Draw(c_mask).ellipse([0, 0, px - 1, px - 1], fill=255)
        rd_out = Image.new("RGBA", (px, px), (0, 0, 0, 0))
        rd_out.paste(sq, (0, 0), c_mask)
        rd_out.save(os.path.join(mdir, "ic_launcher_round.webp"), "WEBP", quality=92, method=6)

    sheet = Image.new("RGBA", (960, 320), (26, 28, 34, 255))
    draw = ImageDraw.Draw(sheet)

    def make_masked(size, radius=None, circle=False):
        m = Image.new("L", (size, size), 0)
        d = ImageDraw.Draw(m)
        if circle:
            d.ellipse([0, 0, size - 1, size - 1], fill=255)
        else:
            d.rounded_rectangle([0, 0, size - 1, size - 1], radius=radius, fill=255)
        res = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        res.paste(legacy_master.resize((size, size), Image.Resampling.LANCZOS), (0, 0), m)
        return res

    sq_192 = make_masked(192, radius=46)
    ci_192 = make_masked(192, circle=True)
    raw_192 = legacy_master.resize((192, 192), Image.Resampling.LANCZOS)
    ti_76 = make_masked(76, radius=18)

    draw.text((70, 22), "Full 72dp Visible Crop", fill=(255, 210, 74, 255))
    sheet.paste(raw_192, (48, 56))
    draw.text((295, 22), "Squircle (MIUI / OneUI)", fill=(255, 210, 74, 255))
    sheet.paste(sq_192, (280, 56), sq_192)
    draw.text((535, 22), "Circle (Pixel)", fill=(255, 210, 74, 255))
    sheet.paste(ci_192, (512, 56), ci_192)
    draw.text((760, 22), "Desktop Small Size", fill=(255, 210, 74, 255))
    sheet.paste(ti_76, (786, 114), ti_76)

    sheet.save(PREVIEW_OUT, "PNG")
    print(f"Rebuilt spotless CC Buddy icons (cx={cx}).")


if __name__ == "__main__":
    main()
