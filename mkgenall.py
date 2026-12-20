from pathlib import Path
src=Path(r"G:\Projects\Kotlin\MDs\scripts\generate_lucide_icons.py").read_text(encoding="utf-8")
old="""    selected = {
        name
        for name, categories in categories_by_icon.items()
        if name in CURATED_ICONS
        or (categories and categories[0] in PREFERRED_PRIMARY_CATEGORIES)
    }"""
new="    selected = set(tags)"
assert old in src
src=src.replace(old,new)
Path("gen_all.py").write_text(src,encoding="utf-8")
