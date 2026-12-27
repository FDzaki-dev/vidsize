#!/usr/bin/env python3
"""Daftar temuan per alat, lengkap dgn baris kode. Pemakaian: temuan.py panel|laporan. Selalu exit 0."""
import glob, html, json, os, re, sys
import xml.etree.ElementTree as ET

SRC = "app/src/main/java/com/example/videoresizer"
REP = "app/build/reports"
LIMIT = 100


def short(path):
    return re.sub(r"^.*com/example/videoresizer/", "", path or "?")


def code(path, line):
    try:
        with open(os.path.join(SRC, path), encoding="utf-8") as f:
            return f.read().split("\n")[int(line) - 1].strip()[:110] if int(line) > 0 else ""
    except (OSError, IndexError, ValueError):
        return ""  # baris sintetis/inline di luar berkas


def spotbugs():
    with open(f"{REP}/spotbugs/spotbugs.sarif", encoding="utf-8") as f:
        for run in json.load(f)["runs"]:
            for r in run.get("results", []):
                loc = r["locations"][0]["physicalLocation"]
                yield (r["ruleId"], short(loc["artifactLocation"]["uri"]),
                       loc.get("region", {}).get("startLine", 0), r.get("message", {}).get("text", ""))


def detekt(name):
    for f in ET.parse(f"{REP}/detekt/{name}.xml").getroot().iter("file"):
        for e in f.iter("error"):
            yield (e.get("source", "").replace("detekt.", ""), short(f.get("name")), e.get("line"), e.get("message"))


def lint():
    for i in ET.parse(f"{REP}/lint-results-debug.xml").getroot().iter("issue"):
        loc = i.find("location")
        loc = loc if loc is not None else {}
        yield (i.get("id"), short(loc.get("file")), loc.get("line", 0), i.get("message"))


def tests():
    for x in glob.glob("app/build/test-results/testReleaseUnitTest/*.xml"):
        for t in ET.parse(x).getroot().iter("testcase"):
            for bad in list(t.findall("failure")) + list(t.findall("error")):
                yield (t.get("name"), t.get("classname", "").split(".")[-1] + ".kt", 0, bad.get("message", ""))


def arch():
    with open(f"{REP}/archunit/archunit-report.txt", encoding="utf-8") as f:
        for line in f:
            if line.startswith("[") and not line.startswith("[PASS]"):
                yield ("ArchUnit", "-", 0, line.strip())


def kotlin():
    with open("kwarn.list", encoding="utf-8") as f:
        for line in f:
            m = re.match(r"w: (.+?\.kt):(\d+):\d+ (.*)", line.strip())
            if m:
                yield ("Kotlin", m.group(1), m.group(2), m.group(3))


def build():
    with open("gradle-build.log", encoding="utf-8", errors="replace") as f:
        for line in f:
            if line.startswith("e: "):
                m = re.match(r"e: (?:file://)?(.+?\.kt):(\d+):\d+ (.*)", line.strip())
                yield ("Kompilasi", short(m.group(1)), m.group(2), m.group(3)) if m else ("Kompilasi", "-", 0, line[3:].strip())


TOOLS = [("ArchUnit", arch), ("SpotBugs", spotbugs), ("detekt", lambda: detekt("detekt")),
         ("detektDebug", lambda: detekt("debug")), ("Lint", lint), ("Tes unit", tests),
         ("Peringatan Kotlin", kotlin), ("Build debug", build)]


def cell(text):
    return html.escape(str(text or ""), quote=False).replace("|", "&#124;").replace("`", "'").replace("\n", " ")


def main(mode):
    for name, reader in TOOLS:
        try:
            rows = list(reader())
        except Exception:  # laporan alat tak ada/rusak: status NOT VERIFIED sudah tampil di tabel
            continue
        if not rows:
            continue
        if mode == "panel":
            print(f"<details>\n<summary><b>🔴 {name}</b> · {len(rows)} temuan</summary>\n")
            print("| # | Lokasi | Aturan | Pesan | Kode |\n|--:|:--|:--|:--|:--|")
            for n, (rule, path, line, msg) in enumerate(rows[:LIMIT], 1):
                snippet = cell(code(path, line))
                print(f"| {n} | {cell(path)}:{line} | {cell(rule)} | {cell(msg)[:160]} | {f'`{snippet}`' if snippet else '-'} |")
            if len(rows) > LIMIT:
                print(f"\n{len(rows) - LIMIT} temuan lain ada di artifact laporan.")
            print("\n</details>\n")
        else:
            print(f"\n[{name}] {len(rows)} temuan")
            for rule, path, line, msg in rows:
                print(f"- {rule} @ {path}:{line} | {(msg or '')[:200]}")
                snippet = code(path, line)
                if snippet:
                    print(f"    > {snippet}")


main(sys.argv[1] if len(sys.argv) > 1 else "laporan")
