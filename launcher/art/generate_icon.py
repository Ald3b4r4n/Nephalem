"""Gera ícones e imagens do Nephalem a partir das artes originais.

Uso: python art/generate_icon.py   (a partir da pasta launcher/)
Entradas: art/icon-source.webp (arte do ícone), art/hero-source.webp (arte de fundo).
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
ART = ROOT / "art"
DESKTOP_RES = ROOT / "desktop" / "src" / "main" / "resources"
ANDROID_RES = ROOT / "android" / "src" / "main" / "res"
ANDROID_ASSETS = ROOT / "android" / "src" / "main" / "assets"

DENSITIES = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}


def rounded(img: Image.Image, radius_ratio: float = 0.14) -> Image.Image:
    size = img.size[0]
    scale = 4
    mask = Image.new("L", (size * scale, size * scale), 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        (0, 0, size * scale - 1, size * scale - 1), radius=int(size * scale * radius_ratio), fill=255
    )
    mask = mask.resize((size, size), Image.LANCZOS)
    out = img.convert("RGBA")
    out.putalpha(mask)
    return out


def circle(img: Image.Image) -> Image.Image:
    size = img.size[0]
    scale = 4
    mask = Image.new("L", (size * scale, size * scale), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, size * scale - 1, size * scale - 1), fill=255)
    mask = mask.resize((size, size), Image.LANCZOS)
    out = img.convert("RGBA")
    out.putalpha(mask)
    return out


def main() -> None:
    src = Image.open(ART / "icon-source.webp").convert("RGB")
    # Recorta a moldura levemente para o ícone respirar melhor nos tamanhos pequenos.
    w, h = src.size
    inset = int(w * 0.012)
    src = src.crop((inset, inset, w - inset, h - inset)).resize((1024, 1024), Image.LANCZOS)

    icon = rounded(src)
    icon.save(ART / "nephalem-1024.png")
    icon.resize((512, 512), Image.LANCZOS).save(ART / "nephalem.png")
    icon.save(ART / "nephalem.ico", sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)])

    DESKTOP_RES.mkdir(parents=True, exist_ok=True)
    icon.resize((512, 512), Image.LANCZOS).save(DESKTOP_RES / "nephalem.png")

    # Arte de fundo do launcher
    hero = Image.open(ART / "hero-source.webp").convert("RGB")
    hero_w = 1920
    hero = hero.resize((hero_w, int(hero.size[1] * hero_w / hero.size[0])), Image.LANCZOS)
    hero.save(DESKTOP_RES / "hero.jpg", quality=88, optimize=True, progressive=True)
    ANDROID_ASSETS.mkdir(parents=True, exist_ok=True)
    hero_mobile = hero.resize((1280, int(hero.size[1] * 1280 / hero.size[0])), Image.LANCZOS)
    hero_mobile.save(ANDROID_ASSETS / "hero.jpg", quality=86, optimize=True, progressive=True)

    # Android: ícones legados, redondos e adaptativos (108dp, conteúdo na zona segura de 66dp)
    for name, factor in DENSITIES.items():
        folder = ANDROID_RES / f"mipmap-{name}"
        folder.mkdir(parents=True, exist_ok=True)
        legacy = int(48 * factor)
        rounded(src.resize((legacy, legacy), Image.LANCZOS)).save(folder / "ic_launcher.png")
        circle(src.resize((legacy, legacy), Image.LANCZOS)).save(folder / "ic_launcher_round.png")

        full = int(108 * factor)
        content = int(80 * factor)
        fg = Image.new("RGBA", (full, full), (0, 0, 0, 0))
        piece = rounded(src.resize((content, content), Image.LANCZOS), 0.12)
        off = (full - content) // 2
        fg.paste(piece, (off, off), piece)
        fg.save(folder / "ic_launcher_foreground.png")

        bg = src.resize((full, full), Image.LANCZOS).filter(ImageFilter.GaussianBlur(radius=full / 18))
        bg = Image.blend(bg, Image.new("RGB", bg.size, (20, 4, 6)), 0.55)
        bg.save(folder / "ic_launcher_background.png")

    anydpi = ANDROID_RES / "mipmap-anydpi-v26"
    anydpi.mkdir(parents=True, exist_ok=True)
    xml = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@mipmap/ic_launcher_background" />\n'
        '    <foreground android:drawable="@mipmap/ic_launcher_foreground" />\n'
        '    <monochrome android:drawable="@mipmap/ic_launcher_foreground" />\n'
        "</adaptive-icon>\n"
    )
    (anydpi / "ic_launcher.xml").write_text(xml, encoding="utf-8", newline="\n")
    (anydpi / "ic_launcher_round.xml").write_text(xml, encoding="utf-8", newline="\n")

    # Banner para Android TV (320x180)
    drawable = ANDROID_RES / "drawable-xhdpi"
    drawable.mkdir(parents=True, exist_ok=True)
    hero.resize((320, 180), Image.LANCZOS).save(drawable / "banner.png")

    print("Ícones e imagens gerados.")


if __name__ == "__main__":
    main()
