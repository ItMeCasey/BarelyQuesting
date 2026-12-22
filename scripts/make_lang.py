"""Writes the interface's English to en_us.json from the Tr.t("...") calls in the code. --check only reports a difference."""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "common/src/main/java/com/itmecasey/barelyquesting"
LANG = ROOT / "common/src/main/resources/assets/barelyquesting/lang/en_us.json"
PREFIX = "barelyquesting.ui."
TEXT = r'"((?:[^"\\]|\\.)+)"'


def key(english):
    return PREFIX + re.sub(r"[^a-z0-9]+", "_", english.lower().replace("%s", "x").replace("?", " question").replace("+", "plus ")).strip("_")


def found():
    out = set()
    for path in sorted(SRC.rglob("*.java")):
        code = path.read_text(encoding="utf-8")
        for call in re.finditer(r"Tr\.t\((.*)", code):
            head = call.group(1)
            first = re.match(TEXT, head)
            if first:
                out.add(first.group(1))
            elif re.match(r"t\.bool\(", head):
                out.update(re.findall(r'[?:] ' + TEXT, head))
        shown = re.search(r"SHOWN = (.*?);", code, re.S)
        if shown:
            out.update(re.findall(TEXT, shown.group(1)))
        # lines the server writes
        for line in re.findall(r'result\(\w+, "\w+", (.*)\);', code) + re.findall(r'\.toast\([^,]+, (.*)\);', code):
            out.update(t.rstrip(": ") for t in re.findall(TEXT, line) if t[0].isupper() and t != "Claimed ")
    out.update(("Claimed %s reward", "Claimed %s rewards"))
    return {t.replace('\\"', '"') for t in out}


def main():
    lang = json.loads(LANG.read_text(encoding="utf-8"))
    fresh = {k: v for k, v in lang.items() if not k.startswith(PREFIX)}
    seen = {}
    for text in sorted(found()):
        k = key(text)
        if seen.setdefault(k, text) != text:
            sys.exit(f"two texts share {k}: {seen[k]!r} and {text!r}")
        fresh[k] = text
    if "--check" in sys.argv:
        if fresh != lang:
            sys.exit("en_us.json is out of date: run python scripts/make_lang.py")
        print("lang ok:", len(seen), "interface texts")
        return
    LANG.write_text(json.dumps(fresh, indent=2, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")
    print(len(seen), "interface texts written")


main()
