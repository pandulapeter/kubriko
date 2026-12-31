# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Fails on a WAV file Android can't play whole: SoundPool loads none with a sample rate above 48 kHz on Android 10, and on
every version keeps only the first megabyte of a sound, decoded to 16 bits, both without the other platforms showing it.

A sound compressed in blocks, such as ADPCM, has only its sample rate judged, not its length.

With paths it checks those files, without them every tracked WAV file; exits 1 on any finding.
"""

import os
import struct
import subprocess
import sys

MAXIMUM_SAMPLE_RATE = 48_000
MAXIMUM_DECODED_SIZE = 1024 * 1024


def chunks(data):
    """(name, start, size) of every chunk of a RIFF file, in order; the size is the header's, whatever the file holds."""
    position = 12
    while position + 8 <= len(data):
        size = struct.unpack_from("<I", data, position + 4)[0]
        yield data[position:position + 4], position + 8, size
        # Chunks are padded to an even size.
        position += 8 + size + size % 2


def problem(data):
    """Why Android can't play the WAV file holding `data` whole, or None."""
    if data[:4] != b"RIFF" or data[8:12] != b"WAVE":
        return "is not a WAV file"
    found = {name: (start, size) for name, start, size in chunks(data)}
    if b"fmt " not in found or b"data" not in found or found[b"fmt "][0] + 16 > len(data):
        return "has no format or no samples"
    channels, sample_rate, _, frame_size, sample_bits = struct.unpack_from("<HIIHH", data, found[b"fmt "][0] + 2)
    if sample_rate > MAXIMUM_SAMPLE_RATE:
        return f"has a sample rate of {sample_rate} Hz, above {MAXIMUM_SAMPLE_RATE}, which Android 10 can't load"
    if frame_size == 0 or frame_size != channels * ((sample_bits + 7) // 8):
        return None
    # One recorded into a pipe has no size, or an endless one.
    start, size = found[b"data"]
    decoded_size = min(size or len(data), len(data) - start) // frame_size * channels * 2
    if decoded_size > MAXIMUM_DECODED_SIZE:
        return f"is {decoded_size} bytes decoded, of which Android plays the first {MAXIMUM_DECODED_SIZE}"
    return None


def findings(paths):
    """A line for every file of `paths` Android can't play whole."""
    lines = []
    for path in paths:
        with open(path, "rb") as file:
            reason = problem(file.read())
        if reason:
            lines.append(f"{path} {reason}")
    return lines


def tracked_wav_files():
    """Every WAV file git tracks but those deleted from the disk, which a commit of something else leaves staged."""
    output = subprocess.run(["git", "ls-files", "-z"], check=True, capture_output=True, text=True).stdout
    return [path for path in output.split("\0") if path.lower().endswith(".wav") and os.path.exists(path)]


def main():
    lines = findings(sys.argv[1:] or tracked_wav_files())
    print("\n".join(lines), file=sys.stderr, end="\n" if lines else "")
    return 1 if lines else 0


if __name__ == "__main__":
    sys.exit(main())
