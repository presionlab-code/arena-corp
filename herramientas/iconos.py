#!/usr/bin/env python3
"""Genera los íconos del launcher de Android con el pictograma de la línea PRESIONLAB
(lienzo "Íconos con pictograma"): cuadro blanco con borde fino #E1E4E9 y el pictograma
(línea de 3 en rejilla de 48, una sola pieza azul #1A66E0).

Toma el pictograma de herramientas/pictograma.svg (el <svg viewBox="0 0 48 48"> de la app; si
no existe, lo saca de pc/src/main/resources/web/icono.svg) y escribe:
  · mipmap-*/ic_launcher.png y ic_launcher_round.png   (Android 7 y el Samsung J3 sin ícono adaptable)
  · mipmap-*/ic_launcher_frente.png y ic_launcher_mono.png + mipmap-anydpi-v26/*.xml  (ícono adaptable)
Uso:  python3 herramientas/iconos.py        (necesita Pillow y cairosvg: pip install cairosvg)
"""
import io, os, re
import cairosvg
from PIL import Image, ImageDraw

AQUI = os.path.dirname(os.path.abspath(__file__))
RAIZ = os.path.join(AQUI, "..")
RES = os.path.join(RAIZ, "app", "src", "main", "res")
DENS = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}

def pictograma():
    for p in (os.path.join(AQUI, "pictograma.svg"), os.path.join(RAIZ, "pc", "src", "main", "resources", "web", "icono.svg")):
        if os.path.exists(p):
            t = open(p, encoding="utf-8").read()
            m = re.search(r'<svg[^>]*viewBox="0 0 48 48"[^>]*>(.*?)</svg>', t, re.S)
            if m: return m.group(1)
    raise SystemExit("No encuentro el pictograma (herramientas/pictograma.svg)")

def png(svg, lado):
    return Image.open(io.BytesIO(cairosvg.svg2png(bytestring=svg.encode(), output_width=lado, output_height=lado))).convert("RGBA")

def main():
    p = pictograma()
    mono = re.sub(r'#(14161A|1B1D21|1A66E0)', '#000000', p, flags=re.I)
    cuadro = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512"><rect x="2" y="2" width="508" height="508" rx="116" fill="#FFFFFF" stroke="#E1E4E9" stroke-width="4"/><svg x="96" y="96" width="320" height="320" viewBox="0 0 48 48">{p}</svg></svg>'
    redondo = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512"><circle cx="256" cy="256" r="254" fill="#FFFFFF" stroke="#E1E4E9" stroke-width="4"/><svg x="96" y="96" width="320" height="320" viewBox="0 0 48 48">{p}</svg></svg>'
    frente = lambda c: f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108"><svg x="31.5" y="31.5" width="45" height="45" viewBox="0 0 48 48">{c}</svg></svg>'
    for carpeta, f in DENS.items():
        d = os.path.join(RES, f"mipmap-{carpeta}"); os.makedirs(d, exist_ok=True)
        png(cuadro, round(48 * f)).save(os.path.join(d, "ic_launcher.png"))
        png(redondo, round(48 * f)).save(os.path.join(d, "ic_launcher_round.png"))
        png(frente(p), round(108 * f)).save(os.path.join(d, "ic_launcher_frente.png"))
        png(frente(mono), round(108 * f)).save(os.path.join(d, "ic_launcher_mono.png"))
    d = os.path.join(RES, "mipmap-anydpi-v26"); os.makedirs(d, exist_ok=True)
    xml = ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Ícono adaptable (línea PRESIONLAB): cuadro blanco y el pictograma de la app. Lo genera herramientas/iconos.py. -->\n'
           '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
           '    <background android:drawable="@color/icono_fondo" />\n'
           '    <foreground android:drawable="@mipmap/ic_launcher_frente" />\n'
           '    <monochrome android:drawable="@mipmap/ic_launcher_mono" />\n</adaptive-icon>\n')
    for n in ("ic_launcher.xml", "ic_launcher_round.xml"):
        open(os.path.join(d, n), "w", encoding="utf-8").write(xml)
    v = os.path.join(RES, "values"); os.makedirs(v, exist_ok=True)
    open(os.path.join(v, "icono.xml"), "w", encoding="utf-8").write('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="icono_fondo">#FFFFFF</color>\n</resources>\n')
    print("Íconos listos en", os.path.normpath(RES))

if __name__ == "__main__":
    main()
