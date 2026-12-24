# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Says whether App Store Connect already has a build, so that another attempt of a release doesn't build and upload it again,
which App Store Connect refuses: prints `uploaded=true` or `uploaded=false` for $GITHUB_OUTPUT. A build it refused counts
too, since its number can't be used again; app_store_submission.py then fails with the reason.

    app_store_has_build.py <bundle identifier> <IOS | MAC_OS> <version> <build number>

Reads the same environment as app_store_signing.py.
"""

import sys

from app_store_signing import request
from app_store_submission import find_app


def has_build(bundle_identifier, platform, version, build_number):
    app = find_app(bundle_identifier)
    return bool(request(
        "GET", f"/builds?filter[app]={app['id']}&filter[version]={build_number}"
        f"&filter[preReleaseVersion.version]={version}&filter[preReleaseVersion.platform]={platform}&fields[builds]=version",
    )["data"])


if __name__ == "__main__":
    if len(sys.argv) != 5:
        sys.exit(__doc__.strip().split("\n\n")[1].strip())
    print(f"uploaded={'true' if has_build(*sys.argv[1:]) else 'false'}")
