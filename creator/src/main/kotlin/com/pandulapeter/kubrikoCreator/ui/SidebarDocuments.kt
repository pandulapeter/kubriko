/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.screenplay.DocumentNaming
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.NewNameField
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add
import kubriko.creator.generated.resources.action_add_to_screenplay
import kubriko.creator.generated.resources.action_delete_document
import kubriko.creator.generated.resources.action_new_document
import kubriko.creator.generated.resources.action_rename
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.ic_file
import kubriko.creator.generated.resources.ic_page
import kubriko.creator.generated.resources.new_document_hint
import org.jetbrains.compose.resources.stringResource

/**
 * What the sidebar's documents do. The ones that return a [Rejection] say why a name can't be used, or null.
 */
internal class DocumentActions(
    val onOpen: (path: String) -> Unit,
    val onCreate: (folder: String, name: String) -> Rejection?,
    val onRename: (path: String, newName: String) -> Rejection?,
    val onDelete: (path: String) -> Unit,
    val onAddToScreenplay: (path: String) -> Unit,
)

/**
 * The documents of [module], after its groups, each plain folder of them a folder row, closed at first. Every document
 * and folder row offers New document in its ⋮ and right-click menu, with the name typed in place (folders in it too, as
 * `notes/combat`), and a document also Rename, Add to the screenplay, and Delete. A document dragged onto a document
 * folder, a band, or another document moves into that one's folder, in any module.
 *
 * @param bandKey The key of the row of [module]'s band, or null in a project of one module.
 * @param selectedDocument The path of the document shown in the center, if any.
 * @param rows The documents' rows ([SidebarRows]), worked out outside the list's builder.
 * @param flash What the AI just changed, read by the rows.
 */
internal fun SidebarListScope.documentRows(
    module: SidebarModule,
    bandKey: String?,
    actions: DocumentActions,
    dragState: SidebarDragState,
    tree: SidebarTree,
    naming: SidebarNamingState,
    selectedDocument: String?,
    onSelectionCleared: () -> Unit,
    rows: SidebarRows,
    flash: () -> SidebarFlash,
) {
    val documentsKey = SidebarKeys.documents(module.path)
    val indent = module.depth
    if (naming.current == SidebarNaming.NewDocument(module.path, "")) {
        passedOver(key = "$documentsKey-new") {
            DocumentNameField(
                modifier = sidebarItemMotion(),
                depth = indent,
                isTopLevel = true,
                rowKeyOf = { name -> module.documentRowKey(DocumentNaming.pathOf(module.documentFolderPath(""), name)) },
                onName = { name -> actions.onCreate(module.documentFolderPath(""), name) },
                naming = naming,
            )
        }
    }
    if (module.documents.isEmpty()) return
    treeRows(
        items = rows.documentsOf(module, tree),
        parent = bandKey,
        key = { it.rowKey(documentsKey) },
        depthOf = { it.depth },
        treeKeyOf = { row -> (row as? FolderTreeRow.Folder)?.let { SidebarKeys.folder(documentsKey, it.path) } },
    ) { row ->
        when (row) {
            is FolderTreeRow.Folder -> DocumentFolder(
                modifier = sidebarItemMotion(),
                module = module,
                row = row,
                tree = tree,
                actions = actions,
                dragState = dragState,
                naming = naming,
            )
            is FolderTreeRow.Item -> DocumentItem(
                modifier = sidebarItemMotion(),
                module = module,
                path = row.name,
                depth = documentDepth(row.depth, indent),
                isTopLevel = row.depth == 0,
                isSelected = row.name == selectedDocument,
                flashKey = flash().keyFor(row.name),
                actions = actions,
                dragState = dragState,
                naming = naming,
                onSelectionCleared = onSelectionCleared,
            )
        }
    }
}

/**
 * The field naming a new document at the top of the sidebar, in the project's own folder, while [naming] says so.
 */
internal fun SidebarListScope.newProjectDocumentRow(naming: SidebarNamingState, actions: DocumentActions) {
    if (naming.current != SidebarNaming.NewProjectDocument) return
    passedOver(key = NEW_PROJECT_DOCUMENT_KEY) {
        DocumentNameField(
            modifier = sidebarItemMotion(),
            depth = 0,
            isTopLevel = true,
            rowKeyOf = { name -> SidebarKeys.itemRow(SidebarKeys.documents(module = ""), DocumentNaming.pathOf(folder = "", name)) },
            onName = { name -> actions.onCreate("", name) },
            naming = naming,
        )
    }
}

/**
 * A folder of [module]'s documents, followed by the field naming a new document in it while one is.
 */
@Composable
private fun DocumentFolder(
    module: SidebarModule,
    row: FolderTreeRow.Folder,
    tree: SidebarTree,
    actions: DocumentActions,
    dragState: SidebarDragState,
    naming: SidebarNamingState,
    modifier: Modifier = Modifier,
) = Column(modifier) {
    val key = SidebarKeys.folder(SidebarKeys.documents(module.path), row.path)
    SidebarFolderRow(
        modifier = Modifier.folderDropTarget(dragState, SidebarDragState.FolderKey(group = null, path = module.documentFolderPath(row.path))),
        name = row.name,
        depth = documentDepth(row.depth, module.depth),
        isTopLevel = row.depth == 0,
        isExpanded = row.isExpanded,
        onToggle = { tree.toggle(key) },
        actions = listOf(
            newDocumentAction {
                tree.expand(key)
                naming.start(SidebarNaming.NewDocument(module.path, row.path))
            },
        ),
        subfolderActions = tree.subfolderActions(key),
    )
    if (naming.current == SidebarNaming.NewDocument(module.path, row.path)) {
        DocumentNameField(
            depth = documentDepth(row.depth + 1, module.depth),
            isTopLevel = false,
            rowKeyOf = { name -> module.documentRowKey(DocumentNaming.pathOf(module.documentFolderPath(row.path), name)) },
            onName = { name -> actions.onCreate(module.documentFolderPath(row.path), name) },
            naming = naming,
        )
    }
}

/**
 * The document at [path], or the field renaming it. Its New document names one in its folder, which in a project of one
 * module, having no band, is how one is started at the top.
 */
@Composable
private fun DocumentItem(
    module: SidebarModule,
    path: String,
    depth: Int,
    isTopLevel: Boolean,
    isSelected: Boolean,
    flashKey: Any?,
    actions: DocumentActions,
    dragState: SidebarDragState,
    naming: SidebarNamingState,
    onSelectionCleared: () -> Unit,
    modifier: Modifier = Modifier,
) = Column(modifier) {
    val fileName = path.substringAfterLast('/')
    if (naming.current == SidebarNaming.RenamedDocument(path)) {
        DocumentNameField(
            depth = depth,
            isTopLevel = isTopLevel,
            initialName = fileName,
            rowKeyOf = { name -> module.documentRowKey(DocumentNaming.pathOf(DocumentNaming.folderOf(path), name)) },
            onName = { name -> actions.onRename(path, name) },
            naming = naming,
        )
    } else {
        val folder = DocumentNaming.folderOf(path)
        val moved = SidebarDragState.Dragged(path, group = null, folder = folder)
        SidebarItem(
            moved = moved,
            modifier = Modifier
                .itemDropTarget(dragState, SidebarDragState.FolderKey(group = null, path = folder), id = "document" to path)
                .sidebarDragSource(dragState, moved),
            icon = Res.drawable.ic_file,
            accent = Accent.CODE,
            text = fileName,
            depth = depth,
            isTopLevel = isTopLevel,
            isSelected = isSelected,
            flashKey = flashKey,
            onClick = {
                when {
                    dragState.isClickAfterDrag -> Unit
                    isSelected -> onSelectionCleared()
                    else -> actions.onOpen(path)
                }
            },
            actions = listOf(
                newDocumentAction { naming.start(SidebarNaming.NewDocument(module.path, module.documentFolderOf(path))) },
                renameAction { naming.start(SidebarNaming.RenamedDocument(path)) },
                ContextAction(stringResource(Res.string.action_add_to_screenplay), Res.drawable.ic_page) { actions.onAddToScreenplay(path) },
                ContextAction(stringResource(Res.string.action_delete_document), Res.drawable.ic_delete, isDestructive = true) { actions.onDelete(path) },
            ),
        )
    }
}

/**
 * The key of the row of the document at [path], listed in this module's band.
 */
private fun SidebarModule.documentRowKey(path: String) = SidebarKeys.itemRow(SidebarKeys.documents(this.path), path)

@Composable
internal fun newDocumentAction(onClick: () -> Unit) = ContextAction(stringResource(Res.string.action_new_document), Res.drawable.ic_add, onClick = onClick)

/**
 * How far in a document row at [treeDepth] in its band's tree is: one directly in the band is at the headers' level
 * ([SidebarItem]'s `isTopLevel`, so it reads as their sibling, not as one of the last group's files), and what is in its
 * folders as far in as a group's items are.
 */
internal fun documentDepth(treeDepth: Int, moduleDepth: Int) = if (treeDepth == 0) moduleDepth else moduleDepth + treeDepth - 1

/**
 * A document's name being typed at [depth], looking like its row (at the headers' level while [isTopLevel]). [onName]
 * says why a name can't be used, or null once it is used, which ends the [naming], at the row [rowKeyOf] names.
 */
@Composable
private fun DocumentNameField(
    depth: Int,
    isTopLevel: Boolean,
    rowKeyOf: (String) -> String,
    onName: (String) -> Rejection?,
    naming: SidebarNamingState,
    modifier: Modifier = Modifier,
    initialName: String = "",
) = Box(modifier) {
    NewNameField(
        placeholder = Res.string.new_document_hint,
        initialName = initialName,
        indent = (if (isTopLevel) SIDEBAR_HEADER_START + (SIDEBAR_HEADER_ICON - 16.dp) / 2 else SIDEBAR_ROW_START) + SIDEBAR_INDENT * depth,
        confirmLabel = if (initialName.isEmpty()) Res.string.action_add else Res.string.action_rename,
        icon = Res.drawable.ic_file,
        iconTint = Accent.CODE.color,
        onCreate = { name -> onName(name).also { if (it == null) naming.finish(rowKeyOf(name)) }?.toFieldError() },
        onCancel = { naming.finish(null) },
    )
}
