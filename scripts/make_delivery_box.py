"""Paints the delivery box, a plain full block with 16x16 textures, and writes its model files. Run: python scripts/make_delivery_box.py"""
import json
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "common/src/main/resources/assets/barelyquesting"
COLORS = {
    "a": "#7a5a34", "b": "#6b4e2d", "c": "#8a683d", "d": "#4e3820", "e": "#3b2916",  # wood, light to dark
    "k": "#1b1410", "l": "#2a1f17",  # openings
    "g": "#d9a441", "h": "#a87427",  # brass
    "p": "#e8dcc0", "q": "#c9b994", "r": "#8c7f66", "u": "#3f5f9e", "v": "#2c4474",  # the book
}
SIDE = """
edddddddddddddde
dccccccccccccccd
dcaaaabaaaaabaad
dbaabaaaaabaaaad
deeeeeeeeeeeeeed
dccccccccccccccd
dcaabaaaaaaabaad
dbaaaaabaaaaaaad
deeeeeeeeeeeeeed
dccccccccccccccd
dcaaaaabaaabaaad
dbabaaaaaaaaaaad
deeeeeeeeeeeeeed
dccccccccccccccd
dcaabaaaabaaaabd
edddddddddddddde
"""
FRONT = """
edddddddddddddde
dccccccccccccccd
dcghhhhhhhhhhgad
dbhkkkkkkkkkkhad
dchllllllllllhad
dbghhhhhhhhhhgad
dcaaaaaaaaaaabad
dbavvvvvvvvvvaad
dcauppppqpppuaad
dbauprrpqrrpuaad
dcauppppqpppuaad
dbauprrpqrrpuaad
dcauppppqpppuaad
dbavvvvvgvvvvaad
dcaaabaagaaaabad
edddddddddddddde
"""
TOP = """
edddddddddddddde
dcccccccccccccad
dcaaaaaaaaaaaaad
dcaghhhhhhhhgabd
dcahkkkkkkkkhaad
dcahkllllllkhaad
dbahklkkkklkhaad
dcahklkkkklkhaad
dcahklkkkklkhaad
dcahklkkkklkhabd
dbahkllllllkhaad
dcahkkkkkkkkhaad
dcaghhhhhhhhgaad
dcaaaabaaaaaabad
daabaaaaaabaaaad
edddddddddddddde
"""


def paint(name, rows):
    rows = rows.split()
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), name
    image = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            image.putpixel((x, y), tuple(int(COLORS[c][i:i + 2], 16) for i in (1, 3, 5)) + (255,))
    path = OUT / f"textures/block/{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


def write(path, data):
    path = OUT / path
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    paint("delivery_box_side", SIDE)
    paint("delivery_box_front", FRONT)
    paint("delivery_box_top", TOP)
    model = "barelyquesting:block/delivery_box"
    write("models/block/delivery_box.json", {"parent": "minecraft:block/orientable_with_bottom", "textures": {
        "front": model + "_front", "side": model + "_side", "top": model + "_top", "bottom": model + "_side"}})
    write("models/item/delivery_box.json", {"parent": model})
    write("items/delivery_box.json", {"model": {"type": "minecraft:model", "model": model}})
    write("blockstates/delivery_box.json", {"variants": {
        f"facing={d}": {"model": model, **({"y": y} if y else {})} for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
