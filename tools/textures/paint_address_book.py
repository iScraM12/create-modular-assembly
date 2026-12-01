# Create: Modular Assembly - paints the Address Book item texture (AI-made, by script).
# Written with the help of Claude, an AI assistant by Anthropic.
# Drawn from scratch: a cardboard-brown book with a brass spine and corners and a paper address label.
# Usage: python3 tools/textures/paint_address_book.py <output.png>
import sys
from PIL import Image

CLEAR = (0, 0, 0, 0)
OUTLINE = (58, 36, 20, 255)
COVER = (164, 118, 74, 255)
COVER_LIGHT = (190, 145, 98, 255)
COVER_DARK = (128, 88, 52, 255)
BRASS = (230, 182, 76, 255)
BRASS_LIGHT = (252, 226, 150, 255)
BRASS_DARK = (168, 112, 42, 255)
PAPER = (240, 232, 210, 255)
PAPER_DARK = (196, 184, 156, 255)
INK = (70, 60, 72, 255)
PAGES = (226, 218, 196, 255)


def main(path):
    img = Image.new("RGBA", (16, 16), CLEAR)
    px = img.load()
    # Cover from x 3..13, y 1..14, with an outline.
    for y in range(1, 15):
        for x in range(3, 14):
            edge = x in (3, 13) or y in (1, 14)
            px[x, y] = OUTLINE if edge else COVER
    for y in range(2, 14):
        px[4, y] = COVER_LIGHT
        px[12, y] = COVER_DARK
    for x in range(4, 13):
        px[x, 2] = COVER_LIGHT
        px[x, 13] = COVER_DARK
    # Page edges on the right.
    for y in range(2, 14):
        px[14, y] = PAGES if y % 2 else PAPER_DARK
    px[14, 1] = OUTLINE
    px[14, 14] = OUTLINE
    # Brass spine on the left.
    for y in range(1, 15):
        px[2, y] = OUTLINE if y in (1, 14) else BRASS_DARK
        px[3, y] = BRASS if 1 < y < 14 else OUTLINE
    for y in (3, 7, 11):
        px[3, y] = BRASS_LIGHT
    # Brass corners.
    for (x, y) in ((12, 2), (11, 2), (12, 3), (12, 13), (11, 13), (12, 12)):
        px[x, y] = BRASS
    px[12, 2] = BRASS_LIGHT
    # Paper address label with two ink lines.
    for y in range(5, 10):
        for x in range(6, 12):
            px[x, y] = PAPER_DARK if (x == 11 or y == 9) else PAPER
    for x in range(7, 11):
        px[x, 6] = INK
    for x in range(7, 10):
        px[x, 8] = INK
    img.save(path)


if __name__ == "__main__":
    main(sys.argv[1])
