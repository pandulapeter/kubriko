# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import contextlib
import io
import os
import struct
import subprocess
import tempfile
import unittest
import wave

from check_wav_files import findings, problem, tracked_wav_files


def wav(sample_rate=48_000, channels=2, sample_width=2, frames=10):
    file = io.BytesIO()
    with wave.open(file, "wb") as writer:
        writer.setnchannels(channels)
        writer.setsampwidth(sample_width)
        writer.setframerate(sample_rate)
        writer.writeframes(bytes(frames * channels * sample_width))
    return file.getvalue()


class CheckWavFilesTest(unittest.TestCase):

    def test_a_sample_rate_of_48_khz_passes_and_one_above_it_fails(self):
        self.assertIsNone(problem(wav(48_000)))
        self.assertIn("48001 Hz", problem(wav(48_001)))
        self.assertIn("192000 Hz", problem(wav(192_000)))

    def test_a_sound_of_a_megabyte_passes_and_one_above_it_fails(self):
        self.assertIsNone(problem(wav(frames=262_144)))
        self.assertIn("1048580 bytes decoded", problem(wav(frames=262_145)))

    def test_the_size_is_that_of_the_16_bit_samples_it_is_decoded_to(self):
        self.assertIsNone(problem(wav(sample_width=3, frames=262_144)))
        self.assertIsNotNone(problem(wav(sample_width=1, frames=262_145)))

    def test_the_format_is_found_after_other_chunks_an_odd_one_included(self):
        data = wav(96_000)
        self.assertIn("96000 Hz", problem(data[:12] + b"LIST" + struct.pack("<I", 3) + b"abc\0" + data[12:]))

    def test_a_sound_without_a_known_size_is_as_long_as_its_file(self):
        for size in (0, 0xFFFFFFFF):
            for frames, passes in ((10, True), (262_145, False)):
                data = bytearray(wav(frames=frames))
                struct.pack_into("<I", data, 40, size)
                self.assertEqual(passes, problem(bytes(data)) is None, (size, frames))

    def test_only_the_sample_rate_of_a_sound_compressed_in_blocks_is_judged(self):
        for sample_rate, passes in ((44_100, True), (96_000, False)):
            data = bytearray(wav(sample_rate, channels=1, frames=600_000))
            struct.pack_into("<H", data, 20, 0x11)
            struct.pack_into("<HH", data, 32, 1024, 4)
            self.assertEqual(passes, problem(bytes(data)) is None, sample_rate)

    def test_what_is_no_wav_file_fails(self):
        self.assertIn("not a WAV file", problem(b"ID3"))
        self.assertIn("no format", problem(b"RIFF\0\0\0\0WAVE"))


class TrackedWavFilesTest(unittest.TestCase):

    def test_a_tracked_file_deleted_from_the_disk_is_left_out(self):
        with tempfile.TemporaryDirectory() as folder, contextlib.chdir(folder):
            environment = {name: value for name, value in os.environ.items() if not name.startswith("GIT_")}
            for name in ("kept.wav", "deleted.wav"):
                with open(name, "wb") as file:
                    file.write(wav())
            subprocess.run(["git", "init", "--quiet"], check=True, env=environment)
            subprocess.run(["git", "add", "."], check=True, env=environment)
            os.remove("deleted.wav")
            self.assertEqual(["kept.wav"], tracked_wav_files())
            self.assertEqual([], findings(tracked_wav_files()))


if __name__ == "__main__":
    unittest.main()
