#!/usr/bin/env python3

from pathlib import Path
from collections import Counter
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[3]
FILENAME = "physical_battery_strings.xml"

errors = []

def fail(message):
    errors.append(message)
    print(f"[FAIL] {message}")

def load_resources(locale):
    path = ROOT / "res" / locale / FILENAME
    resources = {}

    try:
        root = ET.parse(path).getroot()
    except (OSError, ET.ParseError) as exc:
        fail(f"{locale}: {exc}")
        return resources

    if root.tag != "resources":
        fail(f"{locale}: invalid root element")

    for node in root.findall("string"):
        name = node.get("name")
        value = "".join(node.itertext()).strip()

        if not name:
            fail(f"{locale}: missing resource name")
            continue

        if name in resources:
            fail(f"{locale}: duplicate resource {name}")

        if not value:
            fail(f"{locale}: empty resource {name}")

        resources[name] = value

    if not resources:
        fail(f"{locale}: no string resources")

    return resources

def placeholders(value):
    return Counter(re.findall(
        r"%(?:\d+\$)?[a-zA-Z]",
        value.replace("%%", "")
    ))

en = load_resources("values")
pl = load_resources("values-pl")

for key in sorted(en.keys() - pl.keys()):
    fail(f"Missing Polish translation: {key}")

for key in sorted(pl.keys() - en.keys()):
    fail(f"Missing English resource: {key}")

for key in sorted(en.keys() & pl.keys()):
    if placeholders(en[key]) != placeholders(pl[key]):
        fail(f"Placeholder mismatch: {key}")
    elif en[key] and pl[key]:
        print(f"[PASS] {key}")

references = set()

source_dir = ROOT / "src/com/android/settings/fuelgauge"

for path in source_dir.rglob("PhysicalBattery*.java"):
    references.update(re.findall(
        r"R\.string\.(physical_batter(?:y|ies)_[a-zA-Z0-9_]+)",
        path.read_text(encoding="utf-8")
    ))

if not references:
    fail("No battery resource references found")

for key in sorted(references):
    if key not in en or key not in pl:
        fail(f"Missing referenced resource: {key}")

print()
print(f"English resources: {len(en)}")
print(f"Polish resources: {len(pl)}")
print(f"Referenced resources: {len(references)}")
print(f"Errors: {len(errors)}")

if errors:
    sys.exit(1)

print("[PASS] Translation audit")
