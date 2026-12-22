<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# benchmark

`KUBRIKO_CREATOR_BENCHMARK=true` times a 200-type project without Gradle (`CreatorBenchmarkTest`) and, with
`KUBRIKO_CREATOR_VERSION`, builds it for real (`CreatorBuildBenchmarkTest`; more Gradle arguments through
`KUBRIKO_CREATOR_BENCHMARK_ARGUMENTS`).

The same switch times the games Creator generates, in `:creator:scene-runtime`'s tests, which can run them
(`VillageBenchmarkTest`): a frame of the Village with 500 characters may take 0.25 ms, and with 300 of them sensing 200
Actors 0.75 ms, about 3.5 times what an M-series Mac needs, since the web is several times slower and drawing comes on
top. Sensing goes through a type's whole list for every Actor that asks, so the second number is where a slower lookup
shows first. That a frame allocates nothing is an ordinary test there.
