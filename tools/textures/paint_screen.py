# Create: Modular Assembly - paints the Assembly Packager screen's brass background (AI-made, by script).
# Written with the help of Claude, an AI assistant by Anthropic.
# Drawn from scratch in a style of its own that sits well next to Create's screens: a brass title bar (0,0, 214x17)
# and a body (0,24, 220x82) with a dark field holding a 9x2 slot grid at (26,8), a brass bottom bar with recesses
# for the buttons, a cream status display, rivets, and a small tab beside the confirm button. Below them, at (0,112) and
# (18,112), an 18x18 brass button, plain and lit for the mouse, for buttons that show an item (the ingredient choice).
# Usage: python3 tools/textures/paint_screen.py <output.png>
import sys
from PIL import Image

HIGHLIGHT = (252, 234, 166, 255)
LIGHT = (240, 200, 96, 255)
MID = (214, 160, 62, 255)
DARK = (166, 110, 40, 255)
DARKEST = (104, 66, 26, 255)
OUTLINE = (58, 36, 18, 255)
CLEAR = (0, 0, 0, 0)

FIELD_A = (66, 56, 48, 255)
FIELD_B = (72, 61, 52, 255)
FIELD_SHADE = (44, 36, 30, 255)
SLOT_FILL = (86, 74, 64, 255)
SLOT_DARK = (40, 33, 28, 255)
SLOT_LIGHT = (118, 100, 82, 255)
DISPLAY = (250, 232, 188, 255)

HEADER_W, HEADER_H = 214, 17
BODY_X, BODY_Y, BODY_W, BODY_H = 0, 24, 220, 82
PANEL_W = 214
GRID_X, GRID_Y, SLOT, COLUMNS, ROWS = 26, 8, 18, 9, 2
BAR_TOP = 56


def put(img, x, y, colour):
    img.putpixel((x, y), colour)


def rect(img, x0, y0, x1, y1, colour):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            put(img, x, y, colour)


def recess(img, x0, y0, x1, y1, fill, dark=DARKEST, light=HIGHLIGHT):
    """An inset area: shadow on the top and left edge, light on the bottom and right edge."""
    rect(img, x0, y0, x1, y1, fill)
    for x in range(x0, x1 + 1):
        put(img, x, y0, dark)
        put(img, x, y1, light)
    for y in range(y0, y1 + 1):
        put(img, x0, y, dark)
        put(img, x1, y, light)


def rivet(img, x, y):
    put(img, x, y, HIGHLIGHT)
    put(img, x + 1, y, LIGHT)
    put(img, x, y + 1, DARK)
    put(img, x + 1, y + 1, DARKEST)


def header(img):
    for y in range(HEADER_H):
        for x in range(HEADER_W):
            if x in (0, HEADER_W - 1) or y in (0, HEADER_H - 1):
                colour = OUTLINE
            elif y == 1 or x == 1:
                colour = HIGHLIGHT
            elif y == HEADER_H - 2 or x == HEADER_W - 2:
                colour = DARK
            elif y >= HEADER_H - 4:
                colour = MID
            else:
                colour = LIGHT
            put(img, x, y, colour)
    rivet(img, 4, 7)
    rivet(img, HEADER_W - 6, 7)
    for cx, cy in ((0, 0), (HEADER_W - 1, 0)):
        put(img, cx, cy, CLEAR)


def body(img):
    ox, oy = BODY_X, BODY_Y
    # Dark field with brass side walls.
    for y in range(BAR_TOP):
        for x in range(PANEL_W):
            if x in (0, PANEL_W - 1):
                colour = OUTLINE
            elif x == 1:
                colour = HIGHLIGHT
            elif x == 2:
                colour = MID
            elif x == PANEL_W - 2:
                colour = DARKEST
            elif x == PANEL_W - 3:
                colour = DARK
            elif x == 3 or y == 0:
                colour = FIELD_SHADE
            else:
                colour = FIELD_A if (x + y) % 2 == 0 else FIELD_B
            put(img, ox + x, oy + y, colour)
    # Slot grid in a sunken frame.
    gx, gy = ox + GRID_X, oy + GRID_Y
    recess(img, gx - 1, gy - 1, gx + COLUMNS * SLOT, gy + ROWS * SLOT, SLOT_FILL, SLOT_DARK, SLOT_LIGHT)
    for row in range(ROWS):
        for column in range(COLUMNS):
            sx, sy = gx + column * SLOT, gy + row * SLOT
            recess(img, sx, sy, sx + SLOT - 1, sy + SLOT - 1, SLOT_FILL, SLOT_DARK, SLOT_LIGHT)
    # Brass bottom bar.
    for y in range(BAR_TOP, BODY_H):
        for x in range(PANEL_W):
            if x in (0, PANEL_W - 1) or y == BODY_H - 1:
                colour = OUTLINE
            elif y == BAR_TOP:
                colour = OUTLINE
            elif y == BAR_TOP + 1 or x == 1:
                colour = HIGHLIGHT
            elif y == BAR_TOP + 2:
                colour = LIGHT
            elif y == BODY_H - 2 or x == PANEL_W - 2:
                colour = DARK
            else:
                colour = MID
            put(img, ox + x, oy + y, colour)
    bar = oy + BAR_TOP
    recess(img, ox + 7, bar + 1, ox + 44, bar + 20, DARK)
    recess(img, ox + 186, bar + 1, ox + 205, bar + 20, DARK)
    recess(img, ox + 46, bar + 4, ox + 184, bar + 19, DISPLAY)
    for rx, ry in ((3, 4), (3, 18), (PANEL_W - 5, 4), (PANEL_W - 5, 18)):
        rivet(img, ox + rx, bar + ry)
    for cx, cy in ((0, BODY_H - 1), (PANEL_W - 1, BODY_H - 1)):
        put(img, ox + cx, oy + cy, CLEAR)
    # A small tab pointing right beside the confirm button.
    for i in range(BODY_W - PANEL_W):
        top, bottom = bar + 3 + i, bar + 18 - i
        for y in range(top, bottom + 1):
            colour = OUTLINE if y in (top, bottom) or i == BODY_W - PANEL_W - 1 else (LIGHT if y < bar + 11 else DARK)
            put(img, ox + PANEL_W + i, y, colour)


def item_button(img, ox, oy, fill, light):
    """An 18x18 raised brass button: outline, light top-left edge, dark bottom-right edge."""
    for y in range(18):
        for x in range(18):
            if x in (0, 17) or y in (0, 17):
                colour = OUTLINE
            elif x == 1 or y == 1:
                colour = light
            elif x == 16 or y == 16:
                colour = DARKEST
            elif x == 15 or y == 15:
                colour = DARK
            else:
                colour = fill
            put(img, ox + x, oy + y, colour)
    for cx, cy in ((0, 0), (17, 0), (0, 17), (17, 17)):
        put(img, ox + cx, oy + cy, CLEAR)


def main(path):
    img = Image.new("RGBA", (256, 256), CLEAR)
    header(img)
    body(img)
    item_button(img, 0, 112, MID, HIGHLIGHT)
    item_button(img, 18, 112, LIGHT, HIGHLIGHT)
    img.save(path)


if __name__ == "__main__":
    main(sys.argv[1])
