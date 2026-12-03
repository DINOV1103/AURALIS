#!/usr/bin/env python3
"""uiautomator dump ichidan matn yoki content-desc bo'yicha element markazini topadi (smoke test uchun)."""
import re
import sys
import xml.etree.ElementTree as ET


def main() -> None:
    path, query = sys.argv[1], sys.argv[2]
    try:
        root = ET.parse(path).getroot()
    except Exception:
        return
    exact, partial = [], []
    for n in root.iter("node"):
        t = n.get("text", "") or ""
        d = n.get("content-desc", "") or ""
        if query in (t, d):
            exact.append(n)
        elif query.lower() in t.lower() or query.lower() in d.lower():
            partial.append(n)
    for n in exact + partial:
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            if x2 > x1 and y2 > y1:
                print(f"{(x1 + x2) // 2} {(y1 + y2) // 2}")
                return


if __name__ == "__main__":
    main()
