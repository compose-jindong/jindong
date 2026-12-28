#!/usr/bin/env python3
"""Cuts headline-ko.woff2 out of Pretendard. See README.md in this directory."""
import re
import sys
from pathlib import Path

from fontTools import subset

HERE = Path(__file__).resolve().parent
SITE = HERE.parents[1]

text = "".join((SITE / path).read_text() for path in ("lib/home-copy.ts", "lib/tagline.json", "lib/recipes.ts"))
for page in (SITE / "content/docs").glob("**/*.ko.mdx"):
    text += "".join(re.findall(r"^(?:title:|#+ ).*$", page.read_text(), re.M))
letters = "".join(sorted({c for c in text if "가" <= c <= "힣"}))

subset.main([sys.argv[1], f"--text={letters} ‘’“”…", "--flavor=woff2", "--layout-features=kern", "--name-IDs=0,13,14", f"--output-file={HERE / 'headline-ko.woff2'}"])
print(f"{len(letters)} letters, {(HERE / 'headline-ko.woff2').stat().st_size // 1024} KB")
