#!/usr/bin/env python3
"""
Generate a lossless ISO/IEC 18004 QR Code (Version 4, Level Q, Byte Mode)
for https://github.com/stewart-lhc/clash-timers and verify it by decoding
the rendered pixel image back to the exact URL string.
"""
from __future__ import annotations

import os
import numpy as np
from PIL import Image

URL = "https://github.com/stewart-lhc/clash-timers"
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
OUT_WEBP = os.path.join(ROOT, "app", "src", "main", "assets", "share_art", "qr_github_repo.webp")
OUT_CHECK_PNG = r"C:\Users\mi\.gemini\antigravity\brain\de29f39c-1a1a-4fd8-9d33-bc83666d8e8c\scratch\qr_github_repo_check.png"

# Version 4-Q parameters (ISO/IEC 18004)
VERSION = 4
SIZE = 4 * VERSION + 17  # 33x33 modules
QUIET_MODULES = 4
SCALE = 8  # (33 + 8) * 8 = 328x328 px
EC_LEVEL_Q = 0b11  # L=01, M=00, Q=11, H=10
DATA_CODEWORDS_PER_BLOCK = 24
EC_CODEWORDS_PER_BLOCK = 26
NUM_BLOCKS = 2
TOTAL_DATA_CODEWORDS = DATA_CODEWORDS_PER_BLOCK * NUM_BLOCKS  # 48

# GF(256) with primitive polynomial 0x11D (x^8 + x^4 + x^3 + x^2 + 1)
GF_EXP = [0] * 512
GF_LOG = [0] * 256
_x = 1
for _i in range(255):
    GF_EXP[_i] = _x
    GF_LOG[_x] = _i
    _x <<= 1
    if _x & 0x100:
        _x ^= 0x11D
for _i in range(255, 512):
    GF_EXP[_i] = GF_EXP[_i - 255]


def gf_mul(a: int, b: int) -> int:
    if a == 0 or b == 0:
        return 0
    return GF_EXP[GF_LOG[a] + GF_LOG[b]]


def rs_generator_poly(degree: int) -> list[int]:
    poly = [1]
    for i in range(degree):
        # Multiply poly by (x - alpha^i) = (x + alpha^i) in GF(256)
        factor = [1, GF_EXP[i]]
        nxt = [0] * (len(poly) + 1)
        for p_idx, p_val in enumerate(poly):
            for f_idx, f_val in enumerate(factor):
                nxt[p_idx + f_idx] ^= gf_mul(p_val, f_val)
        poly = nxt
    return poly


def rs_encode(data: list[int], ec_len: int) -> list[int]:
    gen = rs_generator_poly(ec_len)
    res = list(data) + [0] * ec_len
    for i in range(len(data)):
        coef = res[i]
        if coef != 0:
            for j in range(1, len(gen)):
                res[i + j] ^= gf_mul(gen[j], coef)
    return res[len(data):]


def rs_syndromes(block: list[int], ec_len: int) -> list[int]:
    syns = []
    for i in range(ec_len):
        val = 0
        alpha_i = GF_EXP[i]
        for cw in block:
            val = gf_mul(val, alpha_i) ^ cw
        syns.append(val)
    return syns


def encode_data_codewords(payload: str) -> list[int]:
    raw = payload.encode("utf-8")
    bits: list[int] = []

    def push_bits(val: int, count: int) -> None:
        for shift in range(count - 1, -1, -1):
            bits.append((val >> shift) & 1)

    push_bits(0b0100, 4)  # Byte mode
    push_bits(len(raw), 8)  # Character count (8 bits for Version 1..9 Byte mode)
    for b in raw:
        push_bits(b, 8)

    cap_bits = TOTAL_DATA_CODEWORDS * 8
    term = min(4, cap_bits - len(bits))
    push_bits(0, term)
    while len(bits) % 8 != 0:
        bits.append(0)

    out = []
    for i in range(0, len(bits), 8):
        byte_val = 0
        for b in bits[i : i + 8]:
            byte_val = (byte_val << 1) | b
        out.append(byte_val)

    pad_bytes = [0xEC, 0x11]
    idx = 0
    while len(out) < TOTAL_DATA_CODEWORDS:
        out.append(pad_bytes[idx % 2])
        idx += 1
    return out


def build_codewords(payload: str) -> list[int]:
    data = encode_data_codewords(payload)
    b0 = data[:DATA_CODEWORDS_PER_BLOCK]
    b1 = data[DATA_CODEWORDS_PER_BLOCK:]
    ec0 = rs_encode(b0, EC_CODEWORDS_PER_BLOCK)
    ec1 = rs_encode(b1, EC_CODEWORDS_PER_BLOCK)

    interleaved: list[int] = []
    for i in range(DATA_CODEWORDS_PER_BLOCK):
        interleaved.append(b0[i])
        interleaved.append(b1[i])
    for i in range(EC_CODEWORDS_PER_BLOCK):
        interleaved.append(ec0[i])
        interleaved.append(ec1[i])
    return interleaved


def init_function_matrix() -> tuple[np.ndarray, np.ndarray]:
    mat = np.zeros((SIZE, SIZE), dtype=np.int8)
    is_func = np.zeros((SIZE, SIZE), dtype=bool)

    def set_func(r: int, c: int, val: int) -> None:
        if 0 <= r < SIZE and 0 <= c < SIZE:
            mat[r, c] = val
            is_func[r, c] = True

    def draw_finder(top: int, left: int) -> None:
        for dr in range(-1, 8):
            for dc in range(-1, 8):
                r, c = top + dr, left + dc
                if not (0 <= r < SIZE and 0 <= c < SIZE):
                    continue
                if dr in (-1, 7) or dc in (-1, 7):
                    set_func(r, c, 0)
                elif dr in (0, 6) or dc in (0, 6) or (2 <= dr <= 4 and 2 <= dc <= 4):
                    set_func(r, c, 1)
                else:
                    set_func(r, c, 0)

    draw_finder(0, 0)
    draw_finder(0, SIZE - 7)
    draw_finder(SIZE - 7, 0)

    # Alignment pattern for Version 4 at (26, 26)
    ar, ac = 26, 26
    for dr in range(-2, 3):
        for dc in range(-2, 3):
            val = 1 if (abs(dr) == 2 or abs(dc) == 2 or (dr == 0 and dc == 0)) else 0
            set_func(ar + dr, ac + dc, val)

    # Timing patterns
    for i in range(8, SIZE - 8):
        v = 1 if i % 2 == 0 else 0
        set_func(6, i, v)
        set_func(i, 6, v)

    # Dark module (4*V + 9, 8) = (25, 8)
    set_func(4 * VERSION + 9, 8, 1)

    # Reserve format information areas
    for c in range(9):
        if c != 6:
            is_func[8, c] = True
    for r in range(9):
        if r != 6:
            is_func[r, 8] = True
    for r in range(SIZE - 7, SIZE):
        is_func[r, 8] = True
    for c in range(SIZE - 8, SIZE):
        is_func[8, c] = True

    return mat, is_func


def place_data_bits(mat: np.ndarray, is_func: np.ndarray, codewords: list[int]) -> None:
    bits: list[int] = []
    for cw in codewords:
        for s in range(7, -1, -1):
            bits.append((cw >> s) & 1)
    bits.extend([0] * 7)  # Version 4 remainder bits

    bit_idx = 0
    col = SIZE - 1
    upward = True
    while col > 0:
        if col == 6:
            col -= 1
        rows = range(SIZE - 1, -1, -1) if upward else range(SIZE)
        for r in rows:
            for dc in (0, -1):
                c = col + dc
                if not is_func[r, c]:
                    mat[r, c] = bits[bit_idx] if bit_idx < len(bits) else 0
                    bit_idx += 1
        upward = not upward
        col -= 2
    assert bit_idx == 807, f"Expected 807 data modules, placed {bit_idx}"


def mask_condition(mask_id: int, r: int, c: int) -> bool:
    if mask_id == 0:
        return (r + c) % 2 == 0
    if mask_id == 1:
        return r % 2 == 0
    if mask_id == 2:
        return c % 3 == 0
    if mask_id == 3:
        return (r + c) % 3 == 0
    if mask_id == 4:
        return ((r // 2) + (c // 3)) % 2 == 0
    if mask_id == 5:
        return ((r * c) % 2) + ((r * c) % 3) == 0
    if mask_id == 6:
        return (((r * c) % 2) + ((r * c) % 3)) % 2 == 0
    if mask_id == 7:
        return (((r + c) % 2) + ((r * c) % 3)) % 2 == 0
    raise ValueError(mask_id)


def compute_format_bits(ec_bits: int, mask_id: int) -> int:
    data = (ec_bits << 3) | mask_id
    rem = data << 10
    gen = 0b10100110111
    for shift in range(14, 9, -1):
        if rem & (1 << shift):
            rem ^= gen << (shift - 10)
    fmt = ((data << 10) | rem) ^ 0b101010000010010
    return fmt


def write_format_bits(mat: np.ndarray, fmt: int) -> None:
    bits = [(fmt >> i) & 1 for i in range(14, -1, -1)]
    copy1 = [
        (8, 0), (8, 1), (8, 2), (8, 3), (8, 4), (8, 5), (8, 7), (8, 8),
        (7, 8), (5, 8), (4, 8), (3, 8), (2, 8), (1, 8), (0, 8),
    ]
    copy2 = [
        (SIZE - 1, 8), (SIZE - 2, 8), (SIZE - 3, 8), (SIZE - 4, 8),
        (SIZE - 5, 8), (SIZE - 6, 8), (SIZE - 7, 8),
        (8, SIZE - 8), (8, SIZE - 7), (8, SIZE - 6), (8, SIZE - 5),
        (8, SIZE - 4), (8, SIZE - 3), (8, SIZE - 2), (8, SIZE - 1),
    ]
    for (r, c), b in zip(copy1, bits):
        mat[r, c] = b
    for (r, c), b in zip(copy2, bits):
        mat[r, c] = b


def penalty_score(mat: np.ndarray) -> int:
    score = 0
    # Rule 1: 5+ consecutive same-color modules in row/col
    for line in list(mat) + list(mat.T):
        run = 1
        for i in range(1, SIZE):
            if line[i] == line[i - 1]:
                run += 1
            else:
                if run >= 5:
                    score += 3 + (run - 5)
                run = 1
        if run >= 5:
            score += 3 + (run - 5)

    # Rule 2: 2x2 same-color blocks
    for r in range(SIZE - 1):
        for c in range(SIZE - 1):
            s = mat[r, c] + mat[r, c + 1] + mat[r + 1, c] + mat[r + 1, c + 1]
            if s in (0, 4):
                score += 3

    # Rule 3: finder-like 1:1:3:1:1 patterns
    p1 = [1, 0, 1, 1, 1, 0, 1, 0, 0, 0, 0]
    p2 = [0, 0, 0, 0, 1, 0, 1, 1, 1, 0, 1]
    for line in list(mat) + list(mat.T):
        lst = line.tolist()
        for i in range(SIZE - 10):
            seg = lst[i : i + 11]
            if seg == p1 or seg == p2:
                score += 40

    # Rule 4: dark ratio balance
    dark = int(np.sum(mat))
    pct = (dark * 100) / (SIZE * SIZE)
    k = abs(pct - 50) / 5
    score += int(k) * 10
    return score


def generate_qr_matrix(payload: str) -> tuple[np.ndarray, int]:
    base_mat, is_func = init_function_matrix()
    codewords = build_codewords(payload)
    place_data_bits(base_mat, is_func, codewords)

    best_mat = None
    best_mask = -1
    best_score = 10**9
    for mask_id in range(8):
        cand = base_mat.copy()
        for r in range(SIZE):
            for c in range(SIZE):
                if not is_func[r, c] and mask_condition(mask_id, r, c):
                    cand[r, c] ^= 1
        write_format_bits(cand, compute_format_bits(EC_LEVEL_Q, mask_id))
        sc = penalty_score(cand)
        if sc < best_score:
            best_score = sc
            best_mask = mask_id
            best_mat = cand

    assert best_mat is not None
    return best_mat, best_mask


def render_qr_image(mat: np.ndarray) -> Image.Image:
    padded = np.zeros((SIZE + 2 * QUIET_MODULES, SIZE + 2 * QUIET_MODULES), dtype=np.uint8)
    padded[QUIET_MODULES : QUIET_MODULES + SIZE, QUIET_MODULES : QUIET_MODULES + SIZE] = mat.astype(np.uint8)
    px = np.kron(padded, np.ones((SCALE, SCALE), dtype=np.uint8))
    h, w = px.shape
    rgb = np.empty((h, w, 3), dtype=np.uint8)
    # Pure white background, deep espresso-black modules for ultra-high scan contrast
    rgb[px == 0] = (255, 255, 255)
    rgb[px == 1] = (26, 17, 10)
    return Image.fromarray(rgb, mode="RGB")


def verify_rendered_qr_image(path: str, expected_payload: str) -> None:
    im = Image.open(path).convert("RGB")
    arr = np.array(im)
    total_mods = SIZE + 2 * QUIET_MODULES
    assert arr.shape == (total_mods * SCALE, total_mods * SCALE, 3), f"Unexpected shape {arr.shape}"

    # Sample center pixel of every module from the saved image file
    sampled = np.zeros((SIZE, SIZE), dtype=np.int8)
    for r in range(SIZE):
        for c in range(SIZE):
            py = (QUIET_MODULES + r) * SCALE + SCALE // 2
            px = (QUIET_MODULES + c) * SCALE + SCALE // 2
            lum = int(arr[py, px, 0]) + int(arr[py, px, 1]) + int(arr[py, px, 2])
            sampled[r, c] = 1 if lum < 384 else 0

    # 1. Verify format bits from both copies
    copy1 = [
        (8, 0), (8, 1), (8, 2), (8, 3), (8, 4), (8, 5), (8, 7), (8, 8),
        (7, 8), (5, 8), (4, 8), (3, 8), (2, 8), (1, 8), (0, 8),
    ]
    copy2 = [
        (SIZE - 1, 8), (SIZE - 2, 8), (SIZE - 3, 8), (SIZE - 4, 8),
        (SIZE - 5, 8), (SIZE - 6, 8), (SIZE - 7, 8),
        (8, SIZE - 8), (8, SIZE - 7), (8, SIZE - 6), (8, SIZE - 5),
        (8, SIZE - 4), (8, SIZE - 3), (8, SIZE - 2), (8, SIZE - 1),
    ]
    fmt1 = 0
    for r, c in copy1:
        fmt1 = (fmt1 << 1) | int(sampled[r, c])
    fmt2 = 0
    for r, c in copy2:
        fmt2 = (fmt2 << 1) | int(sampled[r, c])
    assert fmt1 == fmt2, f"Format copies differ: {fmt1:#06x} vs {fmt2:#06x}"

    raw_fmt = fmt1 ^ 0b101010000010010
    ec_bits = (raw_fmt >> 13) & 0b11
    mask_id = (raw_fmt >> 10) & 0b111
    assert fmt1 == compute_format_bits(ec_bits, mask_id), "Format BCH check failed"
    assert ec_bits == EC_LEVEL_Q, f"Unexpected EC level {ec_bits}"

    # 2. Extract and unmask data bits
    _, is_func = init_function_matrix()
    bits: list[int] = []
    col = SIZE - 1
    upward = True
    while col > 0:
        if col == 6:
            col -= 1
        rows = range(SIZE - 1, -1, -1) if upward else range(SIZE)
        for r in rows:
            for dc in (0, -1):
                c = col + dc
                if not is_func[r, c]:
                    b = int(sampled[r, c]) ^ (1 if mask_condition(mask_id, r, c) else 0)
                    bits.append(b)
        upward = not upward
        col -= 2

    codewords = []
    for i in range(0, 800, 8):
        v = 0
        for b in bits[i : i + 8]:
            v = (v << 1) | b
        codewords.append(v)

    # 3. De-interleave blocks & check Reed-Solomon syndromes == 0
    b0 = [codewords[2 * i] for i in range(DATA_CODEWORDS_PER_BLOCK)]
    b1 = [codewords[2 * i + 1] for i in range(DATA_CODEWORDS_PER_BLOCK)]
    ec_off = 2 * DATA_CODEWORDS_PER_BLOCK
    ec0 = [codewords[ec_off + 2 * i] for i in range(EC_CODEWORDS_PER_BLOCK)]
    ec1 = [codewords[ec_off + 2 * i + 1] for i in range(EC_CODEWORDS_PER_BLOCK)]

    assert all(s == 0 for s in rs_syndromes(b0 + ec0, EC_CODEWORDS_PER_BLOCK)), "RS block 0 failed"
    assert all(s == 0 for s in rs_syndromes(b1 + ec1, EC_CODEWORDS_PER_BLOCK)), "RS block 1 failed"

    # 4. Decode bitstream back to string
    all_data_bits: list[int] = []
    for cw in b0 + b1:
        for s in range(7, -1, -1):
            all_data_bits.append((cw >> s) & 1)

    mode = 0
    for b in all_data_bits[0:4]:
        mode = (mode << 1) | b
    assert mode == 0b0100, f"Unexpected mode {mode}"
    length = 0
    for b in all_data_bits[4:12]:
        length = (length << 1) | b
    decoded_bytes = bytearray()
    for i in range(length):
        val = 0
        for b in all_data_bits[12 + i * 8 : 12 + (i + 1) * 8]:
            val = (val << 1) | b
        decoded_bytes.append(val)
    decoded_str = decoded_bytes.decode("utf-8")
    assert decoded_str == expected_payload, f"Decoded {decoded_str!r} != {expected_payload!r}"
    print(f"QR VERIFY PASS: mask={mask_id}, decoded={decoded_str!r}, size={arr.shape[1]}x{arr.shape[0]}")


def main() -> None:
    os.makedirs(os.path.dirname(OUT_WEBP), exist_ok=True)
    os.makedirs(os.path.dirname(OUT_CHECK_PNG), exist_ok=True)
    mat, mask_id = generate_qr_matrix(URL)
    img = render_qr_image(mat)
    img.save(OUT_WEBP, "WEBP", lossless=True)
    img.save(OUT_CHECK_PNG, "PNG")
    verify_rendered_qr_image(OUT_WEBP, URL)
    print(f"Saved lossless WebP -> {OUT_WEBP} ({os.path.getsize(OUT_WEBP)} B, mask={mask_id})")


if __name__ == "__main__":
    main()
