/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.sprites

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.resources.EditSprite
import com.pandulapeter.kubrikoCreator.commands.resources.EditSpriteFrames
import com.pandulapeter.kubrikoCreator.commands.resources.SpriteEdit
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.sprites.pixels.Pixel
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelImage
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelShapes
import com.pandulapeter.kubrikoCreator.sprites.pixels.SpriteFrames
import com.pandulapeter.kubrikoCreator.ui.EditorHistory

/**
 * What the sprite editor keeps besides the sprite itself: the tool and its options, the two colors (the left mouse
 * button's and the right one's, as in GameMaker), the view, the frame shown, the stroke being drawn, the selection, and
 * what was copied. One lives as long as the workspace, so the colors, the tool, and what was copied go from one sprite to
 * the next ([showSprite]), while the rest starts over.
 */
internal class SpriteEditorState : EditorHistory {
    var tool by mutableStateOf(SpriteTool.PENCIL)
    var primaryColor by mutableIntStateOf(0xFF000000.toInt())
    var secondaryColor by mutableIntStateOf(PixelImage.TRANSPARENT)
    var isShapeFilled by mutableStateOf(false)
    var isFillContiguous by mutableStateOf(true)

    fun swapColors() {
        primaryColor = secondaryColor.also { secondaryColor = primaryColor }
    }

    /**
     * Whether the whole-image operations change every frame rather than the one shown.
     */
    var isEveryFrame by mutableStateOf(false)

    /**
     * Whether the frames around the one shown are drawn faintly under it ([com.pandulapeter.kubrikoCreator.sprites.pixels.OnionSkin]),
     * how many each way, and how strongly the nearest ones.
     */
    var isOnionSkinOn by mutableStateOf(false)
    var onionSkinReach by mutableIntStateOf(1)
    var onionSkinOpacity by mutableFloatStateOf(DEFAULT_ONION_SKIN_OPACITY)

    /**
     * Whether the preview plays the animation, rather than showing the frame being drawn.
     */
    var isPreviewPlaying by mutableStateOf(true)

    var zoom by mutableIntStateOf(DEFAULT_ZOOM)
        private set

    /**
     * How far the image is moved from the middle of the canvas, in pixels of the screen.
     */
    var pan by mutableStateOf(Offset.Zero)

    var frameIndex by mutableIntStateOf(0)

    /**
     * The pixel the pointer is over, or null when it is outside the canvas.
     */
    var cursor by mutableStateOf<IntOffset?>(null)

    private val strokePoints = ArrayList<IntOffset>()
    private var strokeFrame: PixelImage? = null
    private var strokeColor = PixelImage.TRANSPARENT
    private var strokeTool = SpriteTool.PENCIL
    private val strokeCovered = HashSet<IntOffset>()

    /**
     * The pixels a pencil or eraser stroke being drawn covered so far, each once, growing in place as the pointer moves
     * (only along its newest part), so a long stroke never copies or redraws more than it adds.
     */
    val strokeTrail: SnapshotStateList<Pixel> = mutableStateListOf()

    /**
     * The pixels a shape or a fill being drawn covers: a shape's worked out again as the pointer moves, since it takes
     * another shape, a fill's once, since it depends only on where it started.
     */
    var strokeShape by mutableStateOf<List<Pixel>>(emptyList())
        private set

    var selection by mutableStateOf<IntRect?>(null)
    var floating by mutableStateOf<FloatingPixels?>(null)

    /**
     * What was copied or cut last, which pastes into any frame of any sprite.
     */
    var clipboard by mutableStateOf<PixelImage?>(null)
        private set

    /**
     * What the editor holds of the sprite shown, its changes not saved yet included; null until the sprite is read.
     */
    var draft by mutableStateOf<SpriteDraft?>(null)
        private set

    /**
     * The sprite as another hand left it (the AI's, or another program's) while the editor held changes of its own, which
     * it keeps until the user loads these instead ([loadOutsideChange]) or saves over them; null while there is none.
     */
    var outsideChange by mutableStateOf<SpriteFrames?>(null)
        private set

    private var shownSprite: String? = null
    private val awaitedSprites = mutableStateListOf<String>()

    /**
     * Whether the sprite at [path] is being made ([makeSprite]), so that its missing file isn't one that can't be read.
     */
    fun isAwaited(path: String): Boolean = path in awaitedSprites

    fun onSpriteAwaited(path: String) {
        awaitedSprites += path
    }

    fun onSpriteSettled(path: String) {
        awaitedSprites -= path
    }

    /**
     * Whether the sprite just shown is still to be zoomed to fit the canvas, once its size and the canvas's are known.
     */
    var isFitPending: Boolean = false
        private set

    /**
     * Tells the sprite shown apart from the one before it, but not from itself once its file was moved ([followSprite]),
     * so that what shows it keeps what it holds across the move.
     */
    var identity: Any = Any()
        private set

    /**
     * Starts over for the sprite at [path] unless it is already shown: its first frame, in the middle, nothing selected.
     */
    fun showSprite(path: String) {
        if (path == shownSprite) return
        shownSprite = path
        identity = Any()
        isFitPending = true
        frameIndex = 0
        pan = Offset.Zero
        clearStroke()
        selection = null
        floating = null
        draft = null
        outsideChange = null
    }

    /**
     * Keeps everything for the sprite at [path], if it is shown, now that its file is at [newPath].
     */
    fun followSprite(path: String, newPath: String) {
        if (path == shownSprite) shownSprite = newPath
    }

    /**
     * Takes in the sprite's [frames] as just read from the disk: what the editor shows from now on while it holds no
     * changes, nothing new when they are what it saved, and an [outsideChange] to decide about while it holds changes.
     */
    fun onRead(frames: SpriteFrames) {
        val current = draft
        when {
            current != null && current.isSaved(frames) -> outsideChange = null
            current == null || !current.isChanged -> draft = SpriteDraft(frames)
            else -> outsideChange = frames
        }
    }

    /**
     * Draws [pixels] on frame [frameIndex] of the draft, as one step to undo.
     */
    fun draw(frameIndex: Int, pixels: List<Pixel>) {
        val current = draft ?: return
        if (pixels.isEmpty()) return
        val frame = current.current.frames.getOrNull(frameIndex) ?: return
        draft = current.with(current.current.withFrame(frameIndex, frame.with(pixels)))
    }

    /**
     * Applies [operation] to frame [frameIndex] of the draft (each frame for null), as `edit_sprite` would, after
     * [settling][settle] frame [shownFrameIndex], all as one step to undo, returning why it can't be, or null once it is
     * applied.
     */
    fun edit(path: String, operation: EditSprite.Operation, frameIndex: Int?, shownFrameIndex: Int): Rejection? {
        val current = draft ?: return null
        val settled = settled(current.current, shownFrameIndex)
        return when (val edited = EditSprite.edited(settled, path, operation, frameIndex)) {
            is SpriteEdit.Edited -> null.also { draft = current.with(edited.frames) }
            is SpriteEdit.Rejected -> edited.rejection.also { draft = current.with(settled) }
        }
    }

    /**
     * Applies [operation] to the draft's frames, as `edit_sprite_frames` would, after [settling][settle] frame
     * [shownFrameIndex], all as one step to undo, showing the frame it added or moved (or the one in a deleted one's
     * place), returning why it can't be, or null once it is applied.
     */
    fun editFrames(path: String, operation: EditSpriteFrames.Operation, shownFrameIndex: Int): Rejection? {
        val current = draft ?: return null
        val settled = settled(current.current, shownFrameIndex)
        return when (val edited = EditSpriteFrames.edited(settled, path, operation)) {
            is SpriteEdit.Edited -> null.also {
                draft = current.with(edited.frames)
                frameIndex = operation.frameShownAfter(edited.frames.frames.size)
            }
            is SpriteEdit.Rejected -> edited.rejection.also { draft = current.with(settled) }
        }
    }

    private fun settled(frames: SpriteFrames, shownFrameIndex: Int): SpriteFrames {
        val shown = frames.frames.getOrNull(shownFrameIndex) ?: return frames.also { letGo() }
        val pixels = settle(shown)
        return if (pixels.isEmpty()) frames else frames.withFrame(shownFrameIndex, shown.with(pixels))
    }

    /**
     * Plays the draft's animation at [framesPerSecond], as one step however many times it changes in a row, unless it
     * isn't a speed its sheet can have.
     */
    fun setFramesPerSecond(framesPerSecond: Float) {
        val current = draft ?: return
        if (!(framesPerSecond > 0f) || framesPerSecond > SpriteSheet.MAXIMUM_FRAMES_PER_SECOND || current.current.sheet?.framesPerSecond == framesPerSecond) return
        draft = current.with(current.current.withFramesPerSecond(framesPerSecond), stepKind = SPEED_STEP)
    }

    /**
     * Whether the sprite editor is on screen, so its draft's steps are what undo and redo take first.
     */
    var isShown by mutableStateOf(false)

    override val canUndo: Boolean get() = isShown && (floating != null || draft?.canUndo == true)

    override val canRedo: Boolean get() = isShown && (floating != null || draft?.canRedo == true)

    /**
     * Drops what floats, leaving lifted pixels where they were, as a step of its own; otherwise undoes the draft's last
     * step, letting go of the selection first.
     */
    override fun undo(): Boolean = canUndo.also { if (it) if (floating != null) letGo() else draft = draft?.undone().also { letGo() } }

    /**
     * Drops what floats, as [undo] does; otherwise redoes the draft's last undone step, letting go of the selection first.
     */
    override fun redo(): Boolean = canRedo.also { if (it) if (floating != null) letGo() else draft = draft?.redone().also { letGo() } }

    private fun letGo() {
        floating = null
        selection = null
    }

    /**
     * Marks [frames] of the sprite at [path] saved, once their save succeeded, unless another sprite is shown by then. The
     * [outsideChange] there was when the save started ([overwritten]) is gone with it, while one read since is taken in as
     * [onRead] does.
     */
    fun markSaved(path: String, frames: SpriteFrames, overwritten: SpriteFrames?) {
        if (path != shownSprite) return
        draft = draft?.savedAs(frames)
        val change = outsideChange
        outsideChange = null
        if (change != null && change !== overwritten) onRead(change)
    }

    /**
     * Whether leaving the sprite would lose anything: changes not saved, or pixels floating.
     */
    val hasChanges: Boolean get() = draft?.isChanged == true || floating != null

    /**
     * Drops the draft's changes and what floats, showing the sprite as it was saved, or as it was changed elsewhere since.
     */
    fun discard() {
        draft = draft?.let { SpriteDraft(outsideChange ?: it.saved) }
        outsideChange = null
        floating = null
        selection = null
    }

    /**
     * Shows the sprite as the other hand left it ([outsideChange]), dropping the draft's changes.
     */
    fun loadOutsideChange() {
        outsideChange?.let { draft = SpriteDraft(it) }
        outsideChange = null
    }

    /**
     * Keeps the draft's changes over the [outsideChange], which saving then writes over, and which reading the sprite
     * again no longer offers.
     */
    fun keepOwnChanges() {
        val change = outsideChange ?: return
        draft = draft?.rebasedOn(change)
        outsideChange = null
    }

    fun zoomIn() {
        zoom = ZOOM_STEPS.firstOrNull { it > zoom } ?: ZOOM_STEPS.last()
    }

    fun zoomOut() {
        zoom = ZOOM_STEPS.lastOrNull { it < zoom } ?: ZOOM_STEPS.first()
    }

    /**
     * Zooms to the largest step that shows a frame of [width] by [height] pixels whole in [canvasWidth] by
     * [canvasHeight] screen pixels, in the middle.
     */
    fun zoomToFit(width: Int, height: Int, canvasWidth: Float, canvasHeight: Float) {
        zoom = ZOOM_STEPS.lastOrNull { it * width <= canvasWidth * FIT_MARGIN && it * height <= canvasHeight * FIT_MARGIN } ?: ZOOM_STEPS.first()
        pan = Offset.Zero
        isFitPending = false
    }

    /**
     * Starts a stroke of the tool on [frame] at [at], with the right button's color when [isSecondary]. It stays that
     * tool's until it ends, whichever a key chooses meanwhile.
     */
    fun startStroke(frame: PixelImage, at: IntOffset, isSecondary: Boolean) {
        clearStroke()
        strokeFrame = frame
        strokeColor = if (isSecondary) secondaryColor else primaryColor
        strokeTool = tool
        strokePoints += at
        updateStroke(listOf(at))
    }

    fun continueStroke(at: IntOffset) {
        if (strokeFrame == null || strokePoints.last() == at) return
        val previous = strokePoints.last()
        strokePoints += at
        updateStroke(listOf(previous, at))
    }

    /**
     * Ends the stroke, returning the pixels it draws, none when there was no stroke.
     */
    fun finishStroke(): List<Pixel> = (if (strokeTool == SpriteTool.PENCIL || strokeTool == SpriteTool.ERASER) strokeTrail.toList() else strokeShape).also { clearStroke() }

    private fun updateStroke(newPart: List<IntOffset>) {
        val frame = strokeFrame ?: return
        when (strokeTool) {
            SpriteTool.PENCIL, SpriteTool.ERASER -> strokePixels(strokeTool, newPart, frame, strokeColor).forEach { pixel ->
                if (strokeCovered.add(IntOffset(pixel.x, pixel.y))) strokeTrail += pixel
            }
            SpriteTool.FILL -> if (strokePoints.size == 1) strokeShape = strokePixels(strokeTool, strokePoints, frame, strokeColor, isContiguous = isFillContiguous)
            SpriteTool.LINE, SpriteTool.RECTANGLE, SpriteTool.ELLIPSE ->
                strokeShape = strokePixels(strokeTool, listOf(strokePoints.first(), strokePoints.last()), frame, strokeColor, isShapeFilled)
            SpriteTool.PICKER, SpriteTool.SELECT -> Unit
        }
    }

    private fun clearStroke() {
        strokePoints.clear()
        strokeCovered.clear()
        strokeFrame = null
        strokeTrail.clear()
        strokeShape = emptyList()
    }

    fun pickColor(frame: PixelImage, at: IntOffset, isSecondary: Boolean) {
        if (!frame.contains(at.x, at.y)) return
        if (isSecondary) secondaryColor = frame[at.x, at.y] else primaryColor = frame[at.x, at.y]
    }

    /**
     * Copies what is selected on [frame], or the floating pixels, so they can be pasted.
     *
     * @return Whether there was anything to copy.
     */
    fun copy(frame: PixelImage): Boolean {
        val copied = floating?.image ?: selection?.let { frame.cropped(it.left, it.top, it.width, it.height) } ?: return false
        clipboard = copied
        return true
    }

    /**
     * Puts what was copied on the frame as floating pixels, at the top left of the selection or of the frame, with the
     * selection tool chosen to move them.
     *
     * @return Whether there was anything to paste.
     */
    fun paste(): Boolean {
        val copied = clipboard ?: return false
        floating = FloatingPixels(copied, selection?.topLeft ?: IntOffset.Zero)
        selection = null
        tool = SpriteTool.SELECT
        return true
    }

    /**
     * Lifts the selected pixels of [frame] off it as floating pixels, to be moved.
     */
    fun liftSelection(frame: PixelImage) {
        val area = selection ?: return
        floating = FloatingPixels(frame.cropped(area.left, area.top, area.width, area.height), area.topLeft, liftedFrom = area)
        selection = null
    }

    /**
     * Puts the floating pixels down on [frame], returning the pixels that draws, none when nothing floats.
     */
    fun putDown(frame: PixelImage): List<Pixel> {
        val placed = floating ?: return emptyList()
        floating = null
        selection = placed.bounds.intersect(IntRect(0, 0, frame.width, frame.height)).takeIf { it.width > 0 && it.height > 0 }
        return placed.pixelsOn(frame)
    }

    /**
     * Gets [frame] ready for what changes the frame shown or the whole image: puts the floating pixels down, returning the
     * pixels that draws, and lets go of the selection, which belongs to the frame as it is now.
     */
    fun settle(frame: PixelImage): List<Pixel> = putDown(frame).also { selection = null }

    /**
     * Drops the floating pixels, returning the pixels that clear where they were lifted from on [frame] (none for pasted
     * ones), which leaves them deleted.
     */
    fun dropFloating(frame: PixelImage): List<Pixel> {
        val area = floating?.liftedFrom
        floating = null
        return area?.let { clearedPixels(frame, it) }.orEmpty()
    }

    /**
     * The pixels clearing the selection of [frame] draws, none when nothing is selected.
     */
    fun clearedSelection(frame: PixelImage): List<Pixel> {
        val area = selection ?: return emptyList()
        return clearedPixels(frame, area)
    }

    private fun clearedPixels(frame: PixelImage, area: IntRect): List<Pixel> =
        PixelShapes.rectangle(frame, PixelImage.TRANSPARENT, area.left, area.top, area.right - 1, area.bottom - 1, isFilled = true)

    companion object {
        val ZOOM_STEPS = listOf(1, 2, 3, 4, 6, 8, 12, 16, 24, 32)
        val ONION_SKIN_REACHES = listOf(1, 2, 3)
        private const val SPEED_STEP = "speed"
        val ONION_SKIN_OPACITIES = 0.1f..0.8f
        private const val DEFAULT_ONION_SKIN_OPACITY = 0.35f
        private const val DEFAULT_ZOOM = 8
        private const val FIT_MARGIN = 0.9f

        /**
         * The zoom from which the pixel grid shows.
         */
        const val GRID_ZOOM = 4
    }
}
