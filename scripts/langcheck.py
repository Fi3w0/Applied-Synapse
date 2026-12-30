#!/usr/bin/env python3
"""langcheck: every translation matches en_us.

For each lang/<code>.json next to en_us.json:
  - the same keys as en_us, no more, no fewer
  - each value uses the same format arguments as the English one (%s, %d, %1$s, ...);
    a translation may reorder them with positional specifiers
  - no em dashes
For each translated guide folder ae2guide/_<code>/:
  - every page has an English page at the same path, and every English page is translated

  python3 scripts/langcheck.py    exit 1 on any mismatch
Python 3.8+, no dependencies.
"""
import json
import os
import re
import sys

TARGET = sys.argv[1] if len(sys.argv) > 1 else "26.1.2"
ASSETS = f"common-{TARGET}/src/main/resources/assets/applied_synapse"
LANG = os.path.join(ASSETS, "lang")
GUIDE = os.path.join(ASSETS, "ae2guide")
SPEC = re.compile(r"%(?:(\d+)\$)?[-#+ 0,(]*\d*(?:\.\d+)?([a-zA-Z%])")
EM_DASH = "\u2014"


def arguments(text):
    """The (argument number, conversion) pairs a format string uses, as a set."""
    used, next_index = set(), 1
    for match in SPEC.finditer(text):
        position, conversion = match.group(1), match.group(2)
        if conversion in "%n":
            continue
        if position:
            index = int(position)
        else:
            index = next_index
            next_index += 1
        used.add((index, conversion.lower()))
    return used


def load(path):
    with open(path, encoding="utf-8") as handle:
        return json.load(handle)


def check_lang(code, english, problems):
    other = load(os.path.join(LANG, code + ".json"))
    for key in sorted(english.keys() - other.keys()):
        problems.append(f"{code}: missing key {key}")
    for key in sorted(other.keys() - english.keys()):
        problems.append(f"{code}: extra key {key}")
    for key in sorted(english.keys() & other.keys()):
        if arguments(english[key]) != arguments(other[key]):
            problems.append(f"{code}: {key} format differs: {english[key]!r} vs {other[key]!r}")
        if EM_DASH in other[key]:
            problems.append(f"{code}: {key} has an em dash")


def pages(root):
    found = set()
    for folder, dirs, files in os.walk(root):
        rel_folder = os.path.relpath(folder, root)
        if rel_folder == ".":
            dirs[:] = [d for d in dirs if not d.startswith("_")]
        for name in files:
            if name.endswith(".md"):
                found.add(os.path.normpath(os.path.join(rel_folder, name)))
    return found


def check_guide(problems):
    if not os.path.isdir(GUIDE):
        return
    english = pages(GUIDE)
    for entry in sorted(os.listdir(GUIDE)):
        folder = os.path.join(GUIDE, entry)
        if not (entry.startswith("_") and os.path.isdir(folder)):
            continue
        translated = pages(folder)
        for page in sorted(translated - english):
            problems.append(f"guide {entry}: {page} has no English page")
        for page in sorted(english - translated):
            problems.append(f"guide {entry}: {page} is not translated")
        for page in sorted(translated):
            with open(os.path.join(folder, page), encoding="utf-8") as handle:
                if EM_DASH in handle.read():
                    problems.append(f"guide {entry}: {page} has an em dash")


def main():
    os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
    english = load(os.path.join(LANG, "en_us.json"))
    problems = []
    for name in sorted(os.listdir(LANG)):
        if name.endswith(".json") and name != "en_us.json":
            check_lang(name[:-5], english, problems)
    check_guide(problems)
    for problem in problems:
        print("langcheck: " + problem)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
