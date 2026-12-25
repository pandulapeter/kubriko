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

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pandulapeter.kubrikoCreator.commands.AiStep
import com.pandulapeter.kubrikoCreator.commands.DeletingCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ConvertToCode
import com.pandulapeter.kubrikoCreator.commands.code.DeleteFile
import com.pandulapeter.kubrikoCreator.commands.screenplay.AddDocumentToScreenplay
import com.pandulapeter.kubrikoCreator.commands.screenplay.DeleteDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.DeletePage
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.assistant.AssistantDrafts
import com.pandulapeter.kubrikoCreator.ui.assistant.AssistantForms
import com.pandulapeter.kubrikoCreator.ui.assistant.ConversationSearchState
import com.pandulapeter.kubrikoCreator.ui.code.CodeTabs
import com.pandulapeter.kubrikoCreator.ui.git.CommitDraft
import com.pandulapeter.kubrikoCreator.ui.settings.ProjectSettingsPage
import com.pandulapeter.kubrikoCreator.ui.sprites.SpriteEditorState
import com.pandulapeter.kubrikoCreator.ui.story.StoryOverviewState

/**
 * What the workspace screen shows besides the project: its side panels, its dialogs, and the AI step the user went back to.
 *
 * @param userActivity When the user last worked in the center, which following the AI waits out.
 */
internal class WorkspaceUiState(
    val userActivity: UserActivity = UserActivity(),
) {
    /**
     * What the editors in the center show, which the assistant offers.
     */
    val editorAttention = EditorAttention()

    /**
     * What the sprite editor keeps, its draft's undo steps among it, which the toolbar's buttons take first.
     */
    val spriteEditor = SpriteEditorState()

    /**
     * The files open in the code editor, with what is typed into them.
     */
    val code = CodeTabs()

    /**
     * The commit message being written in the Version control panel, which is gone from the screen while it is closed.
     */
    val commitDraft = CommitDraft()

    /**
     * What is being written to the assistant in each conversation, and the problem asked about, which are
     * gone from the screen while the AI panel is closed.
     */
    val assistantDrafts = AssistantDrafts()

    /**
     * Which of the assistant's forms is open, and its search of the saved conversations, both gone from the screen while
     * the AI panel is closed.
     */
    val assistantForms = AssistantForms()
    val conversationSearch = ConversationSearchState()

    /**
     * The AI step following waits to go to until the user stops working in the center for a moment ([userActivity]).
     */
    var pendingAiFollow: AiStep? by mutableStateOf(null)

    /**
     * Whether the console is open, which a window built again keeps.
     */
    val consoleExpansion = mutableStateOf(false)

    private var shownPanel: SidePanel? by mutableStateOf(null)

    /**
     * Whether [openPanel] was opened or closed since the project opened.
     */
    var wasPanelSet = false
        private set

    var openPanel: SidePanel?
        get() = shownPanel
        private set(panel) {
            shownPanel = panel
            wasPanelSet = true
        }
    var aiPanelView by mutableStateOf(AiPanelView.ASSISTANT)
        private set
    var revisitedAiStep: RevisitedAiStep? by mutableStateOf(null)
        private set
    var isUpgradeNoticeDismissed by mutableStateOf(false)
        private set

    /**
     * The generated files changed by hand that were listed when the user dismissed their notice, which shows again once
     * another one is changed.
     */
    var dismissedGeneratedFiles by mutableStateOf(emptySet<String>())
        private set
    var isReviewingUpgrade by mutableStateOf(false)
        private set
    var isReviewingOptIn by mutableStateOf(false)
        private set
    var isShowingProjectSettings by mutableStateOf(false)
        private set

    /**
     * Whether the dialog making a new iOS simulator is open.
     */
    var isMakingIosSimulator by mutableStateOf(false)
        private set

    /**
     * The beat the user is about to play the game from, whose facts are shown first, if any.
     */
    var startingBeat: String? by mutableStateOf(null)
        private set

    fun startFromBeat(beat: String) {
        startingBeat = beat
    }

    /**
     * Closes the facts of the beat the game was about to be played from, played or not.
     */
    fun finishStartingFromBeat() {
        startingBeat = null
    }

    /**
     * The page Project settings opens on, or null for its first one.
     */
    var projectSettingsPage: ProjectSettingsPage? by mutableStateOf(null)
        private set

    /**
     * The delete the user is asked to confirm, if any.
     */
    var pendingDelete: PendingDelete? by mutableStateOf(null)
        private set

    /**
     * The Actor type whose conversion to code the user is shown before confirming it, if any.
     */
    var pendingConversion: String? by mutableStateOf(null)
        private set

    /**
     * A change to one of the user's documents waiting for the user to confirm it.
     */
    var pendingDocumentChange: PendingDocumentChange? by mutableStateOf(null)
        private set

    /**
     * The sidebar's filter, which a window built again keeps.
     */
    val sidebarFilter = SidebarFilterState()

    /**
     * Asks the sidebar to start naming a new item.
     */
    val newItemRequest = NewItemRequest()

    /**
     * Where the Game map is scrolled to, which coming back from what it led to keeps.
     */
    val gameMapScroll = LazyGridState()

    /**
     * Where the user is in the Story overview, which coming back from what it led to keeps.
     */
    val story = StoryOverviewState()

    /**
     * Tells Shift pressed twice, which opens quick open.
     */
    val doubleShift = DoubleShift()

    /**
     * Whether quick open (Cmd/Ctrl+P, or Shift twice) is shown.
     */
    var isQuickOpenShown by mutableStateOf(false)
        private set

    fun showQuickOpen() {
        isQuickOpenShown = true
    }

    fun hideQuickOpen() {
        isQuickOpenShown = false
    }

    /**
     * What the Search panel lists the usages of, or null while it searches the project's texts.
     */
    var usagesSubject: RelationSubject? by mutableStateOf(null)
        private set

    /**
     * Opens the Search panel on what refers to [subject].
     */
    fun findUsages(subject: RelationSubject) {
        usagesSubject = subject
        openPanel = SidePanel.SEARCH
    }

    /**
     * What the Search panel's field holds, which it searches the project's texts for.
     */
    var searchQuery by mutableStateOf("")
        private set

    /**
     * Asks the Search panel's field to take the focus.
     */
    val searchFieldFocus = FocusRequest()

    fun changeSearchQuery(query: String) {
        searchQuery = query
    }

    /**
     * Opens the Search panel on its field (Cmd/Ctrl+Shift+F), leaving the usages it showed.
     */
    fun findInProject() {
        usagesSubject = null
        openPanel = SidePanel.SEARCH
        searchFieldFocus.request()
    }

    /**
     * Goes back from the usages the Search panel shows to its field.
     */
    fun stopFindingUsages() {
        usagesSubject = null
    }

    /**
     * Opens [panel], or closes it if it is open.
     *
     * @return Whether version control just opened, which refreshes its state.
     */
    fun togglePanel(panel: SidePanel): Boolean {
        openPanel = panel.takeIf { it != openPanel }
        return openPanel == SidePanel.VERSION_CONTROL
    }

    /**
     * Opens [panel], which the project was left with, unless a panel was opened or closed since the project opened.
     */
    fun restorePanel(panel: SidePanel) {
        if (!wasPanelSet) openPanel = panel
    }

    fun showAiPanel() {
        openPanel = SidePanel.AI
    }

    /**
     * Opens the AI panel on the assistant, whichever view it showed.
     */
    fun showAssistant() {
        showAiPanel()
        aiPanelView = AiPanelView.ASSISTANT
    }

    fun selectAiPanelView(view: AiPanelView) {
        aiPanelView = view
    }

    /**
     * Shows [step] again, until the AI makes a change after [latestStepId].
     */
    fun revisit(step: AiStep, latestStepId: Int?) {
        revisitedAiStep = RevisitedAiStep(step, latestStepId = latestStepId)
    }

    fun dismissUpgradeNotice() {
        isUpgradeNoticeDismissed = true
    }

    fun dismissGeneratedFilesNotice(files: Collection<String>) {
        dismissedGeneratedFiles = files.toSet()
    }

    /**
     * Shows the template upgrade, from the notice or from Project settings, which it closes.
     */
    fun reviewUpgrade() {
        isShowingProjectSettings = false
        isReviewingUpgrade = true
    }

    /**
     * Closes the template upgrade, applied or dismissed.
     */
    fun finishReviewingUpgrade() {
        isReviewingUpgrade = false
    }

    /**
     * Shows what letting the project have types built from Blocks takes, from its notice or from Project settings, which it
     * closes.
     */
    fun reviewOptIn() {
        isShowingProjectSettings = false
        isReviewingOptIn = true
    }

    /**
     * Closes what [reviewOptIn] shows, applied or dismissed.
     */
    fun finishReviewingOptIn() {
        isReviewingOptIn = false
    }

    /**
     * Opens Project settings on [page], or on its first page.
     */
    fun showProjectSettings(page: ProjectSettingsPage? = null) {
        projectSettingsPage = page
        isShowingProjectSettings = true
    }

    fun hideProjectSettings() {
        isShowingProjectSettings = false
    }

    /**
     * Sets up more places of [kind] to play on: iOS simulators in Kubriko Creator's own dialog, Android emulators through
     * [openAndroidEmulatorGuide].
     */
    fun setUpMoreDevices(kind: PlayTarget.Kind, openAndroidEmulatorGuide: () -> Unit) {
        when (kind) {
            PlayTarget.Kind.IOS -> isMakingIosSimulator = true
            PlayTarget.Kind.ANDROID -> openAndroidEmulatorGuide()
            PlayTarget.Kind.DESKTOP, PlayTarget.Kind.WEB -> Unit
        }
    }

    /**
     * Closes the dialog making a new iOS simulator, made or not.
     */
    fun finishMakingIosSimulator() {
        isMakingIosSimulator = false
    }

    /**
     * Dispatches [invocation] with [onSuccess] through [dispatch], or, for a delete, first asks the user to confirm it
     * ([pendingDelete]), so that the user sees what it changes wherever the delete starts, and for a change that deletes
     * or moves one of the user's documents or files, asks too ([pendingDocumentChange]). Converting an Actor type to code shows
     * what it changes first ([pendingConversion]), unless the change shown was confirmed already.
     */
    fun dispatch(invocation: Invocation<*>, onSuccess: () -> Unit, dispatch: (Invocation<*>, () -> Unit) -> Unit) {
        when (invocation.command) {
            // A page's delete is a delete too, but asks in its own confirmation, which offers to delete its images as well.
            DeleteDocument, AddDocumentToScreenplay, DeletePage, DeleteFile -> confirmDocumentChange(invocation) { onSuccess() }
            is DeletingCommand<*> -> pendingDelete = PendingDelete(invocation, onSuccess)
            ConvertToCode -> (invocation.input as ConvertToCode.Input).let { input ->
                if (input.changeId == null) pendingConversion = input.actorType else dispatch(invocation, onSuccess)
            }
            else -> dispatch(invocation, onSuccess)
        }
    }

    /**
     * Closes what converting to code changes, converted or not.
     */
    fun finishConverting() {
        pendingConversion = null
    }

    /**
     * Closes the delete's confirmation, confirmed or not.
     */
    fun finishDeleting() {
        pendingDelete = null
    }

    /**
     * Asks the user to confirm [invocation], a change to one of their documents, running [onSuccess] with the change as
     * confirmed once it was applied.
     */
    fun confirmDocumentChange(invocation: Invocation<*>, onSuccess: (Invocation<*>) -> Unit) {
        pendingDocumentChange = PendingDocumentChange(invocation, onSuccess)
    }

    /**
     * Closes the document change's confirmation, confirmed or not.
     */
    fun finishDocumentChange() {
        pendingDocumentChange = null
    }

    /**
     * Closes every dialog, confirming nothing, for a window built again after its UI threw: a dialog may be what threw,
     * and would throw again, while the panels and the sprite editor's draft are worth the risk of keeping.
     */
    fun closeDialogs() {
        isQuickOpenShown = false
        isShowingProjectSettings = false
        isReviewingUpgrade = false
        isReviewingOptIn = false
        isMakingIosSimulator = false
        startingBeat = null
        pendingDelete = null
        pendingConversion = null
        pendingDocumentChange = null
    }
}
