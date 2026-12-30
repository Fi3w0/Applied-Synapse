#!/usr/bin/env python3
"""Makes the moving pictures of the store pages from the frames of `scripts/clienttest page_clips_blocks,page_clips_gear`,
and the still ones from the screenshots. Usage: scripts/page-media.py <folder with the frames>
Their edges fade into the page, whatever its colour, and the end of a clip fades into its start. Needs Pillow and img2webp."""
import subprocess
import sys
import tempfile
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

from PIL import Image

PAGE = Path(__file__).resolve().parent.parent / "assets/page"
FRAME_MS = 100
# name: frames in order, crop (left, top, width, height) of a 1920x1080 frame, width on disk, frames that blend at the loop,
# how far the edges fade, as a share of the height
CLIPS = {
    # Starts with the hologram open, so a still of it is not an empty terminal.
    "hologram": (["holo_01[2-9]", "holo_0[2-5]*", "holo_00*", "holo_01[01]"], (300, 60, 1280, 960), 720, 0, 0.09),
    "crops": (["crops_*"], (260, 80, 1520, 1000), 800, 6, 0.14),
    "plushies": (["plush_a*", "plush_b*", "plush_c*"], (380, 180, 1280, 800), 640, 0, 0.14),
    "wrench": (["wrench_*"], (1180, 600, 700, 480), 640, 0, 0.14),
    "ring-hud": (["visor_a*", "visor_b*"], (0, 0, 1920, 1080), 960, 8, 0.05),
}
STILLS = {"ring": 0.1, "security-station": 0.12, "stock-keeper": 0.035}


def feather(size, share):
    """An alpha mask: clear at the edge, solid after `share` of the shorter side, round in the corners."""
    width, height = size
    reach = max(1, round(min(size) * share))
    mask = Image.new("L", size)
    pixels = []
    for y in range(height):
        down = max(0, reach - min(y, height - 1 - y)) / reach
        for x in range(width):
            across = max(0, reach - min(x, width - 1 - x)) / reach
            near = max(0.0, 1 - (across * across + down * down) ** 0.5)
            pixels.append(round(255 * near * near * (3 - 2 * near)))
    mask.putdata(pixels)
    return mask


def clip(name, folder, work):
    patterns, (left, top, width, height), shown, blend, fade = CLIPS[name]
    files = [file for pattern in patterns for file in sorted(folder.glob(f"clip_{pattern}.png"))]
    if not files:
        sys.exit(f"no frames of {name} in {folder}")
    size = (shown, round(shown * height / width))
    frames = []
    for file in files:
        with Image.open(file) as image:
            if image.size != (1920, 1080):
                sys.exit(f"{file} is {image.size}, not 1920x1080")
            frames.append(image.convert("RGB").crop((left, top, left + width, top + height)).resize(size, Image.LANCZOS))
    if blend:
        # The last frames turn into the first ones, which then need not be shown again.
        for i in range(blend):
            frames[-blend + i] = Image.blend(frames[-blend + i], frames[i], (i + 1) / (blend + 1))
        frames = frames[blend:]
    mask = feather(size, fade)
    names = []
    for i, frame in enumerate(frames):
        frame.putalpha(mask)
        names.append(str(work / f"{name}_{i:03d}.png"))
        frame.save(names[-1])
    out = PAGE / f"{name}.webp"
    subprocess.run(["img2webp", "-loop", "0", "-lossy", "-q", "82", "-m", "6", "-d", str(FRAME_MS), *names, "-o", str(out)],
                   check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    print(f"{out.name}: {len(frames)} frames, {size[0]}x{size[1]}, {out.stat().st_size // 1024} KB")


def still(name):
    with Image.open(PAGE / f"{name}.jpg") as image:
        shown = image.convert("RGB")
    shown.putalpha(feather(shown.size, STILLS[name]))
    out = PAGE / f"{name}.webp"
    shown.save(out, quality=90, method=6)
    print(f"{out.name}: {shown.size[0]}x{shown.size[1]}, {out.stat().st_size // 1024} KB")


def main():
    folder = Path(sys.argv[1])
    with tempfile.TemporaryDirectory() as work:
        with ProcessPoolExecutor() as pool:
            jobs = [pool.submit(clip, name, folder, Path(work)) for name in CLIPS]
            jobs += [pool.submit(still, name) for name in STILLS]
            for job in jobs:
                job.result()


if __name__ == "__main__":
    main()
