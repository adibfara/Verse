import sys, importlib.util, argparse, json
from pathlib import Path
spec = importlib.util.spec_from_file_location("gen", r"G:\Projects\Kotlin\MDs\scripts\generate_lucide_icons.py")
gen = importlib.util.module_from_spec(spec); spec.loader.exec_module(gen)
base=Path(r"C:\Users\SNAKY\AppData\Local\Temp\opencode\lucide-gen")
tags=json.loads((base/"package/tags.json").read_text(encoding="utf-8"))
print("lucide tags count", len(tags))
# check selection coverage of filenames words? which icons our current 518 includes vs all
mine=Path(r"G:\Projects\Kotlin\MDs\shared\src\commonMain\kotlin\com\github\adibfara\verse\feature\icons\LucideIconData.kt").read_text(encoding="utf-8")
import re
chunks=re.findall(r'^\s*"((?:[^"\\]|\\.)*)",$', mine, re.M)
lines=[]
for c in chunks:
    lines.extend(json.loads('"'+c+'"').splitlines())
icon_lines=[l for l in lines if l.count('\t')==2]
selected={l.split('\t')[0] for l in icon_lines}
print("selected", len(selected))
for term in ["video","monitor-play","square-play","play","github","git-branch","at-sign","mail","headphones","tablet-smartphone","clapperboard","tv","film","book-open","notebook-pen","file-text"]:
    print(term, term in selected)
