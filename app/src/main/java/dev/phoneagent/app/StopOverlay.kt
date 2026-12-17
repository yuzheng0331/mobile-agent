package dev.phoneagent.app

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.TextView
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

/**
 * T-072 悬浮停止窗：任务运行期间在屏幕右侧中部展示一枚半透明圆形「停」按钮，支持拖动与防重复点击。
 * 使用 [WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY]；无悬浮窗权限时不弹窗，直接返回 false。
 */
class StopOverlay(context: Context) {

    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService(WindowManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val generation = AtomicInteger(0)

    private var button: TextView? = null
    private var windowParams: WindowManager.LayoutParams? = null
    private var stopping = false
    private var onStopCallback: (() -> Unit)? = null

    /**
     * 显示悬浮停止按钮。需要 [Settings.canDrawOverlays] 权限；无权限时静默返回 `false`（不弹窗）。
     */
    fun show(taskLabel: String? = null, onStop: () -> Unit): Boolean {
        if (!Settings.canDrawOverlays(appContext)) return false
        val token = generation.incrementAndGet()
        mainHandler.post {
            if (generation.get() != token) return@post
            stopping = false
            onStopCallback = onStop
            val existing = button
            if (existing != null) {
                existing.text = TEXT_STOP
                existing.contentDescription = describe(taskLabel)
                return@post
            }
            val density = appContext.resources.displayMetrics.density
            val sizePx = (SIZE_DP * density).toInt()
            val marginPx = (MARGIN_DP * density).toInt()
            val bounds = windowManager.maximumWindowMetrics.bounds
            val params = WindowManager.LayoutParams(
                sizePx,
                sizePx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = marginPx  // 靠左缘，避开抖音右侧的关注/点赞/评论一列按钮
                y = ((bounds.height() - sizePx) / 2).coerceAtLeast(0)
            }
            val touchSlop = ViewConfiguration.get(appContext).scaledTouchSlop
            val view = TextView(appContext).apply {
                text = TEXT_STOP
                textSize = 12f
                typeface = Typeface.DEFAULT
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                alpha = OVERLAY_ALPHA
                elevation = 2f * density
                contentDescription = describe(taskLabel)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(120, 60, 60, 60))
                    setStroke((1.0f * density).toInt().coerceAtLeast(1), Color.argb(110, 255, 255, 255))
                }
                var downRawX = 0f
                var downRawY = 0f
                var startX = 0
                var startY = 0
                var dragging = false
                setOnTouchListener { v, event ->
                    val lp = windowParams ?: return@setOnTouchListener false
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downRawX = event.rawX
                            downRawY = event.rawY
                            startX = lp.x
                            startY = lp.y
                            dragging = false
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = (event.rawX - downRawX).toInt()
                            val dy = (event.rawY - downRawY).toInt()
                            if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                                dragging = true
                            }
                            if (dragging) {
                                val currentBounds = windowManager.maximumWindowMetrics.bounds
                                val maxX = (currentBounds.width() - sizePx).coerceAtLeast(0)
                                val maxY = (currentBounds.height() - sizePx).coerceAtLeast(0)
                                lp.x = (startX + dx).coerceIn(0, maxX)
                                lp.y = (startY + dy).coerceIn(0, maxY)
                                runCatching { windowManager.updateViewLayout(v, lp) }
                            }
                            true
                        }
                        MotionEvent.ACTION_UP -> {
                            if (!dragging && !stopping) {
                                stopping = true
                                (v as? TextView)?.text = TEXT_STOPPING
                                onStopCallback?.invoke()
                            }
                            true
                        }
                        MotionEvent.ACTION_CANCEL -> true
                        else -> false
                    }
                }
            }
            runCatching { windowManager.addView(view, params) }
                .onSuccess {
                    button = view
                    windowParams = params
                }
                .onFailure { e ->
                    Log.w(TAG, "StopOverlay addView failed: ${e.message}")
                    button = null
                    windowParams = null
                }
        }
        return true
    }

    /** 隐藏悬浮停止窗并重置内部状态。 */
    fun hide() {
        generation.incrementAndGet()
        mainHandler.post {
            button?.let { view ->
                runCatching { windowManager.removeView(view) }
                    .onFailure { e -> Log.w(TAG, "StopOverlay removeView failed: ${e.message}") }
            }
            button = null
            windowParams = null
            stopping = false
            onStopCallback = null
        }
    }

    private fun describe(taskLabel: String?): String =
        if (taskLabel.isNullOrBlank()) "停止当前任务" else "停止当前任务：$taskLabel"

    private companion object {
        const val TAG = "PhoneAgent"
        const val SIZE_DP = 36
        const val MARGIN_DP = 8
        const val OVERLAY_ALPHA = 0.5f
        const val TEXT_STOP = "停"
        const val TEXT_STOPPING = "停…"
    }
}
