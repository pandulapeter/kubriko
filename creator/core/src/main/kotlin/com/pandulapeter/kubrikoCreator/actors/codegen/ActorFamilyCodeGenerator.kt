/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeNaming
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendPropertyFields
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator.GENERATED_PACKAGE
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator.appendLook
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator.appendSavedState
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.eventCode
import com.pandulapeter.kubrikoCreator.actors.codegen.EventFunctions.appendFunction
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.sprites.sheetOf

/**
 * Turns an Actor type that has a parent or children into Kotlin that inherits as the Actor types do. The topmost Actor
 * type of a family gets an abstract base class (`EnemyBase`) with everything the whole family does, each Event an `open`
 * hook; a type with children gets a base class of its own that overrides the hooks of its Events; and every type gets a
 * final class that keeps its state, holds its look, and builds its collision mask. "Run the parent's Event" is the `super`
 * call of the hook.
 */
internal object ActorFamilyCodeGenerator {

    /**
     * @param families The families of the project, which [definition] is a member of.
     */
    fun generate(
        definition: ActorTypeDefinition,
        packageName: String,
        families: GeneratedFamilies,
    ): String {
        val family = families.family
        val name = definition.name
        val generatedFamily = families.of(name)
        val root = generatedFamily.root
        val rootScope = generatedFamily.rootScope
        val features = generatedFamily.features
        val role = ActorClassEmitter.Role.FAMILY_ROOT
        val hookOf = { event: EventDefinition -> EventFunctions.of(event, rootScope) }
        val ownScope = generatedFamily.scopeOf(name)
        val ruleGroups = RuleGroupCode(family) { generatedFamily.scopeOf(it) }
        val imports = definition.events.filter { hookOf(it) != null }
            .fold(BlockCode.NONE) { code, event -> code + eventCode(event.blocks, event.type, ownScope.forEvent(event)) }
            .imports.toMutableSet()
        val code = buildString {
            if (name == root) {
                with(ActorClassEmitter(features, role, rootScope, family, imports) { generatedFamily.scopeOf(it) }) { appendClass(definition, family.propertiesOf(name), packageName, sheet = null) }
                appendLine()
            } else if (family.hasChildren(name)) {
                appendBase(definition, family, features, hookOf, imports, ruleGroups) { generatedFamily.scopeOf(name, it) }
                appendLine()
            }
            appendConcrete(definition, family, features, MaskBody.of(definition, families.actedOn.actsOn(name), family), families.spriteSheets.sheetOf(family.appearanceOf(name)), hookOf, packageName, imports, ruleGroups, canMove = features.isSolid && SolidCode.canMove(name, families)) { generatedFamily.scopeOf(name, it) }
        }
        return GeneratedFile.withHeader(" from ${DefinitionPaths.definitionPath(definition)}", buildString {
            appendLine("package $packageName.$GENERATED_PACKAGE")
            appendLine()
            imports.map { KotlinBodies.resolvedImport(it, packageName) }.sorted().forEach { appendLine("import $it") }
            appendLine()
            append(code)
        })
    }

    /**
     * The abstract class of an Actor type with a parent and children: its new Properties, and its Events as overrides.
     */
    private fun StringBuilder.appendBase(
        definition: ActorTypeDefinition,
        family: ActorTypeFamily,
        features: ActorTypeFeatures,
        hookOf: (EventDefinition) -> EventFunctions.Function?,
        imports: MutableSet<String>,
        ruleGroups: RuleGroupCode,
        scopeOf: (parentEventCall: String?) -> BlockScope,
    ) {
        val inherited = family.propertiesOf(checkNotNull(family.parentOf(definition.name)))
        val newProperties = newPropertiesOf(definition.name, family)
        imports += listOf("com.pandulapeter.kubriko.actor.body.BoxBody", "androidx.compose.ui.graphics.Color")
        if (features.hasMask) imports += CollisionMaskCode.typeImportsOf(features.maskKinds)
        if (newProperties.any { !PropertyKind.of(it).isList }) imports += EXPOSED_IMPORT
        appendLine("/**")
        appendLine(" * What every ${definition.name} does, and every Actor type that inherits from it.")
        appendLine(" */")
        appendLine("abstract class ${baseNameOf(definition.name)}(")
        appendLine("    body: BoxBody,")
        appendLine("    color: Color,")
        family.propertiesOf(definition.name).forEach { appendLine("    ${it.name}: ${PropertyKind.of(it).kotlinType},") }
        if (features.hasMask) appendLine("    collisionMask: ${CollisionMaskCode.typeOf(features.maskKinds)},")
        appendLine(") : ${baseNameOf(family.parentOf(definition.name)!!)}(")
        appendLine("    body = body,")
        appendLine("    color = color,")
        inherited.forEach { appendLine("    ${it.name} = ${it.name},") }
        if (features.hasMask) appendLine("    collisionMask = collisionMask,")
        appendLine(") {")
        appendPropertyFields(newProperties)
        appendOverrides(definition, family, hookOf, imports, ruleGroups, scopeOf)
        appendLine("}")
    }

    /**
     * The final class of an Actor type in a family: its state, drawing, and collision mask, and, for one without children,
     * its new Properties and its Events as overrides.
     */
    private fun StringBuilder.appendConcrete(
        definition: ActorTypeDefinition,
        family: ActorTypeFamily,
        features: ActorTypeFeatures,
        body: MaskBody,
        sheet: SpriteSheet?,
        hookOf: (EventDefinition) -> EventFunctions.Function?,
        packageName: String,
        imports: MutableSet<String>,
        ruleGroups: RuleGroupCode,
        canMove: Boolean,
        scopeOf: (parentEventCall: String?) -> BlockScope,
    ) {
        val name = definition.name
        val hasChildren = family.hasChildren(name)
        val newProperties = if (hasChildren) emptyList() else newPropertiesOf(name, family)
        imports += "com.pandulapeter.kubriko.sceneEditor.Editable"
        val maskKinds = features.maskKindsOf(body)
        if (features.hasMask) imports += CollisionMaskCode.classImportsOf(maskKinds)
        if (newProperties.any { !PropertyKind.of(it).isList }) imports += EXPOSED_IMPORT
        val superName = baseNameOf(if (hasChildren) name else checkNotNull(family.parentOf(name)))
        val superProperties = family.propertiesOf(if (hasChildren) name else family.parentOf(name)!!)
        appendLine("class $name private constructor(state: State) : $superName(")
        appendLine("    body = state.body,")
        appendLine("    color = state.color,")
        superProperties.forEach { appendLine("    ${it.name} = state.${it.name},") }
        if (features.hasMask) appendLine("    collisionMask = ${CollisionMaskCode.expressionOf(maskKinds, body = "state.body", center = "state.body.axisAlignedBoundingBox.let { (it.min + it.max) / 2 }")},")
        appendLine("), Editable<$name>, ${NamedActorCode.INTERFACE}${if (family.castOf(name).isEmpty()) "" else ", ${CastCode.INTERFACE}"} {")
        if (features.containment == SceneContainment.SOME && definition.staysInsideScene) appendLine("    override val ${SceneBoundsCode.STAYS_INSIDE_FIELD} = true")
        if (features.isDynamic && family.sleepsFarAway(name)) appendLine(SleepingCode.sleepsLine(scopeOf(null).startsOnFrame))
        if (family.staysBetweenScenes(name)) with(SceneStayingCode) { appendName(name) }
        if (features.isSolid) with(SolidCode) { appendOverrides(isSolid = family.isSolid(name), canMove = canMove) }
        if (!hasChildren) {
            appendPropertyFields(newProperties, source = "state.")
            appendOverrides(definition, family, hookOf, imports, ruleGroups, scopeOf)
        }
        if (!features.isDrawnByParent) appendLook(family.appearanceOf(name), imports, sheet, isFamilyMember = true, usesSetFrame = features.usesSetFrame)
        appendSavedState(definition, family.appearanceOf(name), family.propertiesOf(name), packageName, imports, family.castOf(name))
        appendLine("}")
    }

    private fun StringBuilder.appendOverrides(
        definition: ActorTypeDefinition,
        family: ActorTypeFamily,
        hookOf: (EventDefinition) -> EventFunctions.Function?,
        imports: MutableSet<String>,
        ruleGroups: RuleGroupCode,
        scopeOf: (parentEventCall: String?) -> BlockScope,
    ) {
        if (ruleGroups.decidesOwnWay(definition.name)) with(ruleGroups) { appendDecider(definition.name, "override", isRoot = false) }
        // An Event about a state its family doesn't have has no hook in the base to override.
        val states = family.familyStatesOf(definition.name).filter(StateNaming::isValid).toSet()
        val keepsStates = ruleGroups.keepsStates(definition.name)
        definition.events.filter { it.trigger.state.let { state -> state == null || state in states } }.groupBy(hookOf).forEach { (hook, events) ->
            if (hook == null) return@forEach
            val parentRules = if (events.first().type == EventType.DECIDE_STATE) ruleGroups.parentRulesOf(definition.name, events.first().trigger.group).size else 0
            appendFunction("override", hook, events, scopeOf("super.${hook.call}"), imports, parentRules, keepsStates)
        }
    }

    /**
     * The Properties [name] adds to its parent's.
     */
    private fun newPropertiesOf(name: String, family: ActorTypeFamily): List<PropertyDefinition> {
        val inherited = family.parentOf(name)?.let(family::propertiesOf).orEmpty().map { it.name }.toSet()
        return family.propertiesOf(name).filter { it.name !in inherited }
    }

    fun baseNameOf(name: String) = name + BlockTypeNaming.BASE_SUFFIX

    private const val EXPOSED_IMPORT = "com.pandulapeter.kubriko.sceneEditor.Exposed"
}
