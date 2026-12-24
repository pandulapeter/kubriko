# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import contextlib
import io
import re
import unittest
from pathlib import Path

from job_states import FAILED, MISSING, PASSED, RUNNING, UNACQUIRED
from release_tests import Tests, expected_tests, verdict_of
from test_job_states import job, unacquired

WORKFLOWS = Path(__file__).parent.parent / "workflows"
TESTS = (WORKFLOWS / "tests.yml").read_text(encoding="utf-8")
WORKFLOW = """
jobs:
  unit-tests:
    name: Unit tests
    if: ${{ !inputs.only }}
    steps: []

  mac:
    name: Mac
    # Why.
    if: ${{ (github.event_name == 'schedule' || inputs.full) && !inputs.only }}

  mac-unacquired:
    name: Ask whether it got a runner

  mac-again:
    name: Mac, again
"""
OWN = 99


class FakeGitHub:
    """Runs as {workflow: [(run, {attempt: jobs})]}."""

    def __init__(self, runs):
        self.all = runs

    def runs_of(self, workflow, sha):
        return [run for run, _ in self.all.get(workflow, []) if run["head_sha"] == sha]

    def jobs(self, run_id, attempt):
        return next(jobs[attempt] for runs in self.all.values() for run, jobs in runs if run["id"] == run_id)


def run(run_id, *attempts, status="completed", conclusion="success", event="workflow_dispatch", sha="abc"):
    details = {
        "id": run_id, "run_attempt": len(attempts), "status": status, "conclusion": conclusion, "event": event, "head_sha": sha,
        "created_at": f"2026-12-24T00:00:{run_id:02}Z",
    }
    return details, dict(enumerate(attempts, 1))


def judge(tests=(), library=(), scope="full"):
    github = FakeGitHub({"tests.yml": list(tests), "library-publish.yml": list(library)})
    return Tests(github, WORKFLOW, "abc", scope, OWN).judge()


class ExpectedTestsTest(unittest.TestCase):

    def test_a_push_needs_no_job_that_only_a_full_run_has(self):
        self.assertEqual(expected_tests(WORKFLOW, "full"), ["Unit tests", "Mac"])
        self.assertEqual(expected_tests(WORKFLOW, "push"), ["Unit tests"])

    def test_the_real_workflow(self):
        self.assertIn("Showcase on Android", expected_tests(TESTS, "full"))
        push = expected_tests(TESTS, "push")
        self.assertEqual(push, ["Unit tests", "Kubriko Creator on Windows", "Build every published artifact"])

    def test_every_job_runs_when_asked_for_by_its_name(self):
        for name in expected_tests(TESTS, "full"):
            self.assertNotIn("${{", name)
            self.assertIn(f"contains(fromJSON(inputs.only), '{name}')", TESTS)

    def test_a_job_that_is_tried_again_has_its_own_name_for_the_question(self):
        titles = [title for path in WORKFLOWS.glob("*.yml") for title in re.findall(r"^      title: (.+)$", path.read_text(encoding="utf-8"), re.MULTILINE)]
        self.assertEqual(len(titles), len(set(titles)))
        names = [name for path in WORKFLOWS.glob("*.yml") for name in re.findall(r"^    name: (.+)$", path.read_text(encoding="utf-8"), re.MULTILINE)]
        for title in titles:
            self.assertEqual(names.count(title), 1, title)


class JudgeTest(unittest.TestCase):

    def test_a_full_run_of_the_commit_leaves_nothing(self):
        judged = judge([run(1, [job("Unit tests"), unacquired("Mac"), job("Mac, again")], conclusion="failure")])
        self.assertEqual(judged, {"Unit tests": PASSED, "Mac": PASSED})
        self.assertEqual(verdict_of(judged), PASSED)

    def test_a_push_leaves_what_it_skipped(self):
        judged = judge([run(1, [job("Unit tests"), job("Mac", "skipped", started=False)], event="push")])
        self.assertEqual(judged, {"Unit tests": PASSED, "Mac": MISSING})
        self.assertEqual(verdict_of(judged), UNACQUIRED)

    def test_another_commit_and_a_pull_request_say_nothing(self):
        jobs = [job("Unit tests"), job("Mac")]
        self.assertEqual(verdict_of(judge([run(1, jobs, sha="def"), run(2, jobs, event="pull_request")])), UNACQUIRED)

    def test_the_latest_try_decides(self):
        failed, passed = [job("Unit tests", "failure"), job("Mac")], [job("Unit tests"), job("Mac")]
        self.assertEqual(verdict_of(judge([run(1, failed), run(2, passed)])), PASSED)
        self.assertEqual(verdict_of(judge([run(1, passed), run(2, failed)])), FAILED)

    def test_the_releases_own_tests_count_with_every_attempt(self):
        first = [job("Tests / Unit tests"), unacquired("Tests / Mac")]
        self.assertEqual(verdict_of(judge(library=[run(OWN, first, status="in_progress", conclusion=None, event="release")])), UNACQUIRED)
        second = [job("Tests / Mac")]
        self.assertEqual(verdict_of(judge(library=[run(OWN, first, second, status="in_progress", conclusion=None, event="release")])), PASSED)

    def test_a_missing_runner_after_a_pass_changes_nothing(self):
        judged = judge([run(1, [job("Unit tests"), job("Mac")]), run(2, [job("Unit tests"), unacquired("Mac")])])
        self.assertEqual(verdict_of(judged), PASSED)

    def test_a_missing_runner_after_a_failure_leaves_it_to_run(self):
        judged = judge([run(1, [job("Unit tests"), job("Mac", "failure")]), run(2, [job("Unit tests"), unacquired("Mac")])])
        self.assertEqual(verdict_of(judged), UNACQUIRED)

    def test_another_run_still_going_may_try_again(self):
        going = run(1, [job("Unit tests"), unacquired("Mac")], status="in_progress", conclusion=None)
        self.assertEqual(judge([going])["Mac"], RUNNING)

    def test_a_job_a_cancelled_run_cut_short_did_not_fail(self):
        judged = judge([run(1, [job("Unit tests", "cancelled"), job("Mac", "failure")], conclusion="cancelled")])
        self.assertEqual(judged, {"Unit tests": MISSING, "Mac": FAILED})


class SettledTest(unittest.TestCase):

    def test_it_waits_for_a_run_that_is_still_going(self):
        github = FakeGitHub({"tests.yml": [run(1, [job("Unit tests"), job("Mac", None)], status="in_progress", conclusion=None)]})
        slept = []

        def sleep(seconds):
            slept.append(seconds)
            github.all["tests.yml"] = [run(1, [job("Unit tests"), job("Mac")])]

        with contextlib.redirect_stderr(io.StringIO()):
            judged = Tests(github, WORKFLOW, "abc", "full", OWN).settled(600, sleep=sleep, clock=lambda: 0)
        self.assertEqual((verdict_of(judged), slept), (PASSED, [60]))

    def test_it_gives_up_waiting(self):
        github = FakeGitHub({"tests.yml": [run(1, [job("Unit tests", None)], status="in_progress", conclusion=None)]})
        times = iter([0, 50, 119, 121])
        with contextlib.redirect_stderr(io.StringIO()):
            judged = Tests(github, WORKFLOW, "abc", "full", OWN).settled(120, sleep=lambda _: None, clock=lambda: next(times))
        self.assertEqual(judged["Unit tests"], RUNNING)


if __name__ == "__main__":
    unittest.main()
