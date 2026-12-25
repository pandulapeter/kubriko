/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import com.pandulapeter.kubrikoCreator.foundation.DomainText

/**
 * Why a name can't be used for an Actor or Manager type, a Property, a Timer, a state, a custom Block, a custom Event, a Scene, a page, a document, or a folder:
 * one entry per rule, so that each rejection names the rule the name actually breaks.
 */
public enum class NameProblem(override val english: String) : DomainText {
    NAME_EMPTY("Give it a name."),
    NAME_LETTER_BEYOND_A_TO_Z("Use only the letters a to z, without accents, since the name becomes part of the game's code or files."),
    NAME_RESERVED_ON_WINDOWS("Windows keeps that name for a device, so no file or folder can have it. Try another one."),
    NAME_KEYWORD("That word means something in Kotlin, the language of the game's code, so it can't be a name there. Try another one."),
    PATH_PART_EMPTY("Put a name on both sides of every /."),
    FOLDER_FIRST_CHARACTER("Start with a letter or a number."),
    FOLDER_CHARACTERS("Use only letters, numbers, spaces, dashes, and underscores."),
    FOLDER_END_SPACE("Don't end with a space."),
    PROPERTY_FIRST_CHARACTER("A Property's name starts with a lowercase letter, like score or isAlive."),
    PROPERTY_CHARACTERS("A Property's name uses only letters and numbers, with no spaces or other signs."),
    PROPERTY_RESERVED("That name is already used by the generated code. Try another one."),
    PROPERTY_TAKEN("This type already has a Property with that name, or one differing only in capital letters."),
    TIMER_FIRST_CHARACTER("A Timer's name starts with a lowercase letter, like spawnEnemy."),
    TIMER_CHARACTERS("A Timer's name uses only letters and numbers, with no spaces or other signs."),
    STATE_FIRST_CHARACTER("A state's name starts with a lowercase letter, like fleeing."),
    STATE_CHARACTERS("A state's name uses only letters and numbers, with no spaces or other signs."),
    STATE_TAKEN("This Actor type's family already has a state with that name, or one differing only in capital letters."),
    ROUTINE_FIRST_CHARACTER("A routine's name starts with a lowercase letter, like patrol."),
    ROUTINE_CHARACTERS("A routine's name uses only letters and numbers, with no spaces or other signs."),
    RULE_GROUP_FIRST_CHARACTER("A group of rules is named starting with a lowercase letter, like danger."),
    RULE_GROUP_CHARACTERS("A group of rules is named with only letters and numbers, with no spaces or other signs."),
    CARRIED_ACTOR_FIRST_CHARACTER("What a state calls the Actor it carries starts with a lowercase letter, like scarer."),
    CARRIED_ACTOR_CHARACTERS("What a state calls the Actor it carries uses only letters and numbers, with no spaces or other signs."),
    CUSTOM_BLOCK_FIRST_CHARACTER("A custom Block's name starts with a lowercase letter, like explode."),
    CUSTOM_BLOCK_CHARACTERS("A custom Block's name uses only letters and numbers, with no spaces or other signs."),
    CUSTOM_BLOCK_RESERVED("That name is already used by the generated code (names starting with on, get, set, or is followed by a capital letter are too, and so are ones like notifyEnemyAdded and notifyEnemyRemoved). Try another one."),
    CUSTOM_BLOCK_TAKEN("This type already has a custom Block with that name, or one differing only in capital letters."),
    TYPE_BASE_SUFFIX("Names ending in \"Base\" are kept for the classes Kubriko Creator generates for parent types. Pick another one."),
    TYPE_FIRST_CHARACTER("Start with an uppercase letter, like Player or Enemy2."),
    TYPE_CHARACTERS("Use only letters and numbers, with no spaces or other signs, like Player or Enemy2."),
    TYPE_RESERVED("That name is used by Kubriko itself. Pick another one."),
    TYPE_TAKEN("There's already an Actor type, a Manager type, a custom Event, or a member of the cast with that name."),
    CUSTOM_EVENT_RESERVED("Names starting with CollisionWith are kept for the code Kubriko Creator generates for collisions. Pick another one."),
    CUSTOM_EVENT_TAKEN("There's already a custom Event, an Actor type, a Manager type, or a member of the cast with that name, or one differing only in capital letters."),
    CAST_MEMBER_TAKEN("There's already a member of the cast, an Actor type, a Manager type, or a custom Event with that name, or one differing only in capital letters."),
    CAST_MEMBER_READS_AS_NOTE("What someone called Note says would read as a note. Pick another name."),
    BEAT_TAKEN("There's already a beat with that name in one of the project's storylines, or one differing from it only in capital letters."),
    CONVERSATION_TAKEN("There's already a conversation with that name, or one differing from it only in capital letters."),
    SCENE_FIRST_CHARACTER("Start the Scene's name, and every folder in it, with a letter or a number."),
    SCENE_CHARACTERS("Use only letters, numbers, dashes, and underscores, like level-1, with a / between folders."),
    PAGE_NAME_TOO_LONG("A page's name, with its folders, can be at most %1\$s characters long."),
    FILE_PATH_TOO_LONG("A file's path can be at most %1\$s characters long."),
    DOCUMENT_NOT_MARKDOWN("A document's name ends with .md."),
    DOCUMENT_IN_SCREENPLAY("The screenplay folder holds pages, not documents. Choose another folder."),
    FILE_IN_LEFT_OUT_FOLDER("Kubriko Creator leaves build and tool folders out, so a file can't go in one. Choose another folder."),
    FILE_FIRST_CHARACTER("Start the file's name, and every folder it's in, with a letter or a number."),
    FILE_CHARACTERS("Use only letters, numbers, spaces, dots, dashes, and underscores in the file's name and its folders."),
    RESOURCE_FIRST_CHARACTER("Start the file's name, and every folder it's in, with a letter or a number."),
    RESOURCE_CHARACTERS("Use only letters, numbers, dashes, and underscores in the file's name and its folders, like ball-red."),
    FILE_OF_A_LIST("Scenes, pages, documents, sprites, fonts, sounds, and music are made in lists of their own. Give the file another ending, or put it in another folder."),
    FILE_NOT_TEXT("Kubriko Creator edits a file as text by its ending. Give the name one, like .txt, .json, or .properties."),
    KOTLIN_FOLDER("Name a folder of Kotlin files with letters, numbers, and underscores, starting with a letter, since it becomes part of their package."),
    FILE_FOLDER_END("Don't end a folder's name with a space or a dot, which Windows drops."),
}
