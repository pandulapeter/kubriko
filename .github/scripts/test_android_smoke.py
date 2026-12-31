# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.


import os
import subprocess
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).parent / "android_smoke.sh"
LINKS = "app/shared/src/commonMain/kotlin/com/pandulapeter/kubrikoShowcase/implementation/ShowcaseDeeplink.kt"
ENTRIES = """
        ShowcaseEntry.PHYSICS -> "physics"
        ShowcaseEntry.LICENSES -> "licenses"
"""
PAUSING_ENTRY = '        ShowcaseEntry.PERFORMANCE -> "performance"\n'

# Answers like an emulator with the app on it, whose log is cut short the first $CUT_LOGS times it is asked for, and which has drawn
# another frame once in every $ASKS_PER_FRAME times it is asked, up to $LAST_FRAME of them, and doesn't answer the first time.
# Under the notification shade it draws nothing if $PAUSES is set.
ADB = r"""#!/bin/bash
cd "$STATE"
case "$*" in
    "logcat -c") : > log ;;
    "logcat -d")
        cuts=$(cat cuts)
        if [ "$cuts" -gt 0 ]; then echo $((cuts - 1)) > cuts; head -n 1 log; else cat log; fi ;;
    "shell am start -W -S"*) printf '%s\n' "I Other: starting" "I KubrikoShowcase: Showing ${*: -1}" "$LOGGED" >> log ;;
    "shell log -t KubrikoSmoke "*) echo "I KubrikoSmoke: $(eval echo "${*:5}")" >> log ;;
    "shell pidof"*) echo 42 ;;
    "shell cmd statusbar expand-notifications") touch shade ;;
    "shell cmd statusbar collapse") rm -f shade ;;
    "shell dumpsys gfxinfo"*) [ -f shade ] && [ -n "$PAUSES" ] || echo x >> asks; asks=$(wc -l < asks); frames=$((asks / ASKS_PER_FRAME))
        [ "$asks" -eq 1 ] || echo "Total frames rendered: $((frames < LAST_FRAME ? frames : LAST_FRAME))" ;;
esac
"""


class AndroidSmokeTest(unittest.TestCase):

    def smoke(self, cut_logs=0, logged="", asks_per_frame=1, last_frame=1_000, entries=ENTRIES, pauses=True):
        with tempfile.TemporaryDirectory() as folder:
            tools = Path(folder, "tools")
            tools.mkdir()
            for name, content in (("adb", ADB), ("sleep", "#!/bin/bash\n")):
                (tools / name).write_text(content, encoding="utf-8")
                (tools / name).chmod(0o755)
            Path(folder, LINKS).parent.mkdir(parents=True)
            Path(folder, LINKS).write_text(entries, encoding="utf-8")
            Path(folder, "cuts").write_text(str(cut_logs), encoding="utf-8")
            environment = {**os.environ, "PATH": f"{tools}:{os.environ['PATH']}", "STATE": folder, "LOGGED": logged,
                           "ASKS_PER_FRAME": str(asks_per_frame), "LAST_FRAME": str(last_frame), "PAUSES": "1" if pauses else ""}
            return subprocess.run(["bash", SCRIPT, "output"], cwd=folder, env=environment, capture_output=True, text=True, check=False)

    def test_the_entries_are_found_in_the_app(self):
        self.assertRegex((SCRIPT.parent.parent.parent / LINKS).read_text(encoding="utf-8"), r'ShowcaseEntry\..* -> "licenses"\n')

    def test_every_entry_works(self):
        result = self.smoke()
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("2 entries, 0 failures.", result.stdout)

    def test_a_log_that_was_cut_short_is_read_again(self):
        result = self.smoke(cut_logs=2)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_a_log_that_stays_cut_short_fails(self):
        result = self.smoke(cut_logs=1_000)
        self.assertEqual(result.returncode, 1)
        self.assertIn("could not be read to its end", result.stdout)

    def test_an_entry_drawing_slowly_works(self):
        result = self.smoke(asks_per_frame=2)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_an_entry_that_stops_drawing_fails(self):
        result = self.smoke(last_frame=4)
        self.assertEqual(result.returncode, 1)
        self.assertIn("physics stopped drawing after it was left and opened again (2 and then 4 frames).", result.stdout)

    def test_a_game_that_pauses_under_the_notification_shade_works(self):
        result = self.smoke(entries=PAUSING_ENTRY)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_a_game_that_keeps_running_under_the_notification_shade_fails(self):
        result = self.smoke(entries=PAUSING_ENTRY, pauses=False)
        self.assertEqual(result.returncode, 1)
        self.assertIn("performance kept running under the notification shade", result.stdout)

    def test_a_crash_fails(self):
        result = self.smoke(logged="E AndroidRuntime: FATAL EXCEPTION: main", cut_logs=1)
        self.assertEqual(result.returncode, 1)
        self.assertIn("crashed or stopped responding", result.stdout)


if __name__ == "__main__":
    unittest.main()
