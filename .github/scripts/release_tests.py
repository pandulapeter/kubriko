# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Which of tests.yml's jobs a release still has to run, and whether all of them passed.

    release_tests.py left --sha <commit> --scope <full | push> --run <the release's own run>
    release_tests.py verdict --sha <commit> --scope <full | push> --run <the release's own run>

A test counts for the very commit it ran on, whichever run ran it: a push's, a nightly one, one dispatched by hand, or a
release's own, earlier attempts included. The latest try decides, but for one that got no runner or hasn't ended after one
that passed. So a release of a commit whose full run is green needs no scarce macOS runner of its own.

`left` waits for the runs still testing the commit, then prints `only=<JSON list>` for $GITHUB_OUTPUT: the jobs not passed.
`verdict` prints `verdict=passed`, `failed`, or `unacquired` (nothing failed, but something never ran, most likely for want
of a runner, which finish-release.yml sees to) and fails unless it is passed. Both write a table to $GITHUB_STEP_SUMMARY.

The scope is what the release needs: everything the nightly run does, or what a push does, without the jobs whose own
condition in tests.yml asks for a full run.
"""

import argparse
import json
import os
import re
import sys
import time
from pathlib import Path

from job_states import FAILED, MISSING, PASSED, RUNNING, SKIPPED, UNACQUIRED, GitHub, units

TESTS = "tests.yml"
RELEASES = ("library-publish.yml", "showcase-publish-all.yml")
# The name of the job of a release that calls tests.yml.
CALLER = "Tests / "
# A pull request's run tests its merge commit rather than the head it is listed under.
EVENTS = {"push", "schedule", "workflow_dispatch", "release"}
LATER_TRY = re.compile(r"-(again|third|unacquired)$")
MOST_WAIT_SECONDS = 4 * 60 * 60
WAIT_SECONDS = 60
# How long the API may lag the end of the release's own tests.
SETTLE_SECONDS = 180


def expected_tests(workflow, scope):
    """The names of tests.yml's jobs that the scope runs, but for the later tries and what asks about them."""
    names = []
    for match in re.finditer(r"^  ([a-z0-9-]+):\n((?:    .*\n|\s*\n|  +#.*\n)*)", workflow.partition("\njobs:\n")[2], re.MULTILINE):
        job, body = match.groups()
        if LATER_TRY.search(job):
            continue
        condition = re.search(r"^    if: (.*)$", body, re.MULTILINE)
        if scope == "push" and condition and "inputs.full" in condition.group(1):
            continue
        names.append(re.search(r"^    name: (.+)$", body, re.MULTILINE).group(1).strip())
    return names


def states_in(run, attempt, jobs, prefix, is_own):
    """What one attempt of a run says of the tests, without what it never tried."""
    is_over = is_own or attempt < run["run_attempt"] or run["status"] == "completed"
    if is_over and run["conclusion"] == "cancelled":
        # Cut short, which says nothing of the test.
        jobs = [job for job in jobs if job.get("conclusion") != "cancelled"]
    states = {unit: state for unit, state in units(jobs, prefix).items() if state != SKIPPED}
    # Another try may still come.
    return states if is_over else {unit: RUNNING if state == UNACQUIRED else state for unit, state in states.items()}


def judge(expected, sources):
    """Each expected test's state, by what each attempt says of it, oldest first."""
    judged = {name: MISSING for name in expected}
    for states in sources:
        for name in expected:
            state = states.get(name)
            if state is None or (judged[name] == PASSED and state in (RUNNING, UNACQUIRED)):
                continue
            judged[name] = state
    return judged


def verdict_of(judged):
    values = set(judged.values())
    for state in (FAILED, RUNNING):
        if state in values:
            return state
    return UNACQUIRED if values & {UNACQUIRED, MISSING} else PASSED


def table(judged):
    lines = ["## Tests", "", "| | |", "|---|---|"]
    lines += [f"| {name} | {state if state == PASSED else f'**{state}**'} |" for name, state in judged.items()]
    return "\n".join(lines) + "\n"


class Tests:
    def __init__(self, github, workflow, sha, scope, own_run):
        self.github, self.sha, self.own_run = github, sha, own_run
        self.expected = expected_tests(workflow, scope)

    def judge(self):
        runs = [(run, "") for run in self.github.runs_of(TESTS, self.sha)]
        for workflow in RELEASES:
            runs += [(run, CALLER) for run in self.github.runs_of(workflow, self.sha)]
        runs = [(run, prefix) for run, prefix in runs if run["event"] in EVENTS]
        attempts = []
        for run, prefix in sorted(runs, key=lambda entry: (entry[0]["created_at"], entry[0]["id"])):
            for attempt in range(1, run["run_attempt"] + 1):
                jobs = self.github.jobs(run["id"], attempt)
                attempts.append((attempt, states_in(run, attempt, jobs, prefix, is_own=run["id"] == self.own_run)))
        return judge(self.expected, [states for _, states in attempts])

    def settled(self, seconds, sleep=time.sleep, interval=WAIT_SECONDS, clock=time.monotonic):
        """The judgment once nothing runs any more, or as it is after so many seconds, what asking took included."""
        start = clock()
        while True:
            judged = self.judge()
            running = [name for name, state in judged.items() if state == RUNNING]
            if not running or clock() - start >= seconds:
                return judged
            print(f"Still running: {', '.join(running)}.", file=sys.stderr)
            sys.stderr.flush()
            sleep(interval)


def main(arguments):
    parser = argparse.ArgumentParser()
    parser.add_argument("command", choices=["left", "verdict"])
    parser.add_argument("--sha", required=True)
    parser.add_argument("--scope", choices=["full", "push"], required=True)
    parser.add_argument("--run", type=int, required=True)
    options = parser.parse_args(arguments)
    workflow = (Path(__file__).parent.parent / "workflows" / TESTS).read_text(encoding="utf-8")
    tests = Tests(GitHub(os.environ["GITHUB_REPOSITORY"]), workflow, options.sha, options.scope, options.run)
    judged = tests.settled(MOST_WAIT_SECONDS) if options.command == "left" else tests.settled(SETTLE_SECONDS, interval=15)
    print(table(judged), file=sys.stderr)
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as summary:
            summary.write(table(judged))
    if options.command == "left":
        print(f"only={json.dumps([name for name, state in judged.items() if state != PASSED], separators=(',', ':'))}")
        return 0
    verdict = verdict_of(judged)
    print(f"verdict={verdict}")
    return 0 if verdict == PASSED else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
