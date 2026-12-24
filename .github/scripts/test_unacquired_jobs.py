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
import os
import tempfile
import unittest

from unacquired_jobs import entries_to_retry, main

PLAN = [
    {"title": "Render Apple (0/2)", "runner": "macos-latest"},
    {"title": "Render Apple (1/2)", "runner": "macos-latest"},
]


def job(name, conclusion, runner_name="GitHub Actions 1000004398", steps=({"name": "Set up job"},)):
    return {"name": name, "conclusion": conclusion, "runner_name": runner_name, "steps": list(steps)}


def unacquired(name):
    return job(name, "cancelled", runner_name=None, steps=())


def printed(test, what, jobs):
    with tempfile.NamedTemporaryFile("w", suffix=".jsonl", delete=False, encoding="utf-8") as file:
        file.writelines(json.dumps(job) + "\n" for job in jobs)
    test.addCleanup(os.remove, file.name)
    output = io.StringIO()
    with contextlib.redirect_stdout(output), contextlib.redirect_stderr(io.StringIO()):
        main([*what, "--jobs", file.name])
    return output.getvalue().strip()


class UnacquiredJobsTest(unittest.TestCase):

    def test_a_leg_that_never_got_a_runner_runs_again(self):
        jobs = [job("Screenshots / Render Apple (0/2)", "success"), unacquired("Screenshots / Render Apple (1/2)")]
        self.assertEqual(entries_to_retry(PLAN, jobs), ([PLAN[1]], None))

    def test_a_dispatched_run_names_its_jobs_without_the_caller(self):
        jobs = [unacquired("Render Apple (0/2)"), unacquired("Render Apple (1/2)")]
        self.assertEqual(entries_to_retry(PLAN, jobs), (PLAN, None))

    def test_a_leg_that_ran_and_failed_retries_nothing(self):
        jobs = [unacquired("Render Apple (0/2)"), job("Render Apple (1/2)", "failure")]
        self.assertEqual(entries_to_retry(PLAN, jobs), ([], "Render Apple (1/2) ran and ended failure."))

    def test_a_leg_cancelled_after_it_started_retries_nothing(self):
        jobs = [unacquired("Render Apple (0/2)"), job("Render Apple (1/2)", "cancelled")]
        self.assertEqual(entries_to_retry(PLAN, jobs)[0], [])

    def test_a_missing_leg_retries_nothing(self):
        self.assertEqual(entries_to_retry(PLAN, [unacquired("Render Apple (0/2)")])[0], [])

    def test_a_longer_title_with_the_same_ending_is_another_job(self):
        jobs = [job("Render Apple (0/2)", "success"), job("Render Apple (1/2)", "success"),
                unacquired("Screenshots / Re-Render Apple (1/2)")]
        self.assertEqual(entries_to_retry(PLAN, jobs), ([], None))

    def test_the_legs_are_printed_without_their_titles(self):
        jobs = [job("Render Apple (0/2)", "success"), unacquired("Render Apple (1/2)")]
        self.assertEqual(printed(self, ["--plan", json.dumps(PLAN)], jobs), 'include=[{"runner":"macos-latest"}]\nretry=true')


class OneJobTest(unittest.TestCase):

    def retry(self, title, jobs):
        return printed(self, ["--title", title], jobs)

    # As the API listed run 46901851442's: the job's dependents were handed the result "abandoned", the API says
    # "cancelled", with no runner and no step.
    def test_a_job_that_never_got_a_runner_runs_again(self):
        jobs = [{"name": "Run the unit and UI tests on macOS", "conclusion": "cancelled", "runner_name": None, "steps": []},
                job("Run the tests", "success")]
        self.assertEqual(self.retry("Run the unit and UI tests on macOS", jobs), "retry=true")

    def test_a_called_workflow_names_the_job_after_its_caller(self):
        self.assertEqual(self.retry("Build and Upload", [unacquired("iOS / Build and Upload")]), "retry=true")

    def test_a_job_that_ran_and_failed_does_not_run_again(self):
        self.assertEqual(self.retry("Compile the iOS app", [job("Compile the iOS app", "failure")]), "retry=false")

    def test_a_job_cancelled_after_it_started_does_not_run_again(self):
        self.assertEqual(self.retry("Compile the iOS app", [job("Compile the iOS app", "cancelled")]), "retry=false")

    def test_its_second_try_is_another_job(self):
        jobs = [job("Compile the iOS app", "failure"), unacquired("Compile the iOS app, again")]
        self.assertEqual(self.retry("Compile the iOS app", jobs), "retry=false")

    def test_a_second_try_whose_legs_got_no_runner_runs_again(self):
        jobs = [job("Screenshots / Render, again (macos-latest, true, 0, 3)", "success"),
                unacquired("Screenshots / Render, again (macos-latest, true, 2, 3)")]
        self.assertEqual(self.retry("Render, again", jobs), "retry=true")
        self.assertEqual(self.retry("Render, again", [*jobs, job("Render, again (macos-latest, true, 1, 3)", "failure")]), "retry=false")

    def test_a_job_another_call_of_the_workflow_skipped_is_not_counted(self):
        title = "Run the unit and UI tests on macOS"
        jobs = [unacquired(f"Apple tests / {title}"), job(f"Tests / {title}", "skipped", runner_name=None, steps=())]
        self.assertEqual(self.retry(title, jobs), "retry=true")

    def test_a_job_the_api_has_not_seen_end_is_asked_about_again(self):
        self.assertEqual(self.retry("Compile the iOS app", [job("Compile the iOS app", None)]), "")
        self.assertEqual(printed(self, ["--plan", json.dumps(PLAN)], [job("Render Apple (0/2)", None), unacquired("Render Apple (1/2)")]), "")

    def test_a_job_that_succeeded_does_not_run_again(self):
        self.assertEqual(self.retry("Compile the iOS app", [job("Compile the iOS app", "success")]), "retry=false")


if __name__ == "__main__":
    unittest.main()
