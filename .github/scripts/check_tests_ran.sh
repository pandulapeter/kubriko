#!/bin/bash

# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# Fails unless a test task ran enough tests in enough modules, since one that is disabled or skipped leaves its build green.
#
#     check_tests_ran.sh <test task> <the lowest number of modules> <the lowest number of tests>

set -eu
TASK="${1:?The name of the test task.}"
MINIMUM_MODULES="${2:?The lowest number of modules that have its results.}"
MINIMUM_TESTS="${3:?The lowest number of tests in them.}"
results=$(find . -path "*/build/test-results/$TASK/TEST-*.xml")
modules=$(echo "$results" | sed -n 's|/TEST-[^/]*$||p' | sort -u | wc -l | tr -d ' ')
tests=$(echo "$results" | while read -r file; do [ -z "$file" ] || sed -n 's/^<testsuite .* tests="\([0-9]*\)".*/\1/p' "$file"; done | awk '{ sum += $1 } END { print sum + 0 }')
echo "$TASK ran $tests tests in $modules modules."
if [ "$modules" -lt "$MINIMUM_MODULES" ] || [ "$tests" -lt "$MINIMUM_TESTS" ]; then
    echo "::error::$TASK ran less than $MINIMUM_TESTS tests in $MINIMUM_MODULES modules."
    exit 1
fi
