# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""1.0.1 (licenza): ogni file di codice nostro (.java .py .sh, build.sh, tools, tests) ha la riga SPDX in cima.
Esclusi solo i file generati o di terzi, elencati qui sotto uno per uno."""
import os
import re
import subprocess
import unittest

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SPDX = "SPDX-License-Identifier: GPL-3.0-or-later"
COPYRIGHT = "Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi"
# file generati o di terzi: niente intestazione
EXCLUDED = {
    "app/java/com/mg4/launcher/svc/GetterTable.java",   # generata da tools/gen_getter_table.py dal firmware R45
}


def code_files():
    try:
        out = subprocess.run(["git", "ls-files", "--cached", "--others", "--exclude-standard"], cwd=ROOT,
                             capture_output=True, text=True, check=True).stdout.split("\n")
    except Exception:
        out = []
        for d, _, fs in os.walk(ROOT):
            if "/build" in d or "/.git" in d:
                continue
            out += [os.path.relpath(os.path.join(d, f), ROOT) for f in fs]
    return sorted(f for f in out if re.search(r"\.(java|py|sh)$", f) and os.path.exists(os.path.join(ROOT, f)))


def head_ok(path):
    with open(os.path.join(ROOT, path), encoding="utf-8") as fh:
        lines = fh.read().split("\n")[:5]
    start = 0
    while start < len(lines) and (lines[start].startswith("#!") or re.match(r"#.*coding[:=]", lines[start])):
        start += 1
    mark = "//" if path.endswith(".java") else "#"
    return len(lines) > start + 1 and lines[start] == f"{mark} {SPDX}" and lines[start + 1] == f"{mark} {COPYRIGHT}"


class SpdxTest(unittest.TestCase):
    def test_headers(self):
        files = code_files()
        self.assertGreater(len(files), 100)
        missing = [f for f in files if f not in EXCLUDED and not head_ok(f)]
        self.assertEqual(missing, [], "file senza riga SPDX: " + ", ".join(missing))
        present = [f for f in EXCLUDED if f in files and head_ok(f)]
        self.assertEqual(present, [], "file esclusi con la riga SPDX: " + ", ".join(present))
        print("TUTTE OK: SPDX su", len(files) - len(EXCLUDED), "file, esclusi", len(EXCLUDED))


if __name__ == "__main__":
    unittest.main()
