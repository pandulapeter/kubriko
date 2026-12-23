# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# A Kubriko instance registers at most one Manager per class, so every Manager subclass must stay a class of its own.
# Class merging would otherwise give two Managers one class, and one of them would be dropped.
# Unused Managers can still be removed, and all of them renamed.
-keep,allowobfuscation,allowshrinking class * extends com.pandulapeter.kubriko.manager.Manager

# Actors are told apart by their class as well: a scene holds one of each Unique class, a shader passes for a duplicate of
# another of its class, saved scenes name each class, and actorsOfType and collisions look for the instances of one.
-keep,allowobfuscation,allowshrinking class * implements com.pandulapeter.kubriko.actor.Actor

# The particles plugin pools the states of its particles by their class.
-keep,allowobfuscation,allowshrinking class * extends com.pandulapeter.kubriko.particles.ParticleEmitter$ParticleState
