package com.merubrowser.app.ui.screens

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import org.mozilla.geckoview.GeckoView
import kotlin.math.abs

/**
 * Native FrameLayout wrapper around GeckoView that detects clean top-of-page pull-to-refresh gestures
 * without wrapping GeckoView in Compose graphics layers or interfering with normal webpage scrolling,
 * horizontal carousels, pinch-to-zoom, or fullscreen video playback.
 */
class MeruPullToRefreshContainer(context: Context) : FrameLayout(context) {

    private enum class FullscreenGestureAxis {
        NONE,
        BRIGHTNESS,
        VOLUME,
        SEEK
    }

    val geckoView: GeckoView = GeckoView(context).apply {
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        // Use TextureView backend inside Jetpack Compose so hardware-decoded inline/hover
        // video previews and animated Compose overlays (menus, sheets, tab switcher, HUD)
        // composite cleanly inside HWUI without SurfaceView hole-punching or blanking.
        runCatching { setViewBackend(GeckoView.BACKEND_TEXTURE_VIEW) }
    }

    var isPullEnabled: Boolean = true
    var isAtTopProvider: () -> Boolean = { true }
    var onPullProgressChanged: (Float) -> Unit = {}
    var onRefreshTriggered: () -> Unit = {}

    var isFullscreenGestureMode: Boolean = false
    var brightnessGestureEnabled: Boolean = true
    var volumeGestureEnabled: Boolean = true
    var seekGestureEnabled: Boolean = true
    var onBrightnessGesture: (deltaFraction: Float, isFinished: Boolean) -> Unit = { _, _ -> }
    var onVolumeGesture: (deltaFraction: Float, isFinished: Boolean) -> Unit = { _, _ -> }
    var onSeekGesture: (deltaSeconds: Int, isCommit: Boolean, isCancelled: Boolean) -> Unit = { _, _, _ -> }

    private val density = resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val triggerDistancePx = 108f * density
    private val systemEdgeExclusionPx = 36f * density
    private var downX = 0f
    private var downY = 0f
    private var lastY = 0f
    private var seekStartX = 0f
    private var isDragging = false
    private var thresholdCrossed = false
    private var currentProgress = 0f
    private var activeFullscreenGesture = FullscreenGestureAxis.NONE
    private var accumulatedSeekSeconds = 0
    private var lastThemeBackgroundColor: Int? = null

    init {
        addView(geckoView)
    }

    fun applyThemeBackground(color: Int) {
        if (lastThemeBackgroundColor == color) return
        lastThemeBackgroundColor = color
        setBackgroundColor(color)
        geckoView.setBackgroundColor(color)
    }

    fun resetGestureState() {
        resetPull()
        cancelFullscreenGesture()
    }

    override fun onDetachedFromWindow() {
        resetGestureState()
        super.onDetachedFromWindow()
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        // Never interfere with multi-touch gestures (pinch-to-zoom)
        if (ev.pointerCount > 1) {
            resetPull()
            cancelFullscreenGesture()
            return false
        }

        if (isFullscreenGestureMode) {
            resetPull()
            val anyGestureEnabled = brightnessGestureEnabled || volumeGestureEnabled || seekGestureEnabled
            if (!anyGestureEnabled) {
                cancelFullscreenGesture()
                return false
            }
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.x
                    downY = ev.y
                    lastY = ev.y
                    seekStartX = ev.x
                    activeFullscreenGesture = FullscreenGestureAxis.NONE
                    accumulatedSeekSeconds = 0
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.x - downX
                    val dy = ev.y - downY
                    val gestureSlop = touchSlop * 2.2f
                    val inVerticalSafeZone = downY > systemEdgeExclusionPx &&
                        downY < (height - systemEdgeExclusionPx)

                    if (inVerticalSafeZone && abs(dy) > gestureSlop && abs(dy) > abs(dx) * 1.5f) {
                        if (downX < width * 0.38f && brightnessGestureEnabled) {
                            activeFullscreenGesture = FullscreenGestureAxis.BRIGHTNESS
                            lastY = ev.y
                            return true
                        } else if (downX > width * 0.62f && volumeGestureEnabled) {
                            activeFullscreenGesture = FullscreenGestureAxis.VOLUME
                            lastY = ev.y
                            return true
                        }
                    } else if (seekGestureEnabled && abs(dx) > gestureSlop && abs(dx) > abs(dy) * 1.6f) {
                        activeFullscreenGesture = FullscreenGestureAxis.SEEK
                        seekStartX = ev.x
                        accumulatedSeekSeconds = 0
                        return true
                    }
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    activeFullscreenGesture = FullscreenGestureAxis.NONE
                }
            }
            return false
        }

        cancelFullscreenGesture()

        if (!isPullEnabled || !isAtTopProvider()) {
            resetPull()
            return false
        }

        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                isDragging = false
                thresholdCrossed = false
                updateProgress(0f)
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - downX
                val dy = ev.y - downY
                // Only intercept a clear, deliberate downward vertical pull at the top edge
                if (dy > touchSlop * 2.4f && dy > abs(dx) * 2.0f && isAtTopProvider()) {
                    isDragging = true
                    return true
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                resetPull()
            }
        }
        return false
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (activeFullscreenGesture != FullscreenGestureAxis.NONE) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    if (ev.pointerCount > 1) {
                        cancelFullscreenGesture()
                        return false
                    }
                    when (activeFullscreenGesture) {
                        FullscreenGestureAxis.BRIGHTNESS -> {
                            val verticalSpan = (height * 0.65f).coerceAtLeast(1f)
                            val deltaFraction = -(ev.y - lastY) / verticalSpan
                            lastY = ev.y
                            onBrightnessGesture(deltaFraction, false)
                        }

                        FullscreenGestureAxis.VOLUME -> {
                            val verticalSpan = (height * 0.65f).coerceAtLeast(1f)
                            val deltaFraction = -(ev.y - lastY) / verticalSpan
                            lastY = ev.y
                            onVolumeGesture(deltaFraction, false)
                        }

                        FullscreenGestureAxis.SEEK -> {
                            val horizontalSpan = (width * 0.78f).coerceAtLeast(1f)
                            val totalDx = ev.x - seekStartX
                            val targetSeconds = ((totalDx / horizontalSpan) * 90f)
                                .toInt()
                                .coerceIn(-120, 120)
                            if (targetSeconds != accumulatedSeekSeconds) {
                                accumulatedSeekSeconds = targetSeconds
                                onSeekGesture(targetSeconds, false, false)
                            }
                        }

                        FullscreenGestureAxis.NONE -> Unit
                    }
                }

                MotionEvent.ACTION_UP -> {
                    val finishedAxis = activeFullscreenGesture
                    val committedSeek = accumulatedSeekSeconds
                    activeFullscreenGesture = FullscreenGestureAxis.NONE
                    accumulatedSeekSeconds = 0
                    when (finishedAxis) {
                        FullscreenGestureAxis.BRIGHTNESS -> onBrightnessGesture(0f, true)
                        FullscreenGestureAxis.VOLUME -> onVolumeGesture(0f, true)
                        FullscreenGestureAxis.SEEK -> onSeekGesture(committedSeek, true, false)
                        FullscreenGestureAxis.NONE -> Unit
                    }
                }

                MotionEvent.ACTION_CANCEL -> {
                    cancelFullscreenGesture()
                }
            }
            return true
        }

        if (!isDragging) return super.onTouchEvent(ev)

        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (ev.pointerCount > 1) {
                    resetPull()
                    return false
                }
                val dy = (ev.y - downY - touchSlop * 2f).coerceAtLeast(0f)
                val progress = (dy / triggerDistancePx).coerceIn(0f, 1.2f)
                if (progress >= 1f && !thresholdCrossed) {
                    thresholdCrossed = true
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                } else if (progress < 0.9f) {
                    thresholdCrossed = false
                }
                updateProgress(progress)
            }

            MotionEvent.ACTION_UP -> {
                val shouldRefresh = currentProgress >= 1f
                resetPull()
                if (shouldRefresh) {
                    onRefreshTriggered()
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                resetPull()
            }
        }
        return true
    }

    private fun updateProgress(progress: Float) {
        if (currentProgress != progress) {
            currentProgress = progress
            onPullProgressChanged(progress)
        }
    }

    private fun resetPull() {
        isDragging = false
        thresholdCrossed = false
        updateProgress(0f)
    }

    private fun cancelFullscreenGesture() {
        val prev = activeFullscreenGesture
        activeFullscreenGesture = FullscreenGestureAxis.NONE
        accumulatedSeekSeconds = 0
        when (prev) {
            FullscreenGestureAxis.BRIGHTNESS -> onBrightnessGesture(0f, true)
            FullscreenGestureAxis.VOLUME -> onVolumeGesture(0f, true)
            FullscreenGestureAxis.SEEK -> onSeekGesture(0, false, true)
            FullscreenGestureAxis.NONE -> Unit
        }
    }
}
