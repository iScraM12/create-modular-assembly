# Create: Modular Assembly - cuts the mod icon out of a green-screen screenshot of the block.
# Written with the help of Claude, an AI assistant by Anthropic.
# The screenshot comes from the dev client (tools/visual): the Assembly Packager on lime concrete in front of a lime
# wall, its target a lime Shulker Box inside the wall. Every pixel where green clearly dominates is made transparent,
# the rest is trimmed, centred on a square with a small margin and scaled to the output size.
# Usage: python3 tools/release/cut_icon.py <screenshot.png> <x0> <y0> <x1> <y1> <output.png> [size]
import sys
from PIL import Image


def is_green(r, g, b):
    return g > 12 and g > r * 1.2 and g > b * 1.5


def main(source, x0, y0, x1, y1, output, size=512):
    img = Image.open(source).convert("RGBA").crop((x0, y0, x1, y1))
    pixels = img.load()
    for y in range(img.height):
        for x in range(img.width):
            r, g, b, a = pixels[x, y]
            if is_green(r, g, b):
                pixels[x, y] = (0, 0, 0, 0)
    img = img.crop(img.getbbox())
    side = int(max(img.size) * 1.08)
    square = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    square.alpha_composite(img, ((side - img.width) // 2, (side - img.height) // 2))
    square.resize((size, size), Image.LANCZOS).save(output)


if __name__ == "__main__":
    args = sys.argv[1:]
    main(args[0], *map(int, args[1:5]), args[5], *(map(int, args[6:7])))
