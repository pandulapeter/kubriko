# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import re
import unittest
from datetime import datetime, timedelta, timezone
from pathlib import Path

from job_states import FAILED, PASSED, UNACQUIRED
from release_outcome import GOALS, LIBRARY, SHOWCASE, is_done, next_step, previous_release, reached
from test_job_states import job, unacquired

WORKFLOWS = Path(__file__).parent.parent / "workflows"
NOW = datetime(2026, 12, 24, 12, tzinfo=timezone.utc)
GATE = job("Every test passed")
IOS = "iOS / Build and Publish the iOS app"
OTHERS = [GATE, job("Android / Build and Publish"), job("Web / Build and Publish"), job("Desktop / Publish to Steam")]


def step(workflow, jobs, verdict=PASSED, conclusion="failure", age=timedelta(hours=1), earlier=()):
    run = {"conclusion": conclusion, "created_at": (NOW - age).strftime("%Y-%m-%dT%H:%M:%SZ")}
    return next_step(workflow, run, [*earlier, jobs], verdict, NOW)[0]


class NextStepTest(unittest.TestCase):

    def test_tests_that_got_no_runner_run_again(self):
        jobs = [unacquired("Tests / Mac"), job("Every test passed", "failure"), job("Release build and publish", "skipped", started=False)]
        self.assertEqual(step(LIBRARY, jobs, UNACQUIRED), "rerun")

    def test_a_gate_closed_before_the_missing_test_passed_elsewhere_runs_again(self):
        jobs = [unacquired("Tests / Mac"), job("Every test passed", "failure"), job("Release build and publish", "skipped", started=False)]
        self.assertEqual(step(LIBRARY, jobs, PASSED), "rerun")

    def test_a_failed_upload_stays_failed_whatever_the_tests_are_called_now(self):
        self.assertEqual(step(LIBRARY, [GATE, job("Release build and publish", "failure")], UNACQUIRED), "leave")

    def test_a_version_that_was_refused_is_left_to_somebody(self):
        jobs = [job("Check the tag against the version", "failure"), job("Every test passed", "skipped", started=False)]
        self.assertEqual(step(LIBRARY, jobs, UNACQUIRED), "leave")

    def test_a_store_an_earlier_attempt_reached_is_done(self):
        earlier = [*OTHERS[:-1], unacquired(IOS), job(f"{IOS}, again"), unacquired("Desktop / Build for macOS")]
        latest = [*OTHERS, unacquired(IOS), unacquired(f"{IOS}, again")]
        self.assertEqual(step(SHOWCASE, latest, earlier=[earlier]), "leave")
        self.assertTrue(all(reached(SHOWCASE, [earlier, latest]).values()))

    def test_a_failed_test_stays_failed(self):
        self.assertEqual(step(LIBRARY, [job("Tests / Unit tests", "failure"), unacquired("Tests / Mac")], FAILED), "leave")

    def test_a_failed_upload_is_never_repeated(self):
        jobs = [unacquired("Tests / Mac"), job("Tests / Mac, again"), GATE, job("Release build and publish", "failure")]
        self.assertEqual(step(LIBRARY, jobs), "leave")

    def test_an_upload_that_never_started_is(self):
        self.assertEqual(step(LIBRARY, [GATE, unacquired("Release build and publish")]), "rerun")

    def test_a_store_without_a_runner_runs_again(self):
        self.assertEqual(step(SHOWCASE, [*OTHERS, unacquired(IOS), unacquired(f"{IOS}, again")]), "rerun")

    def test_a_store_that_failed_is_left_to_somebody(self):
        self.assertEqual(step(SHOWCASE, [*OTHERS, unacquired(IOS), job(f"{IOS}, again", "failure")]), "leave")

    def test_a_store_that_went_through_on_a_later_try_is_done(self):
        jobs = [*OTHERS, unacquired(IOS), job(f"{IOS}, again"), unacquired("Desktop / Build for macOS"), job("Desktop / Build, again (macos)")]
        self.assertEqual(step(SHOWCASE, jobs), "leave")

    def test_a_desktop_build_without_a_runner_runs_again(self):
        jobs = [*OTHERS[:-1], job(IOS), job("Desktop / Build for Linux"), unacquired("Desktop / Build for macOS"), unacquired("Desktop / Build, again (macos)")]
        self.assertEqual(step(SHOWCASE, jobs), "rerun")

    def test_a_finished_a_cancelled_and_an_old_release_are_left_alone(self):
        jobs = [*OTHERS, unacquired(IOS)]
        self.assertEqual(step(SHOWCASE, jobs, conclusion="success"), "leave")
        self.assertEqual(step(SHOWCASE, jobs, conclusion="cancelled"), "leave")
        self.assertEqual(step(SHOWCASE, jobs, age=timedelta(hours=25)), "leave")


class ReachedTest(unittest.TestCase):

    def test_what_is_done_missing_and_running(self):
        jobs = [GATE, job("Android / Build and Publish"), job("Web / Build and Publish", None), job(IOS, "failure"), job("Desktop / Build for macOS", None)]
        self.assertEqual(reached(SHOWCASE, [jobs]), {"Google Play": True, "App Store": False, "Web": None, "Steam": None})

    def test_a_release_is_done_once_an_attempt_reached_everything(self):
        published, failed = [job("Release build and publish")], [job("Release build and publish", "failure")]
        self.assertTrue(is_done(LIBRARY, [failed, published]))
        self.assertFalse(is_done(LIBRARY, [failed]))
        self.assertFalse(is_done(LIBRARY, []))

    def test_every_goal_is_a_job_of_the_workflows(self):
        callers = {"Android": "android", "iOS": "ios", "Web": "web", "Desktop": "desktop"}
        for workflow, goals in GOALS.items():
            text = (WORKFLOWS / workflow).read_text(encoding="utf-8")
            for goal in goals.values():
                caller, _, called = goal.rpartition(" / ")
                if caller:
                    self.assertTrue(re.search(rf"^    name: {caller}$", text, re.MULTILINE), goal)
                    called_text = (WORKFLOWS / f"showcase-publish-{callers[caller]}.yml").read_text(encoding="utf-8")
                else:
                    called_text = text
                self.assertTrue(re.search(rf"^    name: {called}$", called_text, re.MULTILINE), goal)


class PreviousReleaseTest(unittest.TestCase):

    def test_the_latest_that_reached_a_store_counts(self):
        class GitHub:
            def runs(self, _):
                return [{"id": run_id, "status": "completed", "run_attempt": 1, "head_sha": f"sha-{run_id}"} for run_id in (4, 3, 2, 1)]

            def jobs(self, run_id, _):
                return [job("Android / Build and Publish", "success" if run_id in (4, 2) else "failure")]

        self.assertEqual(previous_release(GitHub(), SHOWCASE, own_run=4), "sha-2")


if __name__ == "__main__":
    unittest.main()
