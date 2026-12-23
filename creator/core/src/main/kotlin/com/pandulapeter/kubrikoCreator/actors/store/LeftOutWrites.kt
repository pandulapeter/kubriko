/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.renaming
import com.pandulapeter.kubrikoCreator.actors.withCustomEventRenamed
import com.pandulapeter.kubrikoCreator.actors.withManagerRenamed
import com.pandulapeter.kubrikoCreator.actors.withNames
import com.pandulapeter.kubrikoCreator.actors.withOtherActorTypeRenamed

/**
 * Which writes can't be made because of others that can't: a rename is made whole or not at all, so when the file of the new
 * name can't be read, the old file stays, and so does everything that would have named the new one.
 */
internal object LeftOutWrites {

    /**
     * The subjects of [writes] to leave out, those [refused] first, each with the file it is left out for.
     */
    fun subjectsOf(writes: List<PendingWrite>, refused: Map<FailedWrite.Subject, UnreadableDefinitionException>): Map<FailedWrite.Subject, UnreadableDefinitionException> {
        if (refused.isEmpty()) return refused
        val leftOut = LinkedHashMap(refused)
        val renamedTo = writes.flatMapTo(HashSet()) { it.renamedTo }
        do {
            val count = leftOut.size
            writes.forEach { write ->
                val subject = write.subject ?: return@forEach
                if (subject in leftOut) return@forEach
                val cause = leftOut.entries.firstOrNull { (other, _) -> other in write.renamedTo || (other in renamedTo && write.isNaming(other)) } ?: return@forEach
                leftOut[subject] = cause.value
            }
        } while (leftOut.size > count)
        return leftOut
    }

    private fun PendingWrite.isNaming(subject: FailedWrite.Subject): Boolean = when (this) {
        is PendingWrite.Save -> definition.isNaming(subject)
        is PendingWrite.SaveDefinition<*> -> isDefinitionNaming(subject)
        else -> false
    }

    private fun PendingWrite.SaveDefinition<*>.isDefinitionNaming(subject: FailedWrite.Subject): Boolean {
        val block = definition as? EventDefinition
        // The Kotlin of a custom Block may name things too, as a type's does.
        if (block != null) return ProjectCustomBlocks.standIn(listOf(block)).isNaming(subject)
        return when (subject) {
            is FailedWrite.Subject.Type -> isChangedBy(renaming(NamedKind.TYPE, subject.name, otherThan(subject.name)))
            is FailedWrite.Subject.Definition -> isChangedBy(renaming(subject.kind.namedAs, subject.name, otherThan(subject.name)))
            is FailedWrite.Subject.Folder, FailedWrite.Subject.GeneratedCode -> false
        }
    }

    private fun BlockTypeDefinition.isNaming(subject: FailedWrite.Subject): Boolean = when (subject) {
        is FailedWrite.Subject.Type -> otherThan(subject.name).let { other -> withOtherActorTypeRenamed(subject.name, other) != this || withManagerRenamed(subject.name, other) != this }
        is FailedWrite.Subject.Definition -> otherThan(subject.name).let { other ->
            (if (subject.kind == DefinitionKinds.CUSTOM_EVENTS) withCustomEventRenamed(subject.name, other) else withNames(renaming(subject.kind.namedAs, subject.name, other))) != this
        }
        is FailedWrite.Subject.Folder, FailedWrite.Subject.GeneratedCode -> false
    }

    private fun otherThan(name: String) = "${name}Renamed"
}
