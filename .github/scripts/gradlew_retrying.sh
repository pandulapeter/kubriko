# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# Runs ./gradlew with the given arguments, and runs it again when it failed on a download or its daemon died, for every
# workflow. Maven Central answers the runners' shared addresses with 429 Too Many Requests now and then, and Gradle
# retries only 5xx answers, then disables the repository for the rest of the build. The runs again take Central's files
# from Google's mirror of it where it has them (maven_central_mirror.init.gradle), as the refusals can outlast every
# wait. The mirror is put into the Gradle user home until the script ends, rather than passed as an argument, so that the
# Gradle builds a test starts (Kubriko Creator's projects) use it too. A daemon the JVM
# crashed under (seen in Campfire's iOS release link, which ran on the same commit on a laptop) is run again at once, after
# the crash report's summary is printed, so a crash that repeats can be read in the log. A failure whose output names
# neither (a compilation, a test) is not retried; an artifact "not found" counts as a download, since Central has answered
# 404 for one it had held for weeks. Stdout and stderr come out merged.
#
#     bash .github/scripts/gradlew_retrying.sh ARGUMENTS ...
#
# Written for the bash 3.2 macOS ships and for Git Bash alike.

ATTEMPTS=3
NETWORK_ERROR="Could not (GET|HEAD) '|Received status code (408|429|5[0-9][0-9])|Read timed out|Connect timed out|Connection reset|Could not find [^ :]+:[^ :]+:[^ :]+"
DAEMON_CRASH="Gradle build daemon disappeared unexpectedly"
LOG="$(mktemp)"
MIRROR="${GRADLE_USER_HOME:-$HOME/.gradle}/init.d/kubriko_maven_central_mirror.init.gradle"
trap 'rm -f "$LOG" "$MIRROR"' EXIT

attempt=1
while true; do
    ./gradlew "$@" 2>&1 | tee "$LOG"
    status=${PIPESTATUS[0]}
    if [ "$status" -eq 0 ]; then
        exit 0
    fi
    if [ "$attempt" -ge "$ATTEMPTS" ]; then
        exit "$status"
    fi
    if grep -qF "$DAEMON_CRASH" "$LOG"; then
        # The summary is what precedes the first thread's stack: the signal, the frame, and the JVM's arguments.
        for report in hs_err_pid*.log; do
            [ -f "$report" ] || continue
            echo "::group::$report"
            sed '/^---------------  T H R E A D/q' "$report"
            echo "::endgroup::"
            rm -f "$report"
        done
        echo "::warning::Gradle's daemon crashed (attempt $attempt of $ATTEMPTS); trying again."
        attempt=$((attempt + 1))
        continue
    fi
    if ! grep -qE "$NETWORK_ERROR" "$LOG"; then
        exit "$status"
    fi
    delay=$((attempt * 60))
    echo "::warning::Gradle failed on a download (attempt $attempt of $ATTEMPTS); trying again in ${delay}s."
    sleep "$delay"
    attempt=$((attempt + 1))
    mkdir -p "$(dirname "$MIRROR")"
    cp "$(dirname "$0")/maven_central_mirror.init.gradle" "$MIRROR"
done
