#!/usr/bin/env python3
"""Genera los mipmaps del launcher (estándar PRESIONLAB: tile oscuro #141516,
inicial clara en Red Hat Display, punto rojo arriba al centro).
Uso:  python3 herramientas/iconos.py        (necesita Pillow)
"""
import os
from PIL import Image, ImageDraw, ImageFont

AQUI = os.path.dirname(os.path.abspath(__file__))
FONT = os.path.join(AQUI, "red_hat_display.ttf")
RES = os.path.join(AQUI, "..", "app", "src", "main", "res")
LETRA_TXT = "AC"

FONDO = (20, 21, 22, 255)      # #141516
LETRA = (233, 233, 231, 255)   # #e9e9e7
ROJO = (238, 0, 0, 255)        # #ee0000
DENS = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
K = 8

def _lienzo(texto, redondo):
    n = 512 * K
    img = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if redondo:
        d.ellipse((0, 0, n - 1, n - 1), fill=FONDO)
    else:
        d.rounded_rectangle((0, 0, n - 1, n - 1), radius=round(512 * 0.20) * K, fill=FONDO)
    d.rectangle((236 * K, 40 * K, 276 * K - 1, 80 * K - 1), fill=ROJO)
    tam = 330 * K
    while tam > 10:
        f = ImageFont.truetype(FONT, tam)
        try: f.set_variation_by_axes([680])
        except Exception: pass
        x0, y0, x1, y1 = d.textbbox((0, 0), texto, font=f, anchor="lt")
        if (y1 - y0) <= 250 * K and (x1 - x0) <= 330 * K:
            break
        tam -= 6 * K
    d.text((256 * K, 300 * K), texto, font=f, fill=LETRA, anchor="mm")
    return img

def main():
    for redondo, nombre in ((False, "ic_launcher"), (True, "ic_launcher_round")):
        base = _lienzo(LETRA_TXT, redondo)
        for carpeta, lado in DENS.items():
            d = os.path.join(RES, f"mipmap-{carpeta}")
            os.makedirs(d, exist_ok=True)
            base.resize((lado, lado), Image.LANCZOS).save(os.path.join(d, f"{nombre}.png"))
    print("Íconos listos en", RES)

if __name__ == "__main__":
    main()
