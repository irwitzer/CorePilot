"""Bundle the offline interface into one portable HTML file without a build chain."""

import argparse
import base64
from pathlib import Path

SOURCE = Path(__file__).resolve().parents[1] / "interface"


def bundle():
    def read(name):
        return (SOURCE / name).read_text(encoding="utf-8")

    html = read("index.html")
    css = read("style.css")
    name = "Sport-X20-Graphit.webp"
    encoded = base64.b64encode((SOURCE / name).read_bytes()).decode("ascii")
    # Keep one image reference even when several device thumbnails are on screen.
    script = read("app.js").replace(
        repr(name),
        "URL.createObjectURL(new Blob([Uint8Array.from(atob('" + encoded +
        "'), c => c.charCodeAt(0))], {type:'image/webp'}))",
    )
    if name in script or encoded not in script:
        raise ValueError("Check the product image reference")
    for marker, replacement in (
        ('<link rel="stylesheet" href="style.css" />', f"<style>{css}</style>"),
        ('<script src="presets.js"></script>', f"<script>{read('presets.js')}</script>"),
        ('<script src="app.js"></script>', f"<script>{script}</script>"),
    ):
        if html.count(marker) != 1:
            raise ValueError(f"Check the template for {marker}")
        html = html.replace(marker, replacement)
    return html


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    destination = parser.parse_args().output
    if destination.suffix.lower() != ".html":
        parser.error("Choose an HTML file")
    data = bundle()
    with destination.open("x", encoding="utf-8", newline="\n") as output:
        output.write(data)
