# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import io
import struct
import unittest
import wave

from check_wav_files import problem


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

    def test_what_is_no_wav_file_fails(self):
        self.assertIn("not a WAV file", problem(b"ID3"))
        self.assertIn("no format", problem(b"RIFF\0\0\0\0WAVE"))


if __name__ == "__main__":
    unittest.main()
