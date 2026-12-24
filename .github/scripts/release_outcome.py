# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Whether a release reached everywhere it goes, and whether running its failed jobs again would get it there.

    release_outcome.py summary --workflow <file> --run <id>    in the release's last job
    release_outcome.py next --workflow <file> --run <id>       in finish-release.yml
    release_outcome.py unfinished                              in finish-release.yml, on a schedule
    release_outcome.py done --workflow <file> --run <id>       before an upload that can't be repeated
    release_outcome.py previous --workflow <file>              before a Showcase release

`summary` writes a table to $GITHUB_STEP_SUMMARY and fails unless every goal was reached, in whichever of the run's
attempts (another attempt repeats a first try that got no runner even where a later one went through) and on whichever try
(job_states.py).

`next` prints `rerun`, or `leave` with the reason on stderr. Only a job that never got a runner, or a gate no failed test
closed, is worth another attempt: a release a test failed for real, one that was cancelled, and one older than a day are
left alone, and so is an upload that failed, which somebody has to look at first. Where one store lacked a runner and
another failed, both run again. `unfinished` prints the ID of the latest run of each release `next` would run again.

`done` prints `done=true` where an earlier attempt of the run reached every goal, else `done=false`.

`previous` prints the commit of the latest release that reached any of its goals, whose build number that store has seen.
"""

import argparse
import os
import sys
from datetime import datetime, timedelta, timezone
from pathlib import Path

from job_states import FAILED, PASSED, RUNNING, UNACQUIRED, GitHub, units
from release_tests import SETTLE_SECONDS, TESTS, Tests, verdict_of

LIBRARY, SHOWCASE = "library-publish.yml", "showcase-publish-all.yml"
SCOPES = {LIBRARY: "full", SHOWCASE: "push"}
# What each release has to reach, and the job that says it did.
GOALS = {
    LIBRARY: {"Maven Central": "Release build and publish"},
    SHOWCASE: {
        "Google Play": "Android / Build and Publish",
        "App Store": "iOS / Build and Publish the iOS app",
        "Web": "Web / Build and Publish",
        "Steam": "Desktop / Publish to Steam",
    },
}
# The job of a release that every publishing job waits for.
GATE = "Every test passed"
GIVE_UP_AFTER = timedelta(hours=24)


def reached(workflow, attempts):
    """Whether each goal was reached in any of the attempts, oldest first, None while the API has a job of it running."""
    states = units(attempts[-1])
    earlier = [units(jobs) for jobs in attempts[:-1]]
    answers = {}
    for goal, job in GOALS[workflow].items():
        caller = job.partition(" / ")[0]
        is_running = any(state == RUNNING for unit, state in states.items() if unit.partition(" / ")[0] == caller)
        answers[goal] = True if any(of_attempt.get(job) == PASSED for of_attempt in [*earlier, states]) else None if is_running else False
    return answers


def lacks_runner(workflow, attempts):
    """Whether part of the release stopped for want of a runner alone, the tests aside."""
    states = units(attempts[-1])
    answers = reached(workflow, attempts)
    done = {job.partition(" / ")[0] for goal, job in GOALS[workflow].items() if answers[goal]}
    parts = {}
    for unit, state in states.items():
        parts.setdefault(unit.partition(" / ")[0], set()).add(state)
    return any(
        UNACQUIRED in of_part and FAILED not in of_part
        for part, of_part in parts.items() if part not in done and part != "Tests"
    )


def next_step(workflow, run, attempts, tests_verdict, now):
    """`rerun` or `leave`, and why."""
    if run["conclusion"] == "success":
        return "leave", "The release is finished."
    if run["conclusion"] == "cancelled":
        return "leave", "The release was cancelled."
    if now - datetime.fromisoformat(run["created_at"].replace("Z", "+00:00")) > GIVE_UP_AFTER:
        return "leave", "The release is more than a day old."
    if tests_verdict == FAILED:
        return "leave", "A test failed."
    if all(reached(workflow, attempts).values()):
        return "leave", "The release is finished."
    if units(attempts[-1]).get(GATE) == FAILED:
        return "rerun", "The gate was closed without a failed test: one got no runner, or the API didn't tell in time."
    if lacks_runner(workflow, attempts):
        return "rerun", "Something got no runner."
    return "leave", "What failed had a runner, so somebody has to look at it."


def attempts_of(github, run):
    return [github.jobs(run["id"], attempt) for attempt in range(1, run["run_attempt"] + 1)]


def step_for(github, workflow, run):
    text = (Path(__file__).parent.parent / "workflows" / TESTS).read_text(encoding="utf-8")
    verdict = verdict_of(Tests(github, text, run["head_sha"], SCOPES[workflow], run["id"]).judge())
    step, reason = next_step(workflow, run, attempts_of(github, run), verdict, datetime.now(timezone.utc))
    print(f"{workflow} {run['id']}: {reason}", file=sys.stderr)
    return step


def is_done(workflow, earlier_attempts):
    return any(all(reached(workflow, [jobs]).values()) for jobs in earlier_attempts)


def previous_release(github, workflow, own_run):
    for run in github.runs(workflow):
        if run["id"] == own_run or run["status"] != "completed":
            continue
        if True in reached(workflow, attempts_of(github, run)).values():
            return run["head_sha"]
    return ""


def summary(workflow, answers):
    lines = ["## The release", "", "| | |", "|---|---|"]
    lines += [f"| {goal} | {'done' if is_reached else '**not done**'} |" for goal, is_reached in answers.items()]
    return "\n".join(lines) + "\n"


def main(arguments):
    parser = argparse.ArgumentParser()
    parser.add_argument("command", choices=["summary", "next", "unfinished", "done", "previous"])
    parser.add_argument("--workflow", choices=list(GOALS))
    parser.add_argument("--run", type=int, default=0)
    options = parser.parse_args(arguments)
    github = GitHub(os.environ["GITHUB_REPOSITORY"])
    if options.command == "previous":
        print(previous_release(github, options.workflow, options.run))
        return 0
    if options.command == "unfinished":
        for workflow in GOALS:
            run = next(iter(github.runs(workflow)), None)
            if run is not None and run["status"] == "completed" and step_for(github, workflow, run) == "rerun":
                print(run["id"])
        return 0
    run = github.run(options.run)
    if options.command == "done":
        print(f"done={'true' if is_done(options.workflow, attempts_of(github, run)[:-1]) else 'false'}")
        return 0
    if options.command == "summary":
        for _ in range(SETTLE_SECONDS // 15):
            answers = reached(options.workflow, attempts_of(github, run))
            if None not in answers.values():
                break
            # The API lags the jobs' ends by seconds.
            github.sleep(15)
        text = summary(options.workflow, answers)
        print(text)
        if os.environ.get("GITHUB_STEP_SUMMARY"):
            with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as file:
                file.write(text)
        return 0 if all(answers.values()) else 1
    print(step_for(github, options.workflow, run))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
