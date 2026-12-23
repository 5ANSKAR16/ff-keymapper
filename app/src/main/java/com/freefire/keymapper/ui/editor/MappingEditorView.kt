package com.freefire.keymapper.ui.editor

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.util.Log
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import com.freefire.keymapper.R
import com.freefire.keymapper.model.ControlType
import com.freefire.keymapper.model.MappingProfile
import com.freefire.keymapper.model.VirtualControl
import com.freefire.keymapper.storage.ProfileRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Main visual editor view for drag-and-drop control mapping.
 * Displays game screen preview with movable mapping controls.
 */
class MappingEditorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    companion object {
        const val TAG = "MappingEditorView"
        const val DEFAULT_CONTROL_SIZE = 80f
        const val GRID_SIZE = 50f
        const val MIN_CONTROL_SIZE = 40f
        const val MAX_CONTROL_SIZE = 300f
    }

    // Listeners
    private var onEditorClosedListener: (() -> Unit)? = null
    private var onControlSelectedListener: ((VirtualControl) -> Unit)? = null
    private var onControlMovedListener: ((VirtualControl, Float, Float) -> Unit)? = null
    private var onControlResizedListener: ((VirtualControl, Float, Float) -> Unit)? = null

    // State
    private var currentProfile: MappingProfile? = null
    private var controls: MutableList<VirtualControl> = mutableListOf()
    private var selectedControl: VirtualControl? = null
    private var isEditMode = true
    private var showGrid = true
    private var snapToGrid = true

    // Drawing
    private val backgroundPaint = Paint().apply {
        color = Color.parseColor("#80000000")
        style = Paint.Style.FILL
    }

    private val gridPaint = Paint().apply {
        color = Color.parseColor("#40FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 1f
        isAntiAlias = true
    }

    private val controlPaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.FILL_AND_STROKE
    }

    private val selectionPaint = Paint().apply {
        color = Color.parseColor("#FF00FF00")
        style = Paint.Style.STROKE
        strokeWidth = 3f
        isAntiAlias = true
    }

    private val handlePaint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private val handleBorderPaint = Paint().apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 2f
        isAntiAlias = true
    }

    private val textPaint = Paint().apply {
        color = Color.WHITE
        textSize = 14f
        isAntiAlias = true
        typeface = Typeface.DEFAULT_BOLD
    }

    // Touch handling
    private val gestureDetector: GestureDetector
    private var dragState = DragState.NONE
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var dragStartX = 0f
    private var dragStartY = 0f
    private var originalControlX = 0f
    private var originalControlY = 0f
    private var originalControlWidth = 0f
    private var originalControlHeight = 0f

    // Resize handles
    private val resizeHandleSize = 24f
    private var activeHandle: ResizeHandle? = null

    // Palette
    private var showPalette = false

    init {
        gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent?): Boolean {
                e?.let { handleDoubleTap(it.x, it.y) }
                return true
            }

            override fun onLongPress(e: MotionEvent?) {
                e?.let { handleLongPress(it.x, it.y) }
            }
        })

        setWillNotDraw(false)
        setOnTouchListener { _, event -> onTouchEvent(event) }
    }

    fun setOnEditorClosedListener(listener: (() -> Unit)?) {
        onEditorClosedListener = listener
    }

    fun setOnControlSelectedListener(listener: ((VirtualControl) -> Unit)?) {
        onControlSelectedListener = listener
    }

    fun setOnControlMovedListener(listener: ((VirtualControl, Float, Float) -> Unit)?) {
        onControlMovedListener = listener
    }

    fun setOnControlResizedListener(listener: ((VirtualControl, Float, Float) -> Unit)?) {
        onControlResizedListener = listener
    }

    fun loadProfile(profile: MappingProfile) {
        currentProfile = profile
        loadControls()
    }

    private fun loadControls() {
        currentProfile?.let { profile ->
            CoroutineScope(Dispatchers.IO).launch {
                val repository = ProfileRepository(context)
                val loadedControls = repository.getControlsForProfileSync(profile.id!!)
                controls = loadedControls.toMutableList()
                post { invalidate() }
            }
        }
    }

    fun addControl(type: ControlType, x: Float, y: Float) {
        val profile = currentProfile ?: return
        val control = VirtualControl(
            profileId = profile.id!!,
            controlType = type,
            x = x / width,
            y = y / height,
            width = DEFAULT_CONTROL_SIZE / width,
            height = DEFAULT_CONTROL_SIZE / height,
            backgroundColor = getDefaultColor(type),
            borderColor = Color.WHITE,
            label = type.displayName
        )
        controls.add(control)
        selectControl(control)
        saveControl(control)
        invalidate()
    }

    private fun getDefaultColor(type: ControlType): Int {
        return when (type) {
            ControlType.SINGLE_TAP_BUTTON -> Color.parseColor("#80FF6B6B")
            ControlType.HOLD_BUTTON -> Color.parseColor("#804ECDC4")
            ControlType.VIRTUAL_JOYSTICK -> Color.parseColor("#80FFE66D")
            ControlType.MOUSE_LOOK_REGION -> Color.parseColor("#80A8E6CF")
            ControlType.LEFT_CLICK_MAPPING -> Color.parseColor("#80FF8B94")
            ControlType.RIGHT_CLICK_MAPPING -> Color.parseColor("#80FFD93D")
            ControlType.SCROLL_WHEEL_MAPPING -> Color.parseColor("#806BCB77")
            ControlType.MULTI_KEY_MAPPING -> Color.parseColor("#804D96FF")
            ControlType.CUSTOM_TOUCH_ACTION -> Color.parseColor("#80FF6B6B")
        }
    }

    private fun saveControl(control: VirtualControl) {
        CoroutineScope(Dispatchers.IO).launch {
            val repository = ProfileRepository(context)
            repository.addControl(control)
        }
    }

    fun selectControl(control: VirtualControl?) {
        selectedControl = control
        control?.let { onControlSelectedListener?.invoke(it) }
        invalidate()
    }

    fun deleteSelectedControl() {
        selectedControl?.let { control ->
            controls.remove(control)
            CoroutineScope(Dispatchers.IO).launch {
                val repository = ProfileRepository(context)
                repository.deleteControl(control.id!!)
            }
            selectedControl = null
            invalidate()
        }
    }

    fun duplicateSelectedControl() {
        selectedControl?.let { control ->
            val newControl = control.copy(
                id = 0,
                x = control.x + 0.02f,
                y = control.y + 0.02f
            )
            controls.add(newControl)
            saveControl(newControl)
            selectControl(newControl)
            invalidate()
        }
    }

    fun setEditMode(enabled: Boolean) {
        isEditMode = enabled
        invalidate()
    }

    fun setShowGrid(show: Boolean) {
        showGrid = show
        invalidate()
    }

    fun setSnapToGrid(snap: Boolean) {
        snapToGrid = snap
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // Draw semi-transparent background
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), backgroundPaint)

        // Draw grid
        if (showGrid) {
            drawGrid(canvas)
        }

        // Draw controls
        for (control in controls) {
            drawControl(canvas, control)
        }

        // Draw selection handles for selected control
        selectedControl?.let { control ->
            drawSelectionHandles(canvas, control)
        }

        // Draw palette if shown
        if (showPalette) {
            drawPalette(canvas)
        }

        // Draw instructions
        drawInstructions(canvas)
    }

    private fun drawGrid(canvas: Canvas) {
        val spacing = GRID_SIZE
        val w = width.toFloat()
        val h = height.toFloat()

        var x = 0f
        while (x < w) {
            canvas.drawLine(x, 0f, x, h, gridPaint)
            x += spacing
        }

        var y = 0f
        while (y < h) {
            canvas.drawLine(0f, y, w, y, gridPaint)
            y += spacing
        }
    }

    private fun drawControl(canvas: Canvas, control: VirtualControl) {
        val left = control.x * width
        val top = control.y * height
        val right = left + control.width * width
        val bottom = top + control.height * height

        val rect = RectF(left, top, right, bottom)

        // Background
        controlPaint.color = control.backgroundColor
        controlPaint.style = Paint.Style.FILL
        canvas.drawRoundRect(rect, 12f, 12f, controlPaint)

        // Border
        controlPaint.color = control.borderColor
        controlPaint.style = Paint.Style.STROKE
        controlPaint.strokeWidth = if (control == selectedControl) 3f else 2f
        canvas.drawRoundRect(rect, 12f, 12f, controlPaint)

        // Icon/Label
        drawControlIcon(canvas, control, rect)

        // Type indicator
        drawTypeIndicator(canvas, control, rect)
    }

    private fun drawControlIcon(canvas: Canvas, control: VirtualControl, rect: RectF) {
        val centerX = rect.centerX()
        val centerY = rect.centerY()

        // Draw control type icon
        when (control.controlType) {
            ControlType.VIRTUAL_JOYSTICK -> {
                // Draw joystick icon
                controlPaint.color = Color.WHITE
                controlPaint.style = Paint.Style.STROKE
                controlPaint.strokeWidth = 3f
                canvas.drawCircle(centerX, centerY, kotlin.math.min(rect.width(), rect.height()) * 0.3f, controlPaint)
                // Inner dot
                controlPaint.style = Paint.Style.FILL
                canvas.drawCircle(centerX, centerY, 8f, controlPaint)
            }
            ControlType.MOUSE_LOOK_REGION -> {
                // Draw mouse/crosshair icon
                controlPaint.color = Color.WHITE
                controlPaint.style = Paint.Style.STROKE
                controlPaint.strokeWidth = 2f
                val size = kotlin.math.min(rect.width(), rect.height()) * 0.3f
                canvas.drawLine(centerX - size, centerY, centerX + size, centerY, controlPaint)
                canvas.drawLine(centerX, centerY - size, centerX, centerY + size, controlPaint)
                canvas.drawCircle(centerX, centerY, size * 0.5f, controlPaint)
            }
            else -> {
                // Draw button label
                val label = control.inputSource?.let { source ->
                    when (source) {
                        is com.freefire.keymapper.model.InputSource.KeyboardKey -> source.keyName
                        is com.freefire.keymapper.model.InputSource.MouseButton -> source.buttonName
                        else -> control.label
                    }
                } ?: control.label

                if (label.isNotEmpty()) {
                    val bounds = Rect()
                    textPaint.getTextBounds(label, 0, label.length, bounds)
                    canvas.drawText(label, centerX - bounds.width() / 2f, centerY + bounds.height() / 2f, textPaint)
                }
            }
        }
    }

    private fun drawTypeIndicator(canvas: Canvas, control: VirtualControl, rect: RectF) {
        // Small indicator in corner showing control type
        val indicatorSize = 20f
        val indicatorRect = RectF(
            rect.right - indicatorSize,
            rect.top,
            rect.right,
            rect.top + indicatorSize
        )

        controlPaint.color = control.backgroundColor
        controlPaint.style = Paint.Style.FILL
        canvas.drawRoundRect(indicatorRect, 0f, 0f, controlPaint)

        // Type initial
        val initial = when (control.controlType) {
            ControlType.SINGLE_TAP_BUTTON -> "T"
            ControlType.HOLD_BUTTON -> "H"
            ControlType.VIRTUAL_JOYSTICK -> "J"
            ControlType.MOUSE_LOOK_REGION -> "M"
            ControlType.LEFT_CLICK_MAPPING -> "L"
            ControlType.RIGHT_CLICK_MAPPING -> "R"
            ControlType.SCROLL_WHEEL_MAPPING -> "S"
            ControlType.MULTI_KEY_MAPPING -> "K"
            ControlType.CUSTOM_TOUCH_ACTION -> "C"
        }

        textPaint.textSize = 12f
        val bounds = Rect()
        textPaint.getTextBounds(initial, 0, 1, bounds)
        canvas.drawText(
            initial,
            indicatorRect.centerX() - bounds.width() / 2f,
            indicatorRect.centerY() + bounds.height() / 2f,
            textPaint
        )
    }

    private fun drawSelectionHandles(canvas: Canvas, control: VirtualControl) {
        val left = control.x * width
        val top = control.y * height
        val right = left + control.width * width
        val bottom = top + control.height * height

        // Selection border
        val selectionRect = RectF(
            left - 4, top - 4,
            right + 4, bottom + 4
        )
        canvas.drawRoundRect(selectionRect, 16f, 16f, selectionPaint)

        // Corner resize handles
        val handles = listOf(
            ResizeHandle.TOP_LEFT to PointF(left, top),
            ResizeHandle.TOP_RIGHT to PointF(right, top),
            ResizeHandle.BOTTOM_LEFT to PointF(left, bottom),
            ResizeHandle.BOTTOM_RIGHT to PointF(right, bottom)
        )

        for ((handle, point) in handles) {
            val handleRect = RectF(
                point.x - resizeHandleSize / 2,
                point.y - resizeHandleSize / 2,
                point.x + resizeHandleSize / 2,
                point.y + resizeHandleSize / 2
            )
            canvas.drawRoundRect(handleRect, 4f, 4f, handlePaint)
            canvas.drawRoundRect(handleRect, 4f, 4f, handleBorderPaint)

            // Highlight active handle
            if (handle == activeHandle) {
                val highlightPaint = Paint().apply {
                    color = Color.parseColor("#FF00FF00")
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    isAntiAlias = true
                }
                canvas.drawRoundRect(handleRect, 4f, 4f, highlightPaint)
            }
        }

        // Center move handle
        val centerX = (left + right) / 2
        val centerY = (top + bottom) / 2
        val centerHandleRect = RectF(
            centerX - resizeHandleSize / 2,
            centerY - resizeHandleSize / 2,
            centerX + resizeHandleSize / 2,
            centerY + resizeHandleSize / 2
        )
        canvas.drawCircle(centerX, centerY, resizeHandleSize / 2, handlePaint)
        canvas.drawCircle(centerX, centerY, resizeHandleSize / 2, handleBorderPaint)
    }

    private fun drawPalette(canvas: Canvas) {
        // Draw control palette on the side
        val paletteWidth = 200f
        val paletteHeight = height.toFloat()
        val paletteRect = RectF(width - paletteWidth, 0f, width.toFloat(), paletteHeight)

        val paletteBgPaint = Paint().apply {
            color = Color.parseColor("#E01A1A2E")
            style = Paint.Style.FILL
        }
        canvas.drawRect(paletteRect, paletteBgPaint)

        // Palette title
        textPaint.textSize = 18f
        textPaint.color = Color.WHITE
        canvas.drawText("Controls", width - paletteWidth + 20, 50, textPaint)

        // Control type buttons
        val types = ControlType.values()
        val buttonHeight = 60f
        var y = 80f

        for (type in types) {
            val buttonRect = RectF(
                width - paletteWidth + 10,
                y,
                width - 10,
                y + buttonHeight - 10
            )

            controlPaint.color = getDefaultColor(type)
            controlPaint.style = Paint.Style.FILL
            canvas.drawRoundRect(buttonRect, 8f, 8f, controlPaint)

            textPaint.textSize = 14f
            val bounds = Rect()
            textPaint.getTextBounds(type.displayName, 0, type.displayName.length, bounds)
            canvas.drawText(
                type.displayName,
                buttonRect.centerX() - bounds.width() / 2f,
                buttonRect.centerY() + bounds.height() / 2f,
                textPaint
            )

            y += buttonHeight
        }
    }

    private fun drawInstructions(canvas: Canvas) {
        if (!isEditMode) return

        val instructions = "Drag controls to position • Double-tap to add • Long-press for options"
        textPaint.textSize = 12f
        textPaint.color = Color.parseColor("#AAFFFFFF")
        val bounds = Rect()
        textPaint.getTextBounds(instructions, 0, instructions.length, bounds)
        canvas.drawText(
            instructions,
            (width - bounds.width()) / 2f,
            height - 30f,
            textPaint
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEditMode) return super.onTouchEvent(event)

        gestureDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                dragStartX = event.x
                dragStartY = event.y

                // Check if touching a resize handle
                selectedControl?.let { control ->
                    activeHandle = getResizeHandleAt(control, event.x, event.y)
                    if (activeHandle != null) {
                        dragState = DragState.RESIZING
                        originalControlWidth = control.width * width
                        originalControlHeight = control.height * height
                        return true
                    }

                    // Check if touching center (move)
                    if (isTouchingCenter(control, event.x, event.y)) {
                        dragState = DragState.MOVING
                        originalControlX = control.x
                        originalControlY = control.y
                        return true
                    }

                    // Check if touching control body
                    if (isTouchingControl(control, event.x, event.y)) {
                        dragState = DragState.MOVING
                        originalControlX = control.x
                        originalControlY = control.y
                        return true
                    }
                }

                // Check if touching any control
                val touchedControl = findControlAt(event.x, event.y)
                if (touchedControl != null) {
                    selectControl(touchedControl)
                    dragState = DragState.MOVING
                    originalControlX = touchedControl.x
                    originalControlY = touchedControl.y
                } else {
                    selectControl(null)
                    dragState = DragState.NONE
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val deltaX = event.x - lastTouchX
                val deltaY = event.y - lastTouchY
                lastTouchX = event.x
                lastTouchY = event.y

                when (dragState) {
                    DragState.MOVING -> {
                        selectedControl?.let { control ->
                            var newX = originalControlX + (event.x - dragStartX) / width
                            var newY = originalControlY + (event.y - dragStartY) / height

                            // Clamp to screen bounds
                            newX = kotlin.math.max(0f, kotlin.math.min(1f - control.width, newX))
                            newY = kotlin.math.max(0f, kotlin.math.min(1f - control.height, newY))

                            // Snap to grid
                            if (snapToGrid) {
                                val gridX = (GRID_SIZE / width)
                                val gridY = (GRID_SIZE / height)
                                newX = kotlin.math.round(newX / gridX) * gridX
                                newY = kotlin.math.round(newY / gridY) * gridY
                            }

                            // Update control (create new instance since data class)
                            val updatedControl = control.copy(x = newX, y = newY)
                            val index = controls.indexOf(control)
                            if (index >= 0) {
                                controls[index] = updatedControl
                                selectedControl = updatedControl
                            }

                            onControlMovedListener?.invoke(updatedControl, newX, newY)
                            saveControl(updatedControl)
                        }
                    }

                    DragState.RESIZING -> {
                        selectedControl?.let { control ->
                            activeHandle?.let { handle ->
                                var newWidth = control.width
                                var newHeight = control.height

                                when (handle) {
                                    ResizeHandle.TOP_LEFT -> {
                                        newWidth = (originalControlWidth - (event.x - dragStartX)) / width
                                        newHeight = (originalControlHeight - (event.y - dragStartY)) / height
                                    }
                                    ResizeHandle.TOP_RIGHT -> {
                                        newWidth = (originalControlWidth + (event.x - dragStartX)) / width
                                        newHeight = (originalControlHeight - (event.y - dragStartY)) / height
                                    }
                                    ResizeHandle.BOTTOM_LEFT -> {
                                        newWidth = (originalControlWidth - (event.x - dragStartX)) / width
                                        newHeight = (originalControlHeight + (event.y - dragStartY)) / height
                                    }
                                    ResizeHandle.BOTTOM_RIGHT -> {
                                        newWidth = (originalControlWidth + (event.x - dragStartX)) / width
                                        newHeight = (originalControlHeight + (event.y - dragStartY)) / height
                                    }
                                }

                                // Clamp to min/max
                                newWidth = kotlin.math.max(MIN_CONTROL_SIZE / width,
                                    kotlin.math.min(MAX_CONTROL_SIZE / width, newWidth))
                                newHeight = kotlin.math.max(MIN_CONTROL_SIZE / height,
                                    kotlin.math.min(MAX_CONTROL_SIZE / height, newHeight))

                                // Keep within screen bounds
                                val maxX = 1f - newWidth
                                val maxY = 1f - newHeight
                                val newX = kotlin.math.max(0f, kotlin.math.min(maxX, control.x))
                                val newY = kotlin.math.max(0f, kotlin.math.min(maxY, control.y))

                                val updatedControl = control.copy(
                                    x = newX, y = newY,
                                    width = newWidth, height = newHeight
                                )
                                val index = controls.indexOf(control)
                                if (index >= 0) {
                                    controls[index] = updatedControl
                                    selectedControl = updatedControl
                                }

                                onControlResizedListener?.invoke(updatedControl, newWidth, newHeight)
                                saveControl(updatedControl)
                            }
                        }
                    }
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragState = DragState.NONE
                activeHandle = null
                return true
            }
        }

        return super.onTouchEvent(event)
    }

    private fun handleDoubleTap(x: Float, y: Float) {
        // Show palette or add control at position
        showPalette = !showPalette
        if (!showPalette) {
            // Add default button at tap position
            addControl(ControlType.SINGLE_TAP_BUTTON, x, y)
        }
        invalidate()
    }

    private fun handleLongPress(x: Float, y: Float) {
        val control = findControlAt(x, y)
        control?.let {
            selectControl(it)
            // Show context menu (would be implemented in activity)
        }
    }

    private fun findControlAt(x: Float, y: Float): VirtualControl? {
        // Check in reverse order (top to bottom)
        for (i in controls.size - 1 downTo 0) {
            val control = controls[i]
            val left = control.x * width
            val top = control.y * height
            val right = left + control.width * width
            val bottom = top + control.height * height

            if (x in left..right && y in top..bottom) {
                return control
            }
        }
        return null
    }

    private fun isTouchingControl(control: VirtualControl, x: Float, y: Float): Boolean {
        val left = control.x * width
        val top = control.y * height
        val right = left + control.width * width
        val bottom = top + control.height * height
        return x in left..right && y in top..bottom
    }

    private fun isTouchingCenter(control: VirtualControl, x: Float, y: Float): Boolean {
        val left = control.x * width
        val top = control.y * height
        val right = left + control.width * width
        val bottom = top + control.height * height
        val centerX = (left + right) / 2
        val centerY = (top + bottom) / 2
        val handleRadius = resizeHandleSize
        return kotlin.math.hypot(x - centerX, y - centerY) <= handleRadius
    }

    private fun getResizeHandleAt(control: VirtualControl, x: Float, y: Float): ResizeHandle? {
        val left = control.x * width
        val top = control.y * height
        val right = left + control.width * width
        val bottom = top + control.height * height
        val handleRadius = resizeHandleSize

        val corners = listOf(
            ResizeHandle.TOP_LEFT to PointF(left, top),
            ResizeHandle.TOP_RIGHT to PointF(right, top),
            ResizeHandle.BOTTOM_LEFT to PointF(left, bottom),
            ResizeHandle.BOTTOM_RIGHT to PointF(right, bottom)
        )

        for ((handle, point) in corners) {
            if (kotlin.math.hypot(x - point.x, y - point.y) <= handleRadius) {
                return handle
            }
        }
        return null
    }

    enum class DragState {
        NONE, MOVING, RESIZING
    }

    enum class ResizeHandle {
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
    }

    fun getControls(): List<VirtualControl> = controls.toList()

    fun getSelectedControl(): VirtualControl? = selectedControl
}