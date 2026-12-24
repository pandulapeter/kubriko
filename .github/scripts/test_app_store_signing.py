# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import http.client
import io
import unittest
import urllib.error

from app_store_signing import is_worth_repeating


def answered(code):
    error = urllib.error.HTTPError("https://example.com", code, "", {}, io.BytesIO())
    error.close()
    return error


class RepeatedRequestsTest(unittest.TestCase):

    def test_a_question_the_network_or_the_service_failed_is_asked_again(self):
        for error in (answered(503), answered(429), TimeoutError(), ConnectionResetError(), http.client.RemoteDisconnected()):
            self.assertTrue(is_worth_repeating("GET", error))

    def test_an_answer_is_final(self):
        for code in (401, 403, 404, 409):
            self.assertFalse(is_worth_repeating("GET", answered(code)))

    def test_a_change_is_never_made_twice(self):
        for method in ("POST", "PATCH", "DELETE"):
            self.assertFalse(is_worth_repeating(method, TimeoutError()))


if __name__ == "__main__":
    unittest.main()
