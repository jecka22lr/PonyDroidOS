#!/usr/bin/env python3
"""Check translations against the English texts: blanks, leftovers, completeness.

Usage: check_translations.py [folder] (default: the device tree)
"""
import collections
import os
import re
import sys
import xml.etree.ElementTree as ET

FORMAT = re.compile(r"%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[sdfgeExXc%]")


def placeholders(text):
    return sorted(FORMAT.findall(text or ""))


def load(path):
    strings = {}
    for element in ET.parse(path).getroot():
        if element.tag == "string":
            if element.get("translatable") != "false":
                strings[element.get("name")] = "".join(element.itertext())
        elif element.tag == "plurals":
            for item in element:
                strings[element.get("name") + ":" + item.get("quantity")] = "".join(item.itertext())
    return strings


def source_for(english, key):
    if key in english:
        return english[key]
    if ":" in key:
        return english.get(key.split(":", 1)[0] + ":other")
    return None


def main():
    root = os.path.expanduser(sys.argv[1] if len(sys.argv) > 1 else "~/crdroid/device/kyocera/kyf42")
    errors = 0
    done = collections.Counter()
    total = 0

    for directory, _, files in os.walk(root):
        if not directory.endswith("/res/values") or "PonyGpsTest" in directory:  # GPS Test isn't shipped
            continue
        for filename in files:
            if filename not in ("texts.xml", "pony_texts.xml", "strings.xml", "conky.xml") or "iconpacks" in directory or "/PonyLaunchers/" in directory and filename == "strings.xml":
                continue
            english = load(os.path.join(directory, filename))
            app = os.path.relpath(directory, root).removesuffix("/res/values")
            total += len(english)
            print(f"{app}: {len(english)} texts")

            for locale in sorted(os.listdir(os.path.join(directory, ".."))):
                if not locale.startswith("values-"):
                    continue
                path = os.path.join(directory, "..", locale, filename)
                if not os.path.exists(path):
                    continue
                translation = load(path)
                done[locale[7:]] += len(translation.keys() & english.keys())
                for key, text in translation.items():
                    source = source_for(english, key)
                    if source is None:
                        print(f"  {locale[7:]} {key}: no longer in the English")
                        errors += 1
                    elif placeholders(text) != placeholders(source):
                        print(f"  {locale[7:]} {key}: blanks {placeholders(text)} instead of {placeholders(source)}")
                        errors += 1

    print(f"{total} texts in English")
    for locale, count in done.most_common():
        print(f"{locale}: {count * 100 // total}%")
    print("all fine" if not errors else f"{errors} to fix")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
