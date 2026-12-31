#!/bin/bash

# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# Opens every entry of the Showcase on the one connected Android device or emulator, plays with each a little, and fails if the entry
# doesn't open, or the app crashes, stops responding, stops drawing, or closes, and if a game runs on under the notification shade. The app
# has to be installed: the release build, whose shrinking is worth checking.
#
#     android_smoke.sh <folder for the screenshots and the log>

set -u
OUTPUT="${1:?Where the screenshots and the log go.}"
PACKAGE="com.pandulapeter.kubrikoShowcase"
SECONDS_PER_ENTRY="${SECONDS_PER_ENTRY:-6}"
DRAWING_ATTEMPTS=15
DRAWN_FRAMES=5
# The entry whose pausing is checked, one that draws all the time it runs.
PAUSING_ENTRY="performance"
LINKS="app/shared/src/commonMain/kotlin/com/pandulapeter/kubrikoShowcase/implementation/ShowcaseDeeplink.kt"
mkdir -p "$OUTPUT"
failures=0

fail() {
    echo "::error::$1"
    failures=$((failures + 1))
}

# Runs a command again if the connection to the emulator was lost, which happens for a moment on GitHub's runners. What the app does never
# leads to that, so an entry that crashed or closed isn't given another try.
adb() {
    local attempt code=1 answer errors
    answer=$(mktemp)
    errors=$(mktemp)
    for attempt in 1 2 3 4 5; do
        command adb "$@" > "$answer" 2> "$errors"
        code=$?
        [ "$code" -ne 0 ] && grep -qE "device offline|device '.*' not found|no devices/emulators found" "$errors" || break
        sleep 3
    done
    cat "$answer"
    cat "$errors" >&2
    rm -f "$answer" "$errors"
    return "$code"
}

# Where the button is that starts each game, on the screen the script sets. Nothing here notices a tap that missed, after which the
# game's menu is played with instead: the -played screenshots tell.
start_game() {
    case "$1" in
        wallbreaker) adb shell input tap 414 1358 ;;
        space-squadron) adb shell input tap 385 1434 ;;
        annoyed-penguins) adb shell input tap 320 1985 ;;
        blockys-journey) adb shell input tap 540 2015 ;;
    esac
    sleep 3
}

# What a player does: a touch, a drag, and keys. Space only where it fires, since it may press a button that leaves the game elsewhere,
# and no gamepad's keys, which Android turns into those that press buttons without a gamepad. Nothing where a touch may open a link.
play() {
    case "$1" in about | licenses) return ;; esac
    adb shell input tap 540 1000
    adb shell input swipe 300 1200 800 900 300
    adb shell input keyboard keyevent KEYCODE_W KEYCODE_A
    adb shell input keyboard keyevent --longpress KEYCODE_D
    [ "$1" != space-squadron ] || adb shell input keyboard keyevent KEYCODE_SPACE KEYCODE_SPACE
}

drawn_frames() {
    adb shell dumpsys gfxinfo "$PACKAGE" | tr -d '\r' | sed -n 's/^Total frames rendered: *//p' | head -1
}

# Whether the emulator's own system stopped responding since the entry was opened, which may leave the app behind something else. The app
# itself is looked for by its package.
has_system_hung() {
    adb logcat -d | tr -d '\r' | grep -qE "ANR in (system|com\.android\.systemui)( |$)"
}

# GitHub's emulators may take two seconds for a frame, or not answer for a while, so an entry is given time, and has to draw a few
# frames, more than its last touch and key could still be owed.
is_drawing() {
    before=""
    after=""
    local attempt
    # Lets what the last touch and key had drawn come to an end.
    sleep 2
    for attempt in $(seq 1 "$DRAWING_ATTEMPTS"); do
        after=$(drawn_frames)
        before="${before:-$after}"
        [ -n "$after" ] && [ "$after" -ge $((before + DRAWN_FRAMES)) ] && return
        sleep 2
    done
    return 1
}

# Every entry but the ones that are only text keeps drawing by itself.
check_drawing() {
    case "$1" in about | licenses) return ;; esac
    local before after
    is_drawing && return
    if has_system_hung; then
        echo "The emulator's system stopped responding, so $1 is opened again."
        adb shell am start -W -n "$PACKAGE/.KubrikoShowcaseActivity" > /dev/null
        is_drawing && return
    fi
    fail "$1 stopped drawing after it was left and opened again (${before:-no} and then ${after:-no} frames)."
}

# Saves what was logged since the entry was opened. adb now and then hands out only the beginning and calls that a success, which would
# hide a crash, so a line of its own tells where the log ends.
save_log() {
    local log="$1" end="End of the log $RANDOM$RANDOM" attempt
    adb shell log -t KubrikoSmoke "'$end'"
    for attempt in 1 2 3 4 5; do
        adb logcat -d > "$log"
        grep -q "KubrikoSmoke: $end" "$log" && return
        sleep 2
    done
    return 1
}

# Whether the app has stopped drawing, once what was under way is drawn.
is_still() {
    before=""
    after=""
    local attempt
    for attempt in 1 2 3 4 5; do
        before=$(drawn_frames)
        sleep 4
        after=$(drawn_frames)
        [ -n "$after" ] && [ "$after" = "$before" ] && return
    done
    return 1
}

# Under the notification shade the Activity stays resumed, so that the engine has to see that the game is covered.
check_pausing() {
    local before after
    adb shell cmd statusbar expand-notifications
    is_still || fail "$1 kept running under the notification shade (${before:-no} and then ${after:-no} frames)."
    adb exec-out screencap -p > "$OUTPUT/$1-shade.png"
    adb shell cmd statusbar collapse
    is_drawing || fail "$1 didn't go on after the notification shade was closed (${before:-no} and then ${after:-no} frames)."
}

check() {
    local entry="$1" process="$2" log="$OUTPUT/$1.log"
    save_log "$log" || fail "The log of $entry could not be read to its end."
    adb exec-out screencap -p > "$OUTPUT/$entry.png"
    local shown
    shown=$(sed -n 's/.*KubrikoShowcase: Showing //p' "$log" | tr -d '\r' | tail -1)
    [ "$shown" = "$entry" ] || fail "Instead of $entry, ${shown:-nothing} is open."
    if grep -qE "FATAL EXCEPTION|Fatal signal|ANR in $PACKAGE" "$log"; then
        grep -E -A 30 "FATAL EXCEPTION|Fatal signal|ANR in $PACKAGE" "$log" | head -60
        fail "$entry crashed or stopped responding."
    elif [ "$(adb shell pidof "$PACKAGE" | tr -d '\r')" != "$process" ]; then
        fail "$entry closed the app."
    else
        echo "$entry works."
    fi
}

# A chatty entry would push the line that names it out of the default buffer.
adb logcat -G 16M
adb shell wm size 1080x2400
adb shell wm density 420
# Without it a phone's first hidden system bars explain themselves on top of the game.
adb shell settings put secure immersive_mode_confirmations confirmed
# The emulator's system may stop responding, and the dialog that tells would take the focus from the app until somebody answers it.
adb shell settings put global hide_error_dialogs 1
entries=$(sed -n 's/.*ShowcaseEntry\..* -> "\(.*\)"$/\1/p' "$LINKS")
[ -n "$entries" ] || { echo "::error::Found no entries in $LINKS."; exit 1; }
for entry in $entries; do
    adb logcat -c
    adb shell am start -W -S -n "$PACKAGE/.KubrikoShowcaseActivity" --es deeplink "$entry" > /dev/null
    sleep "$SECONDS_PER_ENTRY"
    process=$(adb shell pidof "$PACKAGE" | tr -d '\r')
    if [ -z "$process" ]; then
        check "$entry" "a running one"
        continue
    fi
    start_game "$entry"
    play "$entry"
    adb exec-out screencap -p > "$OUTPUT/$entry-played.png"
    # Losing the focus and coming back is when sounds, inputs, and the frame loop stop and start.
    adb shell input keyevent KEYCODE_HOME
    sleep 2
    adb shell am start -W -n "$PACKAGE/.KubrikoShowcaseActivity" > /dev/null
    sleep 2
    play "$entry"
    check_drawing "$entry"
    [ "$entry" != "$PAUSING_ENTRY" ] || check_pausing "$entry"
    # The system takes five seconds to tell that the app doesn't respond to the last input.
    sleep 5
    check "$entry" "$process"
done
echo "$(echo "$entries" | wc -w | tr -d ' ') entries, $failures failures."
[ "$failures" -eq 0 ]
