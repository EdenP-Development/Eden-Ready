"""Fail closed when expected Gradle JUnit evidence is missing, skipped or failed."""
import pathlib
import sys
import xml.etree.ElementTree as ET

def main():
    directory = pathlib.Path(sys.argv[1])
    expected = int(sys.argv[2])
    reports = sorted(directory.rglob("TEST-*.xml"))
    totals = dict(tests=0, failures=0, errors=0, skipped=0)
    for path in reports:
        root = ET.parse(path).getroot()
        suites = [root] if root.tag == "testsuite" else list(root.findall("testsuite"))
        for suite in suites:
            for key in totals:
                totals[key] += int(suite.attrib.get(key, "0"))
    print(f"JUnit reports={len(reports)} {totals}", flush=True)
    if not reports or totals["tests"] < expected or any(totals[k] for k in ("failures", "errors", "skipped")):
        raise SystemExit("Test evidence missing or unsuccessful")
if __name__ == "__main__":
    main()
