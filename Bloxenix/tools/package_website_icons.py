#!/usr/bin/env python3
"""Build the Netlify import ZIP (bloxenix.zip) from the self-contained Bloxenix/web folder.

The ZIP root is the content of Bloxenix/web, so it can be imported into Netlify as-is.
If TURNSTILE_SITE_KEY is set in the environment, the public key is injected into the
ZIP copy of index.html (the repository copy keeps the placeholder).
"""
import os
from pathlib import Path
import re
import tempfile
import xml.etree.ElementTree as ET
import zipfile

BASE = Path(__file__).resolve().parents[1]
RES = BASE / "app" / "src" / "main" / "res"
WEB = BASE / "web"
ZIP_PATH = BASE / "bloxenix.zip"
WEB_ICON = WEB / "assets" / "icons" / "ic_launcher.svg"
OLD_WEB_ICON = WEB / "assets" / "icons" / "ic_launcher.webp"
SKIP_DIRS = {"node_modules", ".netlify"}
TURNSTILE_DECL = re.compile(r"const TURNSTILE_SITE_KEY = ['\"][^'\"]*['\"];")
ANDROID_NS = "{http://schemas.android.com/apk/res/android}"
SUPPORTED = {".xml", ".png", ".webp", ".jpg", ".jpeg", ".svg"}


def android_attr(node, name, default=None):
    return node.attrib.get(ANDROID_NS + name, default)


def svg_color(value):
    if not value:
        return None, None
    if value.startswith("#") and len(value) == 9:
        return "#" + value[3:], str(round(int(value[1:3], 16) / 255, 4))
    if value.startswith("#") and len(value) in (4, 7):
        return value, None
    return "currentColor", None


def render_vector_node(node):
    tag = node.tag.rsplit("}", 1)[-1]
    if tag == "path":
        data = android_attr(node, "pathData", "")
        if not data:
            return ""
        attrs = [f'd="{data}"']
        fill, fill_alpha = svg_color(android_attr(node, "fillColor"))
        stroke, stroke_alpha = svg_color(android_attr(node, "strokeColor"))
        if fill is None:
            fill = "none" if stroke else "currentColor"
        attrs.append(f'fill="{fill}"')
        if fill_alpha:
            attrs.append(f'fill-opacity="{fill_alpha}"')
        if stroke:
            attrs.append(f'stroke="{stroke}"')
            if stroke_alpha:
                attrs.append(f'stroke-opacity="{stroke_alpha}"')
            width = android_attr(node, "strokeWidth")
            if width:
                attrs.append(f'stroke-width="{width}"')
            cap = android_attr(node, "strokeLineCap")
            join = android_attr(node, "strokeLineJoin")
            if cap:
                attrs.append(f'stroke-linecap="{cap}"')
            if join:
                attrs.append(f'stroke-linejoin="{join}"')
        if android_attr(node, "fillType") == "evenOdd":
            attrs.append('fill-rule="evenodd"')
        return "<path " + " ".join(attrs) + "/>"
    if tag == "group":
        sx = float(android_attr(node, "scaleX", "1"))
        sy = float(android_attr(node, "scaleY", "1"))
        px = float(android_attr(node, "pivotX", "0"))
        py = float(android_attr(node, "pivotY", "0"))
        tx = float(android_attr(node, "translateX", "0"))
        ty = float(android_attr(node, "translateY", "0"))
        rotation = float(android_attr(node, "rotation", "0"))
        transforms = []
        if rotation:
            transforms.append(f"rotate({rotation} {px} {py})")
        if sx != 1 or sy != 1:
            transforms.append(f"translate({px} {py}) scale({sx} {sy}) translate({-px} {-py})")
        if tx or ty:
            transforms.append(f"translate({tx} {ty})")
        inner = "".join(render_vector_node(child) for child in node)
        return f'<g transform="{" ".join(transforms)}">{inner}</g>' if transforms else f"<g>{inner}</g>"
    return "".join(render_vector_node(child) for child in node)


def vector_to_svg(source):
    try:
        root = ET.parse(source).getroot()
    except ET.ParseError:
        return None
    if root.tag.rsplit("}", 1)[-1] != "vector":
        return None
    width = android_attr(root, "viewportWidth", "24")
    height = android_attr(root, "viewportHeight", "24")
    body = "".join(render_vector_node(child) for child in root)
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" '
        f'viewBox="0 0 {width} {height}">{body}</svg>\n'
    ).encode("utf-8")


def build_launcher_svg(source):
    try:
        root = ET.parse(source).getroot()
    except ET.ParseError as error:
        raise SystemExit(f"Could not parse launcher vector {source}: {error}")
    if root.tag.rsplit("}", 1)[-1] != "vector":
        raise SystemExit(f"Launcher foreground is not an Android vector: {source}")
    width = android_attr(root, "viewportWidth", "108")
    height = android_attr(root, "viewportHeight", "108")
    body = "".join(render_vector_node(child) for child in root)
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" '
        f'viewBox="0 0 {width} {height}">'
        f'<rect width="{width}" height="{height}" fill="#262626"/>'
        f'{body}</svg>\\n'
    ).encode("utf-8")


def main():
    if not ZIP_PATH.exists():
        raise SystemExit(f"Website ZIP not found: {ZIP_PATH}")
    source_icon = RES / "drawable" / "ic_launcher_foreground_red.xml"
    if not source_icon.exists():
        raise SystemExit(f"Main launcher icon not found: {source_icon}")
    WEB_ICON.parent.mkdir(parents=True, exist_ok=True)
    WEB_ICON.write_bytes(build_launcher_svg(source_icon))
    if OLD_WEB_ICON.exists():
        OLD_WEB_ICON.unlink()

    icon_files = []
    drawable = RES / "drawable"
    if drawable.exists():
        icon_files.extend(p for p in drawable.glob("ic_*") if p.is_file() and p.suffix.lower() in SUPPORTED)
    for folder in sorted(RES.glob("mipmap-*")):
        icon_files.extend(p for p in folder.glob("ic_launcher*") if p.is_file() and p.suffix.lower() in SUPPORTED)
    icon_files = sorted(set(icon_files))

    entries = {}
    for path in sorted(WEB.rglob("*")):
        if not path.is_file():
            continue
        relative = path.relative_to(WEB)
        if any(part in SKIP_DIRS for part in relative.parts) or path.name == ".DS_Store":
            continue
        entries[relative.as_posix()] = path.read_bytes()

    site_key = os.environ.get("TURNSTILE_SITE_KEY", "").strip()
    if site_key:
        if not re.fullmatch(r"[A-Za-z0-9_-]{10,}", site_key):
            raise SystemExit("TURNSTILE_SITE_KEY has an unexpected format.")
        html = entries["index.html"].decode("utf-8")
        if not TURNSTILE_DECL.search(html):
            raise SystemExit("TURNSTILE_SITE_KEY declaration not found in web/index.html.")
        entries["index.html"] = TURNSTILE_DECL.sub(
            lambda _m: "const TURNSTILE_SITE_KEY = " + repr(site_key) + ";", html).encode("utf-8")
        print("Injected the public Turnstile site key into the ZIP copy of index.html.")
    else:
        print("TURNSTILE_SITE_KEY is not set: index.html in the ZIP keeps the placeholder.")

    entries.pop("assets/icons/ic_launcher.webp", None)
    entries["assets/icons/ic_launcher.svg"] = WEB_ICON.read_bytes()
    for source in icon_files:
        relative = source.relative_to(RES).as_posix()
        archive_path = f"assets/icons/android/{relative}"
        entries[archive_path] = source.read_bytes()
        if source.parent.name == "drawable" and source.suffix.lower() == ".xml":
            svg = vector_to_svg(source)
            if svg:
                entries[f"assets/icons/svg/{source.stem}.svg"] = svg

    with tempfile.NamedTemporaryFile(dir=ZIP_PATH.parent, suffix=".zip", delete=False) as temp:
        temp_path = Path(temp.name)
    try:
        with zipfile.ZipFile(temp_path, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
            for name in sorted(entries):
                archive.writestr(name, entries[name])
        temp_path.replace(ZIP_PATH)
    finally:
        if temp_path.exists():
            temp_path.unlink()

    print(f"Packaged {len(icon_files)} Android icon source files and "
          f"{sum(1 for name in entries if name.startswith('assets/icons/svg/'))} SVG icons.")
    print(f"Updated {ZIP_PATH.name} ({ZIP_PATH.stat().st_size} bytes).")
    print(f"Generated website icon: {WEB_ICON.relative_to(BASE)}")


if __name__ == "__main__":
    main()
