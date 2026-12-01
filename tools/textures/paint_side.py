# Create: Modular Assembly - paints the Assembly Packager's brass side panels (AI-made, by script).
# Written with the help of Claude, an AI assistant by Anthropic.
# Drawn from scratch, in the layout Create's Packager models read their side texture from (texture #2 for the
# horizontal block, #5 for the vertical one): the top-left 16x16 is the outer side face with its redstone lamp, the
# top-right 16x16 the inner plate seen from above, with its lamps on two sides. The bottom half repeats the top so no
# model ever reads an empty area. Four files: horizontal or vertical, lamps off or lit (the block's RUNNING state:
# the station is set up and nothing holds it back).
# Usage: python3 tools/textures/paint_side.py <output directory>
import os
import sys
from PIL import Image

HIGHLIGHT = (252, 234, 166, 255)
LIGHT = (240, 200, 96, 255)
MID = (214, 160, 62, 255)
DARK = (166, 110, 40, 255)
DARKEST = (104, 66, 26, 255)
SHADOW = (74, 46, 20, 255)
CLEAR = (0, 0, 0, 0)

LAMP_OFF = ((92, 14, 12, 255), (122, 22, 18, 255), (64, 10, 8, 255))
LAMP_ON = ((226, 40, 30, 255), (255, 120, 96, 255), (168, 22, 16, 255))


def lamp(img, x0, y0, width, height, colours):
    """A recessed lamp: a dark rim, its body, and a highlight on the top-left pixels."""
    body, glint, rim = colours
    for y in range(height):
        for x in range(width):
            edge = x in (0, width - 1) or y in (0, height - 1)
            img.putpixel((x0 + x, y0 + y), rim if edge else body)
    if width > 2 and height > 2:
        img.putpixel((x0 + 1, y0 + 1), glint)
        if width > 4:
            img.putpixel((x0 + 2, y0 + 1), glint)


def side_face(img, ox, oy, lit):
    """The outer side: a bevelled brass rim around a clear window, a brass band at the bottom with a lamp and rivets."""
    for y in range(16):
        for x in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            if edge == 0:
                colour = DARKEST
            elif y >= 12:
                colour = MID if y < 14 else DARK
            elif edge == 1:
                colour = HIGHLIGHT if (x == 1 or y == 1) and x < 14 else DARK
            elif edge == 2:
                colour = LIGHT if (x == 2 or y == 2) and x < 13 else MID
            else:
                continue
            img.putpixel((ox + x, oy + y), colour)
    # The band's top edge catches the light; a shadow line sits under the window.
    for x in range(1, 15):
        img.putpixel((ox + x, oy + 12), LIGHT)
        if 3 <= x <= 12:
            img.putpixel((ox + x, oy + 11), SHADOW)
    lamp(img, ox + 5, oy + 12, 6, 3, LAMP_ON if lit else LAMP_OFF)
    for rx in (2, 13):
        img.putpixel((ox + rx, oy + 13), HIGHLIGHT)
        img.putpixel((ox + rx, oy + 14), DARKEST)
    for cx, cy in ((0, 0), (15, 0), (0, 15), (15, 15)):
        img.putpixel((ox + cx, oy + cy), CLEAR)


def inner_plate(img, ox, oy, lit, vertical):
    """The inner plate seen from above: a darker brass ring with lamps left and right (or top and bottom)."""
    for y in range(16):
        for x in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            if edge == 0:
                colour = SHADOW
            elif edge == 1:
                colour = MID if (x == 1 or y == 1) and x < 14 else DARKEST
            else:
                continue
            img.putpixel((ox + x, oy + y), colour)
    colours = LAMP_ON if lit else LAMP_OFF
    if vertical:
        lamp(img, ox + 5, oy, 6, 2, colours)
        lamp(img, ox + 5, oy + 14, 6, 2, colours)
    else:
        lamp(img, ox, oy + 5, 2, 6, colours)
        lamp(img, ox + 14, oy + 5, 2, 6, colours)


def paint(vertical, lit):
    img = Image.new("RGBA", (32, 32), CLEAR)
    side_face(img, 0, 0, lit)
    inner_plate(img, 16, 0, lit, vertical)
    img.paste(img.crop((0, 0, 32, 16)), (0, 16))
    return img


def main(directory):
    for vertical in (False, True):
        for lit in (False, True):
            name = "assembly_packager_side" + ("_vertical" if vertical else "") + ("_running" if lit else "")
            paint(vertical, lit).save(os.path.join(directory, name + ".png"))


if __name__ == "__main__":
    main(sys.argv[1])
