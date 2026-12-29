"""Draws eOr's own system icons and writes them as the app's ic_sys_*.png files.

    pip install shapely pillow
    python3 tools/system-icons/render.py --chrome "/path/to/chrome" [icon ...]
"""
import argparse, pathlib, subprocess, tempfile
from PIL import Image
from icons import I

OUT = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/res/drawable-nodpi"

def trim(image):
    """Cuts the empty edges, keeping all of the soft shadow."""
    return image.crop(image.getchannel("A").point(lambda a: 255 if a > 2 else 0).getbbox())

if __name__ == "__main__":
    args = argparse.ArgumentParser()
    args.add_argument("--chrome", required=True)
    args.add_argument("icons", nargs="*", default=None)
    args = args.parse_args()
    names = args.icons or list(I)
    # One tall page holds every icon, so the browser starts only once.
    with tempfile.TemporaryDirectory() as tmp:
        page, shot = pathlib.Path(tmp, "icons.html"), pathlib.Path(tmp, "icons.png")
        page.write_text("<style>body{margin:0}img{display:block;width:600px;height:600px}</style>"
                        + "".join(f'<img src="{n}.svg">' for n in names))
        for name in names:
            pathlib.Path(tmp, f"{name}.svg").write_text(I[name]().svg())
        # Chrome can report an error after a good screenshot, so the picture itself is what counts.
        run = subprocess.run([args.chrome, "--headless=new", "--no-first-run", "--hide-scrollbars",
                              f"--user-data-dir={tmp}/profile", "--default-background-color=00000000",
                              "--force-device-scale-factor=1", f"--window-size=600,{600 * len(names)}",
                              f"--screenshot={shot}", page.as_uri()], capture_output=True, text=True)
        if not shot.exists():
            raise SystemExit(run.stderr)
        sheet = Image.open(shot).convert("RGBA")
        for i, name in enumerate(names):
            trim(sheet.crop((0, 600 * i, 600, 600 * (i + 1)))).save(OUT / f"ic_sys_{name}.png", optimize=True)
