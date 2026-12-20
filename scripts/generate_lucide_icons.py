#!/usr/bin/env python3
"""Generate the bundled Lucide icon catalog for Verse's icon picker and suggestions.

Inputs are pinned Lucide metadata:
  --tags-json     lucide-static/tags.json (flat icon name -> tags map)
  --svg-dir       lucide-static/icons (SVG path/shape data)
  --metadata-dir  lucide repository icons directory (per-icon categories JSON)
  --out           generated Kotlin source path

The generated source stores icon name metadata and path data separately from a
flat inverted keyword index (keyword -> icon names). Nothing is instantiated as
a Compose ImageVector until the icon is actually rendered.
"""

import argparse
import json
import re
import xml.etree.ElementTree as ET
from pathlib import Path

PREFERRED_PRIMARY_CATEGORIES = {
    "files",
    "time",
    "communication",
    "development",
    "finance",
    "food-beverage",
    "travel",
}

CURATED_ICONS = {
    "activity",
    "aperture",
    "archive",
    "award",
    "banknote",
    "book",
    "book-open",
    "bookmark",
    "brain",
    "briefcase",
    "bug",
    "bus",
    "calendar",
    "calendar-clock",
    "calendar-days",
    "camera",
    "car",
    "chef-hat",
    "clipboard-list",
    "clock",
    "cloud",
    "cloud-rain",
    "code",
    "coffee",
    "compass",
    "contact",
    "credit-card",
    "database",
    "dumbbell",
    "file",
    "file-check",
    "file-code",
    "file-image",
    "file-music",
    "file-plus",
    "file-search",
    "file-text",
    "files",
    "film",
    "flag",
    "flame",
    "flower",
    "folder",
    "folder-kanban",
    "folder-open",
    "footprints",
    "gift",
    "globe",
    "graduation-cap",
    "hammer",
    "headphones",
    "heart",
    "heart-pulse",
    "highlighter",
    "house",
    "image",
    "images",
    "inbox",
    "kanban",
    "key",
    "leaf",
    "library",
    "lightbulb",
    "list",
    "list-checks",
    "list-todo",
    "lock",
    "luggage",
    "mail",
    "map",
    "map-pin",
    "medal",
    "message-circle",
    "mic",
    "moon",
    "mountain",
    "notebook-pen",
    "package",
    "pen-line",
    "pencil",
    "phone",
    "pill",
    "plane",
    "presentation",
    "quote",
    "receipt",
    "rocket",
    "route",
    "ruler",
    "school",
    "scissors",
    "send",
    "server",
    "settings",
    "shield",
    "ship",
    "shopping-bag",
    "shopping-cart",
    "sliders-horizontal",
    "snowflake",
    "sparkles",
    "star",
    "stethoscope",
    "sticky-note",
    "store",
    "sun",
    "syringe",
    "tag",
    "target",
    "terminal",
    "thermometer",
    "ticket",
    "train-front",
    "trash",
    "tree-pine",
    "trophy",
    "type",
    "umbrella",
    "user",
    "user-round",
    "users",
    "utensils",
    "video",
    "wallet",
    "wrench",
}

WORD_RE = re.compile(r"[a-z0-9]+")


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser()
    parser.add_argument("--tags-json", required=True, type=Path)
    parser.add_argument("--svg-dir", required=True, type=Path)
    parser.add_argument("--metadata-dir", required=True, type=Path)
    parser.add_argument("--out", required=True, type=Path)
    return parser.parse_args()


def resolve_categories(
    name: str,
    metadata: dict[str, dict],
    cache: dict[str, list[str]],
    stack: set[str] | None = None,
) -> list[str]:
    if name in cache:
        return cache[name]
    if stack is None:
        stack = set()
    if name in stack or name not in metadata:
        return []
    stack.add(name)
    result: list[str] = []
    for category in metadata[name].get("categories", []):
        if category.startswith("$extends:"):
            inherited = resolve_categories(category.split(":", 1)[1], metadata, cache, stack)
            for entry in inherited:
                if entry not in result:
                    result.append(entry)
        elif not category.startswith("$") and category not in result:
            result.append(category)
    stack.remove(name)
    cache[name] = result
    return result


def fmt(value: float) -> str:
    return f"{value:g}"


def number(attrs: dict[str, str], key: str, default: float = 0.0) -> float:
    raw = attrs.get(key)
    return float(raw) if raw is not None else default


def svg_element_to_path(tag: str, attrs: dict[str, str]) -> str | None:
    if tag == "path":
        data = attrs.get("d")
        return data.strip() if data else None
    if tag == "circle":
        cx = number(attrs, "cx")
        cy = number(attrs, "cy")
        r = number(attrs, "r")
        return (
            f"M {fmt(cx - r)} {fmt(cy)} "
            f"A {fmt(r)} {fmt(r)} 0 1 1 {fmt(cx + r)} {fmt(cy)} "
            f"A {fmt(r)} {fmt(r)} 0 1 1 {fmt(cx - r)} {fmt(cy)} Z"
        )
    if tag == "ellipse":
        cx = number(attrs, "cx")
        cy = number(attrs, "cy")
        rx = number(attrs, "rx")
        ry = number(attrs, "ry")
        return (
            f"M {fmt(cx - rx)} {fmt(cy)} "
            f"A {fmt(rx)} {fmt(ry)} 0 1 1 {fmt(cx + rx)} {fmt(cy)} "
            f"A {fmt(rx)} {fmt(ry)} 0 1 1 {fmt(cx - rx)} {fmt(cy)} Z"
        )
    if tag == "line":
        return (
            f"M {fmt(number(attrs, 'x1'))} {fmt(number(attrs, 'y1'))} "
            f"L {fmt(number(attrs, 'x2'))} {fmt(number(attrs, 'y2'))}"
        )
    if tag == "rect":
        x = number(attrs, "x")
        y = number(attrs, "y")
        w = number(attrs, "width")
        h = number(attrs, "height")
        rx = number(attrs, "rx", number(attrs, "ry", 0.0))
        ry = number(attrs, "ry", number(attrs, "rx", 0.0))
        rx = min(rx, w / 2)
        ry = min(ry, h / 2)
        if rx <= 0 or ry <= 0:
            return f"M {fmt(x)} {fmt(y)} H {fmt(x + w)} V {fmt(y + h)} H {fmt(x)} Z"
        return (
            f"M {fmt(x + rx)} {fmt(y)} "
            f"H {fmt(x + w - rx)} "
            f"A {fmt(rx)} {fmt(ry)} 0 0 1 {fmt(x + w)} {fmt(y + ry)} "
            f"V {fmt(y + h - ry)} "
            f"A {fmt(rx)} {fmt(ry)} 0 0 1 {fmt(x + w - rx)} {fmt(y + h)} "
            f"H {fmt(x + rx)} "
            f"A {fmt(rx)} {fmt(ry)} 0 0 1 {fmt(x)} {fmt(y + h - ry)} "
            f"V {fmt(y + ry)} "
            f"A {fmt(rx)} {fmt(ry)} 0 0 1 {fmt(x + rx)} {fmt(y)} Z"
        )
    if tag in {"polyline", "polygon"}:
        points = [float(value) for value in re.split(r"[\s,]+", attrs.get("points", "").strip()) if value]
        if len(points) < 4:
            return None
        commands = [f"M {fmt(points[0])} {fmt(points[1])}"]
        for index in range(2, len(points) - 1, 2):
            commands.append(f"L {fmt(points[index])} {fmt(points[index + 1])}")
        if tag == "polygon":
            commands.append("Z")
        return " ".join(commands)
    return None


def extract_svg_paths(svg_path: Path) -> list[str]:
    root = ET.parse(svg_path).getroot()
    paths: list[str] = []
    for element in root.iter():
        tag = element.tag.rsplit("}", 1)[-1]
        converted = svg_element_to_path(tag, element.attrib)
        if converted:
            paths.append(converted)
    return paths


def normalized_keywords(values: list[str]) -> list[str]:
    keywords: list[str] = []
    for value in values:
        for word in WORD_RE.findall(value.lower()):
            if len(word) < 2 or word.isdigit():
                continue
            if word not in keywords:
                keywords.append(word)
    return keywords


def kotlin_literal(value: str) -> str:
    encoded = json.dumps(value, ensure_ascii=False)
    return encoded.replace("$", "\\$")


def chunk_lines(lines: list[str], max_chars: int = 28000) -> list[str]:
    chunks: list[str] = []
    current: list[str] = []
    current_size = 0
    for line in lines:
        addition = len(line) + 1
        if current and current_size + addition > max_chars:
            chunks.append("\n".join(current) + "\n")
            current = []
            current_size = 0
        current.append(line)
        current_size += addition
    if current:
        chunks.append("\n".join(current) + "\n")
    return chunks


def render_chunks(chunks: list[str], indent: str = "        ") -> str:
    return "\n".join(f"{indent}{kotlin_literal(chunk)}," for chunk in chunks)


def main() -> None:
    args = parse_args()
    tags: dict[str, list[str]] = json.loads(args.tags_json.read_text(encoding="utf-8"))
    metadata: dict[str, dict] = {}
    for metadata_file in sorted(args.metadata_dir.glob("*.json")):
        metadata[metadata_file.stem] = json.loads(metadata_file.read_text(encoding="utf-8"))

    category_cache: dict[str, list[str]] = {}
    categories_by_icon = {
        name: resolve_categories(name, metadata, category_cache)
        for name in metadata
    }

    selected = {
        name
        for name, categories in categories_by_icon.items()
        if name in CURATED_ICONS
        or (categories and categories[0] in PREFERRED_PRIMARY_CATEGORIES)
    }

    missing_curated = sorted(name for name in CURATED_ICONS if name not in tags)
    if missing_curated:
        raise SystemExit(f"Curated icons missing from Lucide tags: {missing_curated}")

    selected = sorted(name for name in selected if name in tags)
    icon_lines: list[str] = []
    keyword_to_icons: dict[str, set[str]] = {}

    for name in selected:
        svg_path = args.svg_dir / f"{name}.svg"
        if not svg_path.is_file():
            continue
        paths = extract_svg_paths(svg_path)
        if not paths:
            continue
        categories = categories_by_icon.get(name, [])
        icon_lines.append(
            "\t".join(
                [
                    name,
                    ",".join(categories),
                    ";".join(paths),
                ]
            )
        )
        name_words = normalized_keywords(name.split("-"))
        tag_words = normalized_keywords(tags.get(name, []))
        for keyword in name_words + tag_words:
            keyword_to_icons.setdefault(keyword, set()).add(name)

    keyword_lines = [
        "\t".join([keyword, ",".join(sorted(icons))])
        for keyword, icons in sorted(keyword_to_icons.items())
    ]

    output = [
        "package com.github.adibfara.verse.feature.icons",
        "",
        "internal object LucideIconData {",
        "    val iconChunks: List<String> = listOf(",
        render_chunks(chunk_lines(icon_lines)),
        "    )",
        "",
        "    val keywordChunks: List<String> = listOf(",
        render_chunks(chunk_lines(keyword_lines)),
        "    )",
        "}",
        "",
    ]
    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_text("\n".join(output), encoding="utf-8", newline="\n")
    print(
        f"Wrote {len(icon_lines)} icons and {len(keyword_lines)} keywords to {args.out}"
    )


if __name__ == "__main__":
    main()
