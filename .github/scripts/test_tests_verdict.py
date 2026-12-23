# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import contextlib
import io
import json
import unittest

from tests_verdict import main

TRIES = ("publish-check", "publish-check-again", "publish-check-third")
PASSED = {
    "unit-tests": "success",
    "stress-tests": "success",
    "publish-check": "success",
    "publish-check-again": "skipped",
    "publish-check-third": "skipped",
}


def verdict(results, full="true"):
    needs = json.dumps({name: {"result": result, "outputs": {}} for name, result in results.items()})
    output = io.StringIO()
    with contextlib.redirect_stdout(output), contextlib.redirect_stderr(io.StringIO()):
        main(["--needs", needs, "--full", full, "--either", ",".join(TRIES), "--full-only", "stress-tests"])
    return output.getvalue().strip()


class TestsVerdictTest(unittest.TestCase):

    def test_everything_passed(self):
        self.assertEqual(verdict(PASSED), "passed=true")

    def test_a_later_try_is_enough(self):
        for result in ("cancelled", "abandoned", "failure"):
            self.assertEqual(verdict({**PASSED, "publish-check": result, "publish-check-again": "success"}), "passed=true")

    def test_no_try_succeeded(self):
        self.assertEqual(verdict({**PASSED, "publish-check": "cancelled", "publish-check-again": "failure"}), "passed=false")

    def test_a_failed_job_fails(self):
        for result in ("failure", "cancelled", "skipped", "abandoned"):
            self.assertEqual(verdict({**PASSED, "unit-tests": result}), "passed=false")

    def test_only_a_full_run_needs_what_belongs_to_it(self):
        skipped = {**PASSED, "stress-tests": "skipped"}
        self.assertEqual(verdict(skipped, full="false"), "passed=true")
        self.assertEqual(verdict(skipped, full="true"), "passed=false")
        self.assertEqual(verdict({**PASSED, "stress-tests": "failure"}, full="false"), "passed=false")

    def test_a_job_that_is_not_there_fails(self):
        self.assertEqual(verdict({name: result for name, result in PASSED.items() if name != "stress-tests"}), "passed=false")


if __name__ == "__main__":
    unittest.main()
