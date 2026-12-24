# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Names the legs of a matrix, or the one job, that never got a runner, so that a workflow can run them again.

GitHub gives up on a job it finds no hosted runner for after a quarter of an hour ("The job was not acquired by Runner
of type hosted even after multiple attempts") and cancels it without a step run: macOS runners have run short often
enough to cost the nightly tests their published artifacts check. Such a leg is worth a second try; one that ran and
failed is not, so a single leg that failed any other way (or is missing) retries nothing, and the run fails as it would
have.

The plan is the matrix's `include` list, each entry with the `title` its job is named by; the jobs are the run
attempt's as the API lists them (`gh api --paginate .../attempts/N/jobs --jq '.jobs[]'`, one object a line), where a
job of a called workflow is named "<caller's job> / <title>". Prints `include=<the entries to run again>` for
$GITHUB_OUTPUT, without their titles (GitHub adds the matrix values to the second try's name), `[]` when there are
none, and `retry=true` or `retry=false`. Given a `--title` instead of a plan, prints only the latter, for the job of that
name or for a second try's legs, which GitHub names by it and their values in parentheses: `true` when any of them never
started and no other failed.

    unacquired_jobs.py --plan '<json>' --jobs jobs.jsonl
    unacquired_jobs.py --title 'Build and Publish' --jobs jobs.jsonl

The API may not know yet how a job just cancelled ended, though its dependents already run: where one of the jobs has no
conclusion it exits 75 having printed nothing, for the caller to ask again. Each job a workflow retries has a name of its
own in the whole run, since it is found by the last name of its path.

Asked of the API, not of `needs.<job>.result`: GitHub hands its dependents such a job's result as `abandoned`, a value
its documentation does not list (the API says `cancelled`), and it never says whether the job started.
"""

import argparse
import json
import sys

NOT_SETTLED = 75


def find_job(jobs, title):
    matches = [job for job in jobs if job.get("name") == title or job.get("name", "").endswith(f" / {title}")]
    return matches[-1] if matches else None


def never_started(job):
    return job.get("conclusion") == "cancelled" and not job.get("runner_name") and not job.get("steps")


def entries_to_retry(plan, jobs):
    """Returns the entries to run again and the reason, when there is one, that none are."""
    retry = []
    for entry in plan:
        job = find_job(jobs, entry["title"])
        if job is None:
            return [], f"{entry['title']} is not among the run's jobs."
        if job.get("conclusion") == "success":
            continue
        if not never_started(job):
            return [], f"{entry['title']} ran and ended {job.get('conclusion')}."
        retry.append(entry)
    return retry, None


def jobs_titled(jobs, title):
    """The job called title, or the legs of a matrix GitHub names `title (value, …)`."""
    leaves = [(job.get("name", "").split(" / ")[-1], job) for job in jobs]
    return [job for leaf, job in leaves if leaf == title or leaf.startswith(f"{title} (")]


def unsettled(jobs):
    """The names of the jobs the API doesn't say have ended yet."""
    return [job["name"] for job in jobs if job is not None and job.get("conclusion") is None]


def is_worth_retrying(jobs):
    """Whether any of the jobs never started, and every other one passed."""
    return any(never_started(job) for job in jobs) and all(never_started(job) or job.get("conclusion") == "success" for job in jobs)


def main(arguments):
    parser = argparse.ArgumentParser()
    what = parser.add_mutually_exclusive_group(required=True)
    what.add_argument("--plan")
    what.add_argument("--title")
    parser.add_argument("--jobs", required=True)
    options = parser.parse_args(arguments)
    with open(options.jobs, encoding="utf-8") as file:
        jobs = [json.loads(line) for line in file if line.strip()]
    # A job a condition skipped never ran, and a workflow called twice in one run skips the same names in each call.
    jobs = [job for job in jobs if job.get("conclusion") != "skipped"]
    plan = None if options.title else json.loads(options.plan)
    judged = jobs_titled(jobs, options.title) if options.title else [find_job(jobs, entry["title"]) for entry in plan]
    pending = unsettled(judged)
    if pending:
        print(f"Not ended yet as the API has it: {', '.join(pending)}.", file=sys.stderr)
        return NOT_SETTLED
    if options.title:
        should_retry = is_worth_retrying(judged)
    else:
        retry, reason = entries_to_retry(plan, jobs)
        if reason:
            print(f"Nothing is run again: {reason}", file=sys.stderr)
        for entry in retry:
            print(f"::warning::{entry['title']} got no runner; it runs again.", file=sys.stderr)
        legs = [{key: value for key, value in entry.items() if key != "title"} for entry in retry]
        print(f"include={json.dumps(legs, separators=(',', ':'))}")
        should_retry = bool(retry)
    print(f"retry={'true' if should_retry else 'false'}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
