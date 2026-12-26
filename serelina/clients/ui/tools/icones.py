#!/usr/bin/env python3
"""Convertit les icônes de design/assets/svg/icones/ en dessins vectoriels lisibles par Compose (format Android).

À relancer après avoir ajouté ou changé une icône : python3 serelina/clients/ui/tools/icones.py
Le nom de fichier perd son origine (lucide-chevron-left.svg, serelina-biberon.svg) : ic_chevron_left, ic_biberon.
"""
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[4]
SOURCE = ROOT / "design/assets/svg/icones"
TARGET = ROOT / "serelina/clients/ui/src/commonMain/composeResources/drawable"


def number(element, name):
    return float(element.get(name, "0"))


def text(value):
    return f"{value:.4f}".rstrip("0").rstrip(".")


def ellipse(cx, cy, rx, ry):
    return (f"M{text(cx - rx)} {text(cy)}a{text(rx)} {text(ry)} 0 1 0 {text(2 * rx)} 0"
            f"a{text(rx)} {text(ry)} 0 1 0 {text(-2 * rx)} 0z")


def rect(x, y, w, h, r):
    if r == 0:
        return f"M{text(x)} {text(y)}h{text(w)}v{text(h)}h{text(-w)}z"
    arc = f"a{text(r)} {text(r)} 0 0 1 "
    return (f"M{text(x + r)} {text(y)}h{text(w - 2 * r)}{arc}{text(r)} {text(r)}"
            f"v{text(h - 2 * r)}{arc}{text(-r)} {text(r)}h{text(2 * r - w)}{arc}{text(-r)} {text(-r)}"
            f"v{text(2 * r - h)}{arc}{text(r)} {text(-r)}z")


def path_of(element):
    kind = element.tag.split("}")[1]
    if kind == "path":
        return element.get("d")
    if kind == "circle":
        r = number(element, "r")
        return ellipse(number(element, "cx"), number(element, "cy"), r, r)
    if kind == "ellipse":
        return ellipse(*(number(element, n) for n in ("cx", "cy", "rx", "ry")))
    if kind == "rect":
        r = number(element, "rx") or number(element, "ry")
        return rect(*(number(element, n) for n in ("x", "y", "width", "height")), r)
    if kind == "line":
        return f"M{element.get('x1')} {element.get('y1')}L{element.get('x2')} {element.get('y2')}"
    if kind == "polyline":
        points = element.get("points").replace(",", " ").split()
        return "M" + "L".join(f"{x} {y}" for x, y in zip(points[::2], points[1::2]))
    raise SystemExit(f"Forme inconnue : {kind}")


for old in TARGET.glob("ic_*.xml"):  # une icône retirée ou renommée ne laisse pas l'ancienne
    old.unlink()
for svg in sorted(SOURCE.glob("*.svg")):
    root = ET.parse(svg).getroot()
    assert root.get("viewBox") == "0 0 24 24", svg.name
    name = "ic_" + svg.stem.split("-", 1)[1].replace("-", "_")
    paths = "\n".join(
        f'    <path android:pathData="{path_of(shape)}" android:strokeColor="#1A1D3A" android:strokeWidth="2"'
        ' android:strokeLineCap="round" android:strokeLineJoin="round" />'
        for shape in root
    )
    (TARGET / f"{name}.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        f"<!-- Fait par clients/ui/tools/icones.py depuis {svg.name}. -->\n"
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"'
        ' android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">\n'
        f"{paths}\n</vector>\n",
        encoding="utf-8",
    )
