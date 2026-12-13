import glob
import re
import sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")
total = failed = 0
for path in sorted(glob.glob("app/build/test-results/testDebugUnitTest/*.xml")):
    with open(path, encoding="utf-8") as f:
        text = f.read()
    m = re.search(r'<testsuite name="([^"]+)" tests="(\d+)" skipped="\d+" failures="(\d+)" errors="(\d+)"', text)
    name, tests, failures, errors = m.group(1), int(m.group(2)), int(m.group(3)), int(m.group(4))
    total += tests
    failed += failures + errors
    mark = "NG" if failures + errors else "ok"
    print(f"{mark} {name.split('.')[-1]}: {tests}")
    for case in re.findall(r'<testcase name="([^"]+)"[^>]*>\s*<failure message="([^"]*)"', text):
        print(f"   x {case[0]}: {case[1][:200]}")
print(f"合計 {total} 件、不合格 {failed} 件")
sys.exit(1 if failed else 0)
