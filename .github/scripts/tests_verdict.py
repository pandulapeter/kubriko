# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Tells whether the jobs of tests.yml passed, for a release that may only go on if they did. Prints `passed=true` or `passed=false` for
$GITHUB_OUTPUT, and what stands in the way to the error output.

Every job has to have succeeded, but for the ones given as --either, the tries of one job, one of which is enough, and the ones given as
--full-only, which may be skipped unless --full is true. A job nobody told this about has to have succeeded too, and so has a full run's
every job: one that was skipped by mistake is what a release has to be kept from.

    tests_verdict.py --needs '<toJSON(needs)>' --full true --either a,b,c --full-only d,e
"""

import argparse
import json
import sys


def problems(results, is_full, either, full_only):
    """The reasons not to go on, by the results of the jobs."""
    missing = [name for name in [*either, *full_only] if name not in results]
    found = [f"{name} is not among the jobs." for name in missing]
    if either and not any(results.get(name) == "success" for name in either):
        found.append(f"None of {', '.join(either)} succeeded.")
    for name, result in results.items():
        if name in either or result == "success":
            continue
        if name in full_only and result == "skipped" and not is_full:
            continue
        found.append(f"{name} ended {result}.")
    return found


def names(value):
    return [name for name in value.split(",") if name]


def main(arguments):
    parser = argparse.ArgumentParser()
    parser.add_argument("--needs", required=True)
    parser.add_argument("--full", required=True, choices=["true", "false"])
    parser.add_argument("--either", type=names, default=[])
    parser.add_argument("--full-only", type=names, default=[])
    options = parser.parse_args(arguments)
    results = {name: job.get("result") for name, job in json.loads(options.needs).items()}
    found = problems(results, options.full == "true", options.either, options.full_only)
    for problem in found:
        print(problem, file=sys.stderr)
    print(f"passed={'false' if found else 'true'}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
