"""Ugradi glave u template -> design/longcat.html. Pokreni: python3 design/src/build-preview.py"""
import base64
from pathlib import Path
src = Path(__file__).parent
out = src.parent
html = (src / "longcat.template.html").read_text()
for key, name in (("@I@", "irina"), ("@H@", "hani")):
    html = html.replace(key, "data:image/png;base64," + base64.b64encode((out / f"{name}.png").read_bytes()).decode())
(out / "longcat.html").write_text(html)
