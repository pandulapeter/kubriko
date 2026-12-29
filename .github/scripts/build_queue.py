#!/usr/bin/env python3
# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.
"""Runs a command once it is its turn among every worktree of the clone.

`build_queue.py build <command>`: one build at a time, since all of them share one Kotlin daemon (gradle.properties). While
a change lands, the next turn is the landing's, whoever else is in line. A build started by another is part of it.
`build_queue.py landing <command>`: the one landing under way (.githooks/land), so that nothing is checked against a main
that another landing is about to move.

The locks are the system's, on files in the git common directory: whatever ends their holder frees them.
"""

import fcntl
import os
import signal
import subprocess
import sys
import time

POLL = float(os.environ.get("KUBRIKO_QUEUE_POLL", "3"))


def taken(path):
    """The open file that holds the lock at [path] until it is closed, or None while another process holds it."""
    file = open(path, "a")
    try:
        fcntl.flock(file, fcntl.LOCK_EX | fcntl.LOCK_NB)
        return file
    except OSError:
        file.close()
        return None


def turn(kind, folder):
    """The lock of [kind], or None while it is not its turn."""
    if kind == "build" and not os.environ.get("KUBRIKO_LANDING"):
        landing = taken(os.path.join(folder, "landing"))
        if not landing:
            return None
        landing.close()
    return taken(os.path.join(folder, kind))


def main(kind, command):
    if kind == "build" and os.environ.get("KUBRIKO_BUILD"):
        os.execvp(command[0], command)
    common = subprocess.run(["git", "rev-parse", "--path-format=absolute", "--git-common-dir"], check=True, capture_output=True, text=True)
    folder = os.path.join(common.stdout.strip(), "build-queue")
    os.makedirs(folder, exist_ok=True)
    lock = turn(kind, folder)
    if not lock:
        print("Waiting for another change to land." if kind == "landing" else
              "Waiting for another build or landing of this clone.", file=sys.stderr, flush=True)
    while not lock:
        time.sleep(POLL)
        lock = turn(kind, folder)
    os.environ[f"KUBRIKO_{kind.upper()}"] = "1"
    # The lock is not inherited (PEP 446): the daemon Gradle leaves behind would hold it for as long as it lives.
    process = subprocess.Popen(command)
    signal.signal(signal.SIGTERM, lambda *_: process.terminate())
    signal.signal(signal.SIGINT, signal.SIG_IGN)
    status = process.wait()
    return status if status >= 0 else 128 - status


if __name__ == "__main__":
    if len(sys.argv) < 3 or sys.argv[1] not in ("build", "landing"):
        print(__doc__, file=sys.stderr)
        sys.exit(2)
    sys.exit(main(sys.argv[1], sys.argv[2:]))
