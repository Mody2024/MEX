#!/usr/bin/env python3
"""Summarise the JUnit results produced by `gradlew test` and fail loudly if they are not
actually there.

`gradlew build` already fails on a failing test, but a misconfigured test task can also
succeed by running *nothing*. This script refuses to accept an empty run: the release must
be backed by executed tests, not by a green task.
"""
import glob
import os
import sys
import xml.etree.ElementTree as ET

RESULTS = "build/test-results/test"


def main():
    files = sorted(glob.glob(os.path.join(RESULTS, "TEST-*.xml")))
    if not files:
        print(f"FAIL: no JUnit XML found under {RESULTS} - the test task ran nothing")
        return 1

    tests = failures = errors = skipped = 0
    print(f"{'suite':52} {'tests':>6} {'fail':>5} {'err':>5} {'skip':>5}")
    for path in files:
        try:
            root = ET.parse(path).getroot()
        except ET.ParseError as exc:
            print(f"FAIL: cannot parse {path}: {exc}")
            return 1
        suite_tests = int(root.get("tests", 0))
        suite_failures = int(root.get("failures", 0))
        suite_errors = int(root.get("errors", 0))
        suite_skipped = int(root.get("skipped", 0))
        tests += suite_tests
        failures += suite_failures
        errors += suite_errors
        skipped += suite_skipped
        name = root.get("name", os.path.basename(path))
        print(f"{name[:52]:52} {suite_tests:6d} {suite_failures:5d} {suite_errors:5d} {suite_skipped:5d}")
        for case in root.iter("testcase"):
            for problem in list(case.findall("failure")) + list(case.findall("error")):
                print(f"  {case.get('classname')}.{case.get('name')}: "
                      f"{(problem.get('message') or '').strip()[:200]}")

    print(f"{'TOTAL':52} {tests:6d} {failures:5d} {errors:5d} {skipped:5d}")
    if tests == 0:
        print("FAIL: zero tests executed")
        return 1
    if failures or errors:
        print(f"FAIL: {failures} failures, {errors} errors")
        return 1
    print(f"OK: {tests} tests passed across {len(files)} suites")
    return 0


if __name__ == "__main__":
    sys.exit(main())
