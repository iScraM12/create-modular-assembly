# Create: Modular Assembly - paints the Address Book item texture (AI-made, by script).
# Written with the help of Claude, an AI assistant by Anthropic.
# Drawn from scratch as a pixel map: a closed red leather book with a ridged spine, brass corners, a paper address
# label on the cover, and the block of pages showing along the right and bottom edges.
# Usage: python3 tools/textures/paint_address_book.py <output.png>
import sys
from PIL import Image

PALETTE = {
    ".": (0, 0, 0, 0),
    "O": (44, 16, 12, 255),      # outline
    "L": (132, 44, 34, 255),     # leather
    "l": (100, 32, 26, 255),     # leather in shade
    "h": (166, 68, 50, 255),     # leather catching the light
    "s": (82, 26, 20, 255),      # spine
    "S": (150, 60, 46, 255),     # raised band on the spine
    "B": (240, 200, 96, 255),    # brass
    "b": (166, 110, 40, 255),    # brass in shade
    "T": (244, 236, 212, 255),   # label
    "t": (92, 70, 62, 255),      # writing on the label
    "P": (236, 226, 198, 255),   # page edges
    "p": (196, 182, 146, 255),   # page edges in shade
}

PIXELS = [
    "................",
    ".OOOOOOOOOOOOO..",
    ".OShhhhhhhhhBO..",
    ".OslLLLLLLLLLOP.",
    ".OSlLTTTTTTTLOp.",
    ".OslLTttttTTLOP.",
    ".OslLTTTTTTTLOp.",
    ".OSlLTtttttTLOP.",
    ".OslLTTTTTTTLOp.",
    ".OslLLLLLLLLLOP.",
    ".OSlLLLLLLLLLOp.",
    ".OslLLLLLLLLLOP.",
    ".OslllllllllbOp.",
    ".OOOOOOOOOOOOOP.",
    "..PpPpPpPpPpPpp.",
    "...ppppppppppp..",
]


def main(path):
    img = Image.new("RGBA", (16, 16))
    for y, row in enumerate(PIXELS):
        assert len(row) == 16, (y, row)
        for x, key in enumerate(row):
            img.putpixel((x, y), PALETTE[key])
    img.save(path)


if __name__ == "__main__":
    main(sys.argv[1])
