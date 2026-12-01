# Create: Modular Assembly - paints the Assembly Packager's brass frame texture (AI-made, by script).
# Written with the help of Claude, an AI assistant by Anthropic.
# The texture is drawn from scratch: four 16x16 bevelled brass frames with clear centres, laid out where Create's
# Packager models read their frame texture, so the models can use it in place of Create's own frame.
# Usage: python3 tools/textures/paint_frame.py <output.png>
import sys
from PIL import Image

HIGHLIGHT = (252, 234, 166, 255)
LIGHT = (240, 200, 96, 255)
MID = (214, 160, 62, 255)
DARK = (166, 110, 40, 255)
DARKEST = (104, 66, 26, 255)
SHADOW = (74, 46, 20, 255)


def frame(img, ox, oy, light, mid, dark, outline, bottom_band=0, clip_corners=True):
    """A 16x16 frame: 1px outline, a bevelled 1px rim (light top-left, dark bottom-right), clear centre."""
    for y in range(16):
        for x in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            if y >= 16 - bottom_band and 0 < x < 15:
                colour = mid if y < 15 else outline
            elif edge == 0:
                colour = outline
            elif edge == 1:
                colour = light if (x == 1 or y == 1) and x < 14 and y < 14 else dark
            else:
                continue
            img.putpixel((ox + x, oy + y), colour)
    # Small inner corner pieces and clipped outer corners give the rim a machined look.
    for cx, cy in ((2, 2), (13, 2), (2, 13), (13, 13)):
        if not (bottom_band and cy == 13):
            img.putpixel((ox + cx, oy + cy), mid)
    # Only the outer faces get clipped corners; on the inner walls they would be holes to the outside.
    if clip_corners:
        for cx, cy in ((0, 0), (15, 0), (0, 15), (15, 15)):
            img.putpixel((ox + cx, oy + cy), (0, 0, 0, 0))


def main(path):
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    frame(img, 0, 0, HIGHLIGHT, LIGHT, MID, DARK)
    frame(img, 16, 0, LIGHT, MID, DARK, DARKEST)
    frame(img, 0, 16, MID, DARK, DARKEST, SHADOW, clip_corners=False)
    frame(img, 16, 16, MID, DARK, DARKEST, SHADOW, bottom_band=3, clip_corners=False)
    img.save(path)


if __name__ == "__main__":
    main(sys.argv[1])
