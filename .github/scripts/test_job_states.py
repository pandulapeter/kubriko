# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import unittest

from job_states import FAILED, PASSED, RUNNING, SKIPPED, UNACQUIRED, units


def job(name, conclusion="success", started=True):
    return {"name": name, "conclusion": conclusion, "runner_name": "GitHub Actions 1" if started else "", "steps": [{"name": "Set up job"}] if started else []}


def unacquired(name):
    return job(name, "cancelled", started=False)


class JobStatesTest(unittest.TestCase):

    def test_a_later_try_that_passed_is_the_jobs(self):
        jobs = [unacquired("Mac"), job("Ask whether it did / Ask, and wait"), unacquired("Mac, again"), job("Mac, a third time")]
        self.assertEqual(units(jobs), {"Mac": PASSED})

    def test_a_job_no_try_of_which_got_a_runner(self):
        self.assertEqual(units([unacquired("Mac"), unacquired("Mac, again"), job("Mac, a third time", "skipped", started=False)]), {"Mac": UNACQUIRED})

    def test_a_later_try_that_ran_and_failed(self):
        self.assertEqual(units([unacquired("Mac"), job("Mac, again", "failure")]), {"Mac": FAILED})

    def test_a_job_cancelled_once_it_ran_failed(self):
        self.assertEqual(units([job("Mac", "cancelled")]), {"Mac": FAILED})

    def test_every_leg_of_a_matrix_has_to_pass(self):
        self.assertEqual(units([job("Android (29)"), job("Android (35)", "failure")]), {"Android": FAILED})
        self.assertEqual(units([job("Android (29)"), job("Android (35)", None)]), {"Android": RUNNING})
        self.assertEqual(units([job("Android (29)"), job("Android (35)")]), {"Android": PASSED})

    def test_each_leg_is_judged_with_its_own_later_tries(self):
        jobs = [job("Build (linux)"), unacquired("Build (macos)"), job("Build, again (macos)")]
        self.assertEqual(units(jobs), {"Build": PASSED})

    def test_a_skipped_job(self):
        self.assertEqual(units([job("Mac", "skipped", started=False)]), {"Mac": SKIPPED})

    def test_only_what_is_under_the_caller(self):
        jobs = [job("Tests / Unit tests"), job("iOS / Build", "failure")]
        self.assertEqual(units(jobs, "Tests / "), {"Unit tests": PASSED})
        self.assertEqual(units(jobs), {"Tests / Unit tests": PASSED, "iOS / Build": FAILED})


if __name__ == "__main__":
    unittest.main()
