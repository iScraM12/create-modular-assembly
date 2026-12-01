# Create: Modular Assembly - paints the Address Book screen: an open book with two pages (AI-made, by script).
# Written with the help of Claude, an AI assistant by Anthropic.
# Drawn from scratch on a 512x256 canvas; the book is the 340x200 area at (0,0): a red leather cover with brass
# corners, two cream pages with stacked page edges at the sides and a shaded gutter at the spine. A ribbon bookmark
# hangs out of the bottom of the right page, 14 pixels below the cover (so the screen draws 340x214).
# Usage: python3 tools/textures/paint_book_screen.py <output.png>
import sys
from PIL import Image

W, H = 340, 200
SPINE = W // 2

OUTLINE = (44, 16, 12, 255)
LEATHER = (124, 40, 32, 255)
LEATHER_DARK = (96, 30, 24, 255)
LEATHER_LIGHT = (150, 58, 44, 255)
BRASS_LIGHT = (252, 234, 166, 255)
BRASS = (240, 200, 96, 255)
BRASS_DARK = (166, 110, 40, 255)
PAGE = (240, 230, 204, 255)
PAGE_SHADE = (226, 213, 182, 255)
PAGE_EDGE = (204, 188, 152, 255)
GUTTER = (196, 180, 144, 255)
SPINE_LINE = (120, 100, 72, 255)
RIBBON = (168, 34, 34, 255)
RIBBON_LIGHT = (204, 64, 56, 255)
RIBBON_DARK = (118, 20, 20, 255)
CLEAR = (0, 0, 0, 0)

# Where the paper sits inside the cover.
PAGE_TOP, PAGE_BOTTOM = 6, H - 8
LEFT_PAGE = (8, SPINE - 1)
RIGHT_PAGE = (SPINE + 1, W - 9)


def grain(x, y):
    """A fixed pseudo-random value 0..15 per pixel, for the leather grain."""
    return ((x * 73856093) ^ (y * 19349663) ^ (x * y * 83492791)) & 15


def cover(img):
    for y in range(H):
        for x in range(W):
            edge = min(x, y, W - 1 - x, H - 1 - y)
            if edge == 0:
                colour = OUTLINE
            elif edge == 1:
                colour = LEATHER_LIGHT if (y == 1 or x == 1) else LEATHER_DARK
            else:
                g = grain(x, y)
                colour = LEATHER_DARK if g == 0 else LEATHER_LIGHT if g == 1 else LEATHER
            img.putpixel((x, y), colour)
    # Rounded outer corners.
    for cx, cy in ((0, 0), (W - 1, 0), (0, H - 1), (W - 1, H - 1)):
        img.putpixel((cx, cy), CLEAR)
    # Brass corner caps: a triangle of 10 pixels on each outer corner.
    for corner_x, corner_y, dx, dy in ((1, 1, 1, 1), (W - 2, 1, -1, 1), (1, H - 2, 1, -1), (W - 2, H - 2, -1, -1)):
        for i in range(10):
            for j in range(10 - i):
                px, py = corner_x + dx * i, corner_y + dy * j
                rim = i + j == 9
                colour = BRASS_DARK if rim else BRASS_LIGHT if (i == 0 or j == 0) else BRASS
                img.putpixel((px, py), colour)
    # A darker band down the middle where the spine bends.
    for y in range(1, H - 1):
        for x in range(SPINE - 3, SPINE + 3):
            img.putpixel((x, y), LEATHER_DARK)


def page(img, x0, x1, outer_left):
    """One page: paper with page edges stacked on its outer side and a shaded gutter on its spine side."""
    for y in range(PAGE_TOP, PAGE_BOTTOM + 1):
        for x in range(x0, x1 + 1):
            from_outer = x - x0 if outer_left else x1 - x
            from_spine = x1 - x if outer_left else x - x0
            if from_outer < 4:
                # Page edges: alternating light and dark lines, the outermost the darkest.
                colour = PAGE_EDGE if from_outer % 2 == 0 else PAGE_SHADE
            elif y in (PAGE_TOP, PAGE_BOTTOM):
                colour = PAGE_EDGE
            elif y in (PAGE_TOP + 1, PAGE_BOTTOM - 1):
                colour = PAGE_SHADE
            elif from_spine < 2:
                colour = GUTTER
            elif from_spine < 6:
                colour = PAGE_SHADE
            else:
                colour = PAGE
            img.putpixel((x, y), colour)


def ribbon(img):
    """A bookmark ribbon lying in the right page and hanging out below the cover, with a notched end."""
    left, width = SPINE + 92, 6
    top, bottom = PAGE_BOTTOM - 4, H + 13
    for y in range(top, bottom + 1):
        for x in range(left, left + width):
            if y > bottom - 3 and abs((x - left) - (width - 1) / 2) < (y - (bottom - 3)):
                continue  # the notched end
            colour = RIBBON_LIGHT if x == left else RIBBON_DARK if x == left + width - 1 else RIBBON
            img.putpixel((x, y), colour)


def main(path):
    img = Image.new("RGBA", (512, 256), CLEAR)
    cover(img)
    page(img, LEFT_PAGE[0], LEFT_PAGE[1], outer_left=True)
    page(img, RIGHT_PAGE[0], RIGHT_PAGE[1], outer_left=False)
    for y in range(PAGE_TOP, PAGE_BOTTOM + 1):
        img.putpixel((SPINE, y), SPINE_LINE)
    ribbon(img)
    img.save(path)


if __name__ == "__main__":
    main(sys.argv[1])
