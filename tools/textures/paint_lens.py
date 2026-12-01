# Create: Modular Assembly - paints the rose-quartz lens in the Assembly Packager's hatch (AI-made, by script).
# Written with the help of Claude, an AI assistant by Anthropic.
# Drawn from scratch: a 6x6 lens in the top-left of a 16x16 texture, a brass bezel around a 4x4 rose-quartz glass
# with a highlight, as the Electron Tube in the packager's recipe. Two files: lit (the station is running) and dark.
# Usage: python3 tools/textures/paint_lens.py <output directory>
import os
import sys
from PIL import Image

BEZEL_LIGHT = (252, 234, 166, 255)
BEZEL = (214, 160, 62, 255)
BEZEL_DARK = (104, 66, 26, 255)

# glass, highlight, shade, deep shade
LIT = ((255, 104, 168, 255), (255, 214, 232, 255), (236, 64, 138, 255), (196, 40, 110, 255))
DARK = ((138, 58, 92, 255), (186, 112, 146, 255), (112, 44, 74, 255), (86, 32, 56, 255))


def paint(glass):
    body, glint, shade, deep = glass
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(6):
        for x in range(6):
            if x in (0, 5) or y in (0, 5):
                colour = BEZEL_LIGHT if (x == 0 or y == 0) and x < 5 and y < 5 else BEZEL_DARK
                if (x, y) in ((0, 0), (5, 5)):
                    colour = BEZEL
            else:
                colour = body
            img.putpixel((x, y), colour)
    img.putpixel((1, 1), glint)
    img.putpixel((2, 1), glint)
    img.putpixel((1, 2), glint)
    img.putpixel((4, 3), shade)
    img.putpixel((3, 4), shade)
    img.putpixel((4, 4), deep)
    return img


def main(directory):
    paint(LIT).save(os.path.join(directory, "assembly_packager_lens_lit.png"))
    paint(DARK).save(os.path.join(directory, "assembly_packager_lens.png"))


if __name__ == "__main__":
    main(sys.argv[1])
