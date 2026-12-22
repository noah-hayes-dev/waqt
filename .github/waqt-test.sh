#!/usr/bin/env bash
# Runs the JVM unit tests and fails the step if any of them failed, so a red test
# shows up as a red step instead of being swallowed by "|| true".
set -uo pipefail
/opt/gradle-8.7/bin/gradle --no-daemon testDebugUnitTest || true
python3 - <<'PY'
import glob, xml.etree.ElementTree as ET
tests = fails = errors = 0
for f in glob.glob('app/build/test-results/testDebugUnitTest/*.xml'):
    r = ET.parse(f).getroot()
    tests += int(r.get('tests', 0)); fails += int(r.get('failures', 0)); errors += int(r.get('errors', 0))
    print(f.split('/')[-1], r.get('tests'), 'tests,', r.get('failures'), 'failed')
print('TOTAL', tests, 'tests,', fails, 'failures,', errors, 'errors')
raise SystemExit(0 if tests == 66 and not fails and not errors else 1)
PY
