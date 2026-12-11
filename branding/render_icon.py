"""
Render logo & ikon SKEDAR (pin chrome + bola disko aurora) ke PNG/WEBP.
Jalankan dari root project:  python branding/render_icon.py
Geometri memakai ruang 108x108 yang sama dengan adaptive icon (res/drawable/ic_launcher_*.xml).
"""
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
OUT = os.path.join(ROOT, "branding")

INK = (8, 7, 28)
BLOBS = [  # (x, y, radius, rgb, kekuatan) dalam satuan 108
    (22, 20, 52, (170, 255, 50), 0.95),   # lime
    (90, 88, 62, (123, 77, 255), 1.0),    # violet
    (92, 16, 42, (46, 91, 255), 0.85),    # biru listrik
    (12, 96, 36, (61, 255, 197), 0.55),   # mint
]
CHROME = [(0.0, (255, 255, 255)), (0.30, (217, 220, 245)), (0.55, (126, 133, 184)), (0.75, (242, 243, 255)), (1.0, (154, 160, 204))]

K = 1.0  # skala geometri di sekitar pusat (54,54)


def T(x, y, s):
    return ((54 + (x - 54) * K) * s, (54 + (y - 54) * K) * s)


def lerp_stops(stops, t):
    t = np.clip(t, 0, 1)
    out = np.zeros(t.shape + (3,))
    for (a, ca), (b, cb) in zip(stops, stops[1:]):
        m = (t >= a) & (t <= b)
        k = ((t - a) / (b - a))[..., None]
        out[m] = (np.array(ca) * (1 - k) + np.array(cb) * k)[m]
    return out


def aurora(size):
    s = size / 108
    yy, xx = np.mgrid[0:size, 0:size].astype(float)
    img = np.ones((size, size, 3)) * np.array(INK, float)
    for x, y, r, rgb, a in BLOBS:
        d = np.sqrt((xx - x * s) ** 2 + (yy - y * s) ** 2) / (r * s)
        w = (np.clip(1 - d, 0, 1) ** 2.2 * a * 0.85)[..., None]
        img = img + np.array(rgb, float) * w  # aditif = efek glow
    # pita cahaya melengkung, khas visual party recap
    c = 62 + 12 * np.sin(xx / s / 14 + 0.6)
    ribbon = np.exp(-((yy / s - c) ** 2) / 10.0)[..., None]
    halo = np.exp(-((yy / s - c) ** 2) / 90.0)[..., None]
    img = img + np.array((150, 255, 120), float) * ribbon * 0.35 + np.array((90, 255, 200), float) * halo * 0.12
    return Image.fromarray(img.clip(0, 255).astype(np.uint8))


def pin_points(s, ox=0.0, oy=0.0):
    """Teardrop: kepala lingkaran (54,47) r15, ujung (54,75)."""
    pts = []

    def bez(p0, p1, p2, p3, n=40):
        for i in range(n + 1):
            t = i / n
            x = (1 - t) ** 3 * p0[0] + 3 * (1 - t) ** 2 * t * p1[0] + 3 * (1 - t) * t ** 2 * p2[0] + t ** 3 * p3[0]
            y = (1 - t) ** 3 * p0[1] + 3 * (1 - t) ** 2 * t * p1[1] + 3 * (1 - t) * t ** 2 * p2[1] + t ** 3 * p3[1]
            pts.append(T(x + ox, y + oy, s))

    bez((54, 75), (49, 68), (39, 58), (39, 47))
    for i in range(1, 121):  # busur atas dari kiri (180°) ke kanan (360°)
        a = math.pi + math.pi * i / 120
        pts.append(T(54 + 15 * math.cos(a) + ox, 47 + 15 * math.sin(a) + oy, s))
    bez((69, 47), (69, 58), (59, 68), (54, 75))
    return pts


def mark(size, with_bg=True, scale=1.0):
    """Ikon persegi penuh (tanpa sudut membulat)."""
    global K
    K = scale
    ss = size * 4  # supersampling
    s = ss / 108
    base = aurora(ss) if with_bg else Image.new("RGB", (ss, ss), INK)
    base = base.convert("RGBA")
    yy, xx = np.mgrid[0:ss, 0:ss].astype(float)

    # bayangan lembut di bawah pin
    shadow = Image.new("L", (ss, ss), 0)
    ImageDraw.Draw(shadow).polygon(pin_points(s, 0, 2.5), fill=150)
    shadow = shadow.filter(ImageFilter.GaussianBlur(3 * s))
    base.paste(Image.new("RGBA", (ss, ss), (0, 0, 0, 255)), (0, 0), shadow)

    # pin chrome
    t = ((xx / s - 54) / K * 0.45 + ((yy / s - 54) / K + 22) * 0.9) / 46
    chrome = Image.fromarray(lerp_stops(CHROME, t).astype(np.uint8)).convert("RGBA")
    m = Image.new("L", (ss, ss), 0)
    ImageDraw.Draw(m).polygon(pin_points(s), fill=255)
    base.paste(chrome, (0, 0), m)

    # bola disko aurora di kepala pin: faset kotak-kotak berkilau
    cx, cy = T(54, 47, s)
    r = 8.2 * K * s
    nx, ny = (xx - cx) / r, (yy - cy) / r
    nz = np.sqrt(np.clip(1 - nx ** 2 - ny ** 2, 0, 1))
    lon = np.arctan2(nx, nz + 1e-6)
    lat = np.arcsin(np.clip(ny, -1, 1))
    fi, fj = np.floor(lon / 0.36), np.floor(lat / 0.36)
    h = (np.sin(fi * 12.9898 + fj * 78.233) * 43758.5453) % 1.0  # kecerahan acak per faset
    edge = ((lon / 0.36) % 1 < 0.12) | ((lat / 0.36) % 1 < 0.12)
    tint = lerp_stops([(0, (200, 255, 110)), (0.45, (90, 240, 210)), (1, (130, 90, 255))], (nx * 0.5 + ny * 0.7 + 1) / 2)
    light = (0.45 + 0.75 * h)[..., None] * (0.55 + 0.45 * nz)[..., None]
    orb = tint * light
    orb[edge] = orb[edge] * 0.45
    om = Image.new("L", (ss, ss), 0)
    ImageDraw.Draw(om).ellipse((cx - r, cy - r, cx + r, cy + r), fill=255)
    base.paste(Image.fromarray(orb.clip(0, 255).astype(np.uint8)).convert("RGBA"), (0, 0), om)
    dr = ImageDraw.Draw(base)
    dr.ellipse((cx - r * 0.6, cy - r * 0.62, cx - r * 0.2, cy - r * 0.22), fill=(255, 255, 255, 220))  # kilau

    def sparkle(x, y, R, a=255):
        q = R * 0.22
        pts = [(x, y - R), (x + q, y - q), (x + R, y), (x + q, y + q), (x, y + R), (x - q, y + q), (x - R, y), (x - q, y - q)]
        dr.polygon([T(px, py, s) for px, py in pts], fill=(255, 255, 255, a))

    sparkle(72, 31, 5.5)
    sparkle(35, 66, 2.8, 210)
    return base.resize((size, size), Image.LANCZOS)


def rounded(img, radius_frac):
    size = img.size[0]
    m = Image.new("L", (size * 4, size * 4), 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, size * 4 - 1, size * 4 - 1), radius=int(size * 4 * radius_frac), fill=255)
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    out.paste(img, (0, 0), m.resize(img.size, Image.LANCZOS))
    return out


def chrome_text(text, font, pad=40):
    bbox = font.getbbox(text)
    w, h = bbox[2] - bbox[0] + pad * 2, bbox[3] - bbox[1] + pad * 2
    m = Image.new("L", (w, h), 0)
    ImageDraw.Draw(m).text((pad - bbox[0], pad - bbox[1]), text, font=font, fill=255)
    yy, xx = np.mgrid[0:h, 0:w].astype(float)
    t = (yy / h) * 0.85 + (xx / w) * 0.25
    g = Image.fromarray(lerp_stops(CHROME, t).astype(np.uint8)).convert("RGBA")
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    out.paste(g, (0, 0), m)
    return out


def main():
    os.makedirs(OUT, exist_ok=True)
    legacy = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for dens, px in legacy.items():
        full = mark(px, scale=1.3)
        d = os.path.join(RES, f"mipmap-{dens}")
        rounded(full, 0.22).save(os.path.join(d, "ic_launcher.webp"), "WEBP", lossless=True)
        rounded(full, 0.5).save(os.path.join(d, "ic_launcher_round.webp"), "WEBP", lossless=True)

    mark(1024, scale=1.3).save(os.path.join(OUT, "skedar-icon-1024.png"))
    rounded(mark(512, scale=1.3), 0.22).save(os.path.join(OUT, "skedar-icon-512.png"))

    # Logo lengkap: ikon + wordmark chrome di atas latar aurora lebar
    W, H = 1800, 720
    bg = aurora(W).crop((0, (W - H) // 2, W, (W - H) // 2 + H)).convert("RGBA")
    icon = rounded(mark(420, scale=1.3), 0.24)
    bg.paste(icon, (150, (H - 420) // 2), icon)
    font = ImageFont.truetype("C:/Windows/Fonts/seguibl.ttf", 300)
    word = chrome_text("skedar", font)
    bg.paste(word, (630, (H - word.size[1]) // 2 - 20), word)
    small = ImageFont.truetype("C:/Windows/Fonts/segoeuib.ttf", 40)
    ImageDraw.Draw(bg).text((676, H // 2 + 140), "cafe  ·  gigs  ·  momen", font=small, fill=(255, 255, 255, 140))
    bg.save(os.path.join(OUT, "skedar-logo.png"))
    print("ok")


if __name__ == "__main__":
    main()
