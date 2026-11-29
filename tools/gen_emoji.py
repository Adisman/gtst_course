#!/usr/bin/env python3
"""Generate app/src/main/assets/emoji.txt from Unicode's emoji-test.txt.

Usage: python3 tools/gen_emoji.py path/to/emoji-test.txt > app/src/main/assets/emoji.txt

Source: https://github.com/unicode-org/unicodetools  (data/emoji/<version>/emoji-test.txt)
Unicode data files are provided under the Unicode License v3 (https://www.unicode.org/license.txt).

Output format:
  !version <n>
  @<group name>                 -- starts a category
  <emoji>[\t<variant> <variant>...]   -- skin-tone variants, if any
"""
import sys

SKIN = {chr(c) for c in range(0x1F3FB, 0x1F400)}


def main(path):
    version = "?"
    groups = {}          # group -> {base: [variants]}  (dicts keep insertion order)
    group = None
    with open(path, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if line.startswith("# Version:"):
                version = line.split(":", 1)[1].strip()
            elif line.startswith("# group:"):
                group = line.split(":", 1)[1].strip()
                if group != "Component":
                    groups.setdefault(group, {})
            elif line and not line.startswith("#") and group and group != "Component":
                codes, rest = line.split(";", 1)
                if rest.split("#", 1)[0].strip() != "fully-qualified":
                    continue
                emoji = "".join(chr(int(c, 16)) for c in codes.split())
                base = "".join(ch for ch in emoji if ch not in SKIN)
                entries = groups[group]
                if base != emoji and base in entries:
                    entries[base].append(emoji)
                else:
                    entries.setdefault(emoji, [])
    out = [f"!version {version}"]
    for g, entries in groups.items():
        out.append("@" + g)
        for base, variants in entries.items():
            out.append(base + ("\t" + " ".join(variants) if variants else ""))
    sys.stdout.write("\n".join(out) + "\n")


if __name__ == "__main__":
    main(sys.argv[1])
