/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.gradle

import com.pandulapeter.kubrikoCreator.testing.testDirectory
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class XcodeProjectFileTest {
    private val root = testDirectory()

    /**
     * An Xcode project as Xcode writes it, with an app and its tests, whose app runs [script].
     */
    private fun xcodeProject(path: String, script: String = "./gradlew :app:ios:embedAndSignAppleFrameworkForXcode") = File(root, path).apply {
        mkdirs()
        File(this, "project.pbxproj").writeText(
            """
            /* Begin PBXNativeTarget section */
            		0B8A8A17 /* iosApp */ = {
            			isa = PBXNativeTarget;
            			buildPhases = (
            				0B8A8A18 /* Compile Kotlin Framework */,
            			);
            			name = iosApp;
            			productName = Tesselar;
            			productType = "com.apple.product-type.application";
            		};
            		0B8A8A19 /* iosAppTests */ = {
            			isa = PBXNativeTarget;
            			name = "iosApp Tests";
            			productType = "com.apple.product-type.bundle.unit-test";
            		};
            /* End PBXNativeTarget section */
            			shellScript = "cd \"${'$'}SRCROOT/..\"\n$script\n";
            """.trimIndent(),
        )
    }

    private fun scheme(project: File, path: String, product: String, attributes: String = "") = File(project, path).apply { parentFile.mkdirs() }
        .writeText("""<Scheme $attributes><BuildAction><BuildableReference BuildableName = "Tesselar.app"/></BuildAction><LaunchAction><BuildableReference BuildableName = "$product"/></LaunchAction></Scheme>""")

    @Test
    fun theAppTargetIsTheSchemeOfAProjectWithoutAny() {
        assertEquals(listOf("iosApp"), XcodeProjectFile(xcodeProject("iosApp/iosApp.xcodeproj")).appSchemes)
    }

    @Test
    fun theSchemesOfAppsAreListedSharedOnesFirst() {
        val project = xcodeProject("iosApp/iosApp.xcodeproj")
        scheme(project, "xcshareddata/xcschemes/[iOS] Tesselar.xcscheme", "Tesselar.app")
        scheme(project, "xcshareddata/xcschemes/Tests.xcscheme", "iosAppTests.xctest")
        scheme(project, "xcshareddata/xcschemes/AWidget.xcscheme", "Tesselar.app", attributes = "wasCreatedForAppExtension = \"YES\"")
        scheme(project, "xcuserdata/me.xcuserdatad/xcschemes/Mine.xcscheme", "Tesselar.app")
        assertEquals(listOf("[iOS] Tesselar", "Mine"), XcodeProjectFile(project).appSchemes)
    }

    @Test
    fun theModuleIsTheOneItsScriptBuildsTheFrameworkOf() {
        val task = "embedAndSignAppleFrameworkForXcode"
        assertEquals(":app:ios", XcodeProjectFile(xcodeProject("a.xcodeproj")).modulePathOf(task))
        assertEquals(":", XcodeProjectFile(xcodeProject("b.xcodeproj", script = "./gradlew :$task")).modulePathOf(task))
        assertEquals(XcodeProjectFile.ANY_MODULE, XcodeProjectFile(xcodeProject("c.xcodeproj", script = "./gradlew $task")).modulePathOf(task))
        assertEquals(":shared", XcodeProjectFile(xcodeProject("e.xcodeproj", script = "./gradlew \\\\\\n:shared:$task")).modulePathOf(task))
        assertNull(XcodeProjectFile(xcodeProject("d.xcodeproj", script = "echo")).modulePathOf(task))
        assertNull(XcodeProjectFile(File(root, "gone.xcodeproj")).modulePathOf(task))
    }

    @Test
    fun anIosAppIsAnEntryPointOfTheModuleWhoseFrameworkItIsBuiltAround() {
        val project = xcodeProject("app/ios/iosApp/iosApp.xcodeproj")
        val task = setOf("embedAndSignAppleFrameworkForXcode")
        val ios = ModuleNode(":app:ios", File(root, "app/ios"), task)
        val app = ModuleNode(":app", File(root, "app"), emptySet(), listOf(ModuleNode(":app:desktop", File(root, "app/desktop"), setOf("run")), ios, ModuleNode(":app:shared", File(root, "app/shared"), task)))
        val tool = ModuleNode(":tool", File(root, "tool"), setOf("run"))
        val found = EntryPointFinder.entryPointsIn(ModuleNode(":", root, emptySet(), listOf(app, tool)))
        assertEquals(EntryPoint(EntryPoint.Kind.IOS, ":app:ios", ios.directory, variant = "iosApp", xcodeProject = project), found.last())
        assertEquals(listOf("desktop:app:desktop", "desktop:tool", "ios:app:ios:iosApp"), found.map { it.id })
        assertEquals(listOf(":tool"), found.filter { it.isTool }.map { it.modulePath })
    }

    @Test
    fun aFrameworkAskedForWithoutAModuleIsTheOneOfTheModuleThatHasIt() {
        xcodeProject("iosApp/iosApp.xcodeproj", script = "./gradlew embedAndSignAppleFrameworkForXcode")
        val shared = ModuleNode(":shared", File(root, "shared"), setOf("embedAndSignAppleFrameworkForXcode"))
        assertEquals(listOf("ios:shared:iosApp"), EntryPointFinder.entryPointsIn(ModuleNode(":", root, emptySet(), listOf(shared))).map { it.id })
    }

    @Test
    fun theTemplatesIosAppIsFoundInTheRootsFolder() {
        val project = xcodeProject("iosApp/iosApp.xcodeproj", script = "./gradlew :embedAndSignAppleFrameworkForXcode")
        val found = EntryPointFinder.entryPointsIn(ModuleNode(":", root, setOf("run", "embedAndSignAppleFrameworkForXcode")))
        assertEquals(EntryPoint(EntryPoint.Kind.IOS, ":", root, variant = "iosApp", xcodeProject = project), found.last())
    }
}
