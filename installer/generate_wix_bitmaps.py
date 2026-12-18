import pathlib
from PIL import Image, ImageDraw, ImageFilter, ImageFont

OUT = pathlib.Path(__file__).resolve().parent
LOGO = OUT.parent / "desktop" / "src" / "main" / "resources" / "logo_og.png"

def make_glow(base, cx, cy, r, rgba):
    layer = Image.new("RGBA", base.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    draw.ellipse((cx - r, cy - r, cx + r, cy + r), fill=rgba)
    layer = layer.filter(ImageFilter.GaussianBlur(r // 2))
    return Image.alpha_composite(base, layer)

def rounded_logo(size):
    im = Image.open(LOGO).convert("RGBA").resize((size, size), Image.LANCZOS)
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size - 1, size - 1), radius=int(size * 0.24), fill=255)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(im, (0, 0), mask)
    return out

# 1. WixUIDialogBmp (493 x 312) — dark obsidian left rail (164px wide visually in WiX, clean full card)
dlg = Image.new("RGBA", (493, 312), (10, 12, 19, 255))
dlg = make_glow(dlg, 55, 65, 95, (92, 128, 255, 115))
dlg = make_glow(dlg, 125, 270, 90, (250, 45, 72, 95))
dlg = make_glow(dlg, 430, 80, 120, (56, 214, 245, 35))

# Frosted left panel accent
panel_draw = ImageDraw.Draw(dlg)
panel_draw.line([(164, 0), (164, 312)], fill=(255, 255, 255, 28), width=1)

# VetroWave V logo centered in left rail
logo76 = rounded_logo(76)
dlg.alpha_composite(logo76, (44, 78))

try:
    font_bold = ImageFont.truetype(r"C:\Windows\Fonts\segoeuib.ttf", 18)
    font_sub = ImageFont.truetype(r"C:\Windows\Fonts\segoeui.ttf", 12)
except Exception:
    font_bold = ImageFont.load_default()
    font_sub = ImageFont.load_default()

txt_draw = ImageDraw.Draw(dlg)
txt_draw.text((82, 174), "VetroWave", fill=(255, 255, 255, 245), font=font_bold, anchor="mm")
txt_draw.text((82, 198), "Desktop Setup", fill=(182, 200, 255, 200), font=font_sub, anchor="mm")

dlg.convert("RGB").save(OUT / "wix_dialog.bmp", format="BMP")

# 2. WixUIBannerBmp (493 x 58)
ban = Image.new("RGBA", (493, 58), (11, 13, 21, 255))
ban = make_glow(ban, 450, 29, 70, (92, 128, 255, 95))
ban = make_glow(ban, 380, 48, 55, (250, 45, 72, 70))
ban_draw = ImageDraw.Draw(ban)
ban_draw.line([(0, 57), (493, 57)], fill=(255, 255, 255, 38), width=1)
logo36 = rounded_logo(36)
ban.alpha_composite(logo36, (444, 11))
ban.convert("RGB").save(OUT / "wix_banner.bmp", format="BMP")

print("Generated wix_dialog.bmp & wix_banner.bmp cleanly")
