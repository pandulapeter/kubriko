# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
What the jobs of a workflow run did, as the API lists them, judged by what each job stands for. Never by
`needs.<job>.result` or a called workflow's outputs: GitHub hands the dependents of a job it found no runner for the
undocumented result `abandoned`, and a caller may not be handed the outputs at all, which has kept a release of
Campfire's from its stores with every test passed.

The API names a job by the path of the workflows that called it, "<caller's job> / <job>". A *unit* is that path without
", again" and ", a third time" (a job and its later tries are one unit), and without the values in parentheses GitHub names
a matrix's legs by, each leg of which has to pass. The jobs that ask whether another got a runner are no unit's.
"""

import json
import re
import subprocess
import sys
import time

from unacquired_jobs import never_started

PASSED, SKIPPED, RUNNING, FAILED, UNACQUIRED, MISSING = "passed", "skipped", "running", "failed", "unacquired", "missing"
RETRY_SUFFIX = re.compile(r", (again|a third time)(?= \(|$)")
LEG_VALUES = re.compile(r" \(.*\)$")
API_ATTEMPTS = 5


def unit_and_leg(name, prefix=""):
    """The unit a job belongs to and the leg of it that it is, or None for a job of another caller's and an asker."""
    if not name.startswith(prefix):
        return None
    path = name[len(prefix):].split(" / ")
    if any(part.startswith("Ask ") for part in path):
        return None
    leg = " / ".join(RETRY_SUFFIX.sub("", part) for part in path)
    return LEG_VALUES.sub("", leg), leg


def state_of(jobs):
    """The state of one job by its tries."""
    if any(job.get("conclusion") == "success" for job in jobs):
        return PASSED
    if any(job.get("conclusion") is None for job in jobs):
        return RUNNING
    tried = [job for job in jobs if job["conclusion"] != "skipped"]
    if not tried:
        return SKIPPED
    return UNACQUIRED if all(never_started(job) for job in tried) else FAILED


def worst(states):
    for state in (FAILED, RUNNING, UNACQUIRED, MISSING, PASSED):
        if state in states:
            return state
    return SKIPPED


def units(jobs, prefix=""):
    """Each unit of the jobs under the prefix, with its state."""
    legs = {}
    for job in jobs:
        found = unit_and_leg(job.get("name", ""), prefix)
        if found is not None:
            unit, leg = found
            legs.setdefault(unit, {}).setdefault(leg, []).append(job)
    return {unit: worst({state_of(tries) for tries in of_unit.values()}) for unit, of_unit in legs.items()}


class GitHub:
    """The API, through the gh command, which needs GH_TOKEN with actions: read."""

    def __init__(self, repository, sleep=time.sleep):
        self.repository = repository
        self.sleep = sleep

    def _get(self, path, *options):
        for attempt in range(1, API_ATTEMPTS + 1):
            result = subprocess.run(["gh", "api", *options, f"repos/{self.repository}/{path}"], capture_output=True, text=True)
            if result.returncode == 0:
                return result.stdout
            print(f"The API didn't answer (try {attempt} of {API_ATTEMPTS}): {result.stderr.strip()}", file=sys.stderr)
            if attempt < API_ATTEMPTS:
                self.sleep(attempt * 15)
        raise RuntimeError(f"The API didn't answer for {path}.")

    def run(self, run_id):
        return json.loads(self._get(f"actions/runs/{run_id}"))

    def runs(self, workflow):
        """The newest runs of a workflow file, newest first."""
        return json.loads(self._get(f"actions/workflows/{workflow}/runs?per_page=30"))["workflow_runs"]

    def runs_of(self, workflow, sha):
        """The runs of a workflow file that tested the commit, a page of the newest."""
        return json.loads(self._get(f"actions/workflows/{workflow}/runs?head_sha={sha}&per_page=100"))["workflow_runs"]

    def jobs(self, run_id, attempt):
        lines = self._get(f"actions/runs/{run_id}/attempts/{attempt}/jobs?per_page=100", "--paginate", "--jq", ".jobs[]")
        return [json.loads(line) for line in lines.splitlines() if line.strip()]
