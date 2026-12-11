package com.seedlessds.app.emu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.app.Activity
import androidx.core.content.ContextCompat
import android.app.Presentation
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PixelFormat
import android.hardware.display.DeviceProductInfo
import android.os.Build
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.view.Display
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout

object ExternalSurface {
    internal data class Geometry(val width: Int, val height: Int, val generation: Int, val intervalNs: Long = 0L)

    @Volatile internal var geometry: Geometry? = null
        private set

    class Snap(val surface: Surface, val width: Int, val height: Int, val generation: Int,
               val control: android.view.SurfaceControl? = null)

    private val lock = Object()
    private var surface: Surface? = null
    private var width = 0
    private var height = 0
    private var generation = 0
    private var control: android.view.SurfaceControl? = null

    @Volatile var active = false
        private set

    @Volatile var attached = false

    fun publish(s: Surface, w: Int, h: Int, c: android.view.SurfaceControl? = null, intervalNs: Long = 0L) = synchronized(lock) {
        surface = s; width = w; height = h; generation++; active = true; control = c
        geometry = Geometry(w, h, generation, intervalNs)
    }

    fun clear(expected: Surface? = null) = synchronized(lock) {
        if (expected != null && surface !== expected) return@synchronized
        surface = null; width = 0; height = 0; generation++; active = false; control = null
        geometry = null
    }

    fun <T> withSurface(block: (Snap?) -> T): T = synchronized(lock) {
        val s = surface
        block(if (s != null && s.isValid) Snap(s, width, height, generation, control) else null)
    }
}

object ExternalLayout {
    @Volatile internal var visitRatio: Boolean? = null
    @Volatile internal var profile: EditedPanel? = null
    @Volatile internal var background: LayerBackground? = null

    @Volatile var dpi: FloatArray? = null

    fun rect(viewW: Int, viewH: Int): FloatArray {
        if (viewW <= 0 || viewH <= 0) return floatArrayOf(0f, 0f, 0f, 0f)
        val cfg = SettingsRepo.current
        profile?.pixels(viewW, viewH)?.let { return it }
        val fullscreen = cfg.extDisplayType == 2
        val border = (1f - cfg.extDisplayBorder / 100f) * ControlLayout.extScale.coerceIn(0.25f, 1f)
        var fracW = 1f
        var fracH = 1f
        
        if (cfg.dualScreenPreset != DualScreenPresets.OFF) {
            dpi.let { d -> DualScreenPresets.publishExternal(DualScreenPresets.panel(viewW, viewH, d?.get(0) ?: 0f, d?.get(1) ?: 0f, d?.get(2)?.toInt() ?: 0)) }
            val r = DualScreenPresets.rect(
                viewW.toFloat(), viewH.toFloat(),
                keepRatio = visitRatio ?: cfg.dsKeepRatio,
                integer = cfg.integerScale,
                fillW = cfg.dsExtFillW,
                fillH = cfg.dsExtFillH,
                align = cfg.dsExtAlign,
                horizontal = cfg.dsExtHorizontal,
                sameSize = cfg.dsSameSize,
                own = DualScreenPresets.panelExternal,
                other = DualScreenPresets.panelInternal,
            )
            return r
        } else if (!fullscreen) {
            val srcAspect = 256f / 192f
            val dispAspect = viewW.toFloat() / viewH.toFloat()
            if (dispAspect > srcAspect) fracW = srcAspect / dispAspect else fracH = dispAspect / srcAspect
        }
        val slot = floatArrayOf(
            (1f - fracW * border) / 2f * viewW,
            ((1f - fracH * border) / 2f) * viewH,
            fracW * border * viewW,
            fracH * border * viewH,
        )
        return if (cfg.dualScreenPreset == DualScreenPresets.OFF) cfg.layoutSlotFit(true, external = true).fit(slot) else slot
    }
}

class ExtSurfaceView(context: Context, private val lowLatency: Boolean) : SurfaceView(context) {

    @Volatile var touchSink: ((Boolean, Int) -> Unit)? = null

    private val stylusInput = StylusInput { active, packed -> touchSink?.invoke(active, packed) }

    val screenRectPx: FloatArray get() = ExternalLayout.rect(width, height)

    init {
        holder.setFormat(PixelFormat.RGB_565)
        holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(h: SurfaceHolder) {}
            override fun surfaceChanged(h: SurfaceHolder, format: Int, w: Int, hh: Int) {
                val rate = display?.refreshRate ?: 0f
                val interval = if (rate.isFinite() && rate > 0f) (1_000_000_000.0 / rate).toLong() else 0L
                ExternalSurface.publish(h.surface, w, hh,
                    if (android.os.Build.VERSION.SDK_INT >= 29) this@ExtSurfaceView.surfaceControl else null, interval)
            }
            override fun surfaceDestroyed(h: SurfaceHolder) = ExternalSurface.clear(h.surface)
        })
        keepScreenOn = true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val profile = ExternalLayout.profile?.takeIf { it.matches(width, height) }
        if (touchSink == null || (profile == null && DualScreenPresets.externalScreen(SettingsRepo.current) != 1)) {
            stylusInput.cancel()
            return false
        }
        val rect = screenRectPx
        val index = event.actionIndex
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val id = event.getPointerId(index).toLong()
                val x = event.getX(index)
                val y = event.getY(index)
                val accepted = if (profile == null) stylusInput.down(id, x, y, rect)
                    else profile.layers.touchTarget(x, y)?.let { stylusInput.downInLayer(id, x, y, it) } == true
                if (accepted && lowLatency) requestUnbufferedDispatch(event)
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    val acquired = stylusInput.move(event.getPointerId(i).toLong(), event.getX(i), event.getY(i), rect)
                    if (acquired && lowLatency) requestUnbufferedDispatch(event)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> stylusInput.up(event.getPointerId(index).toLong())
            MotionEvent.ACTION_CANCEL -> stylusInput.cancel()
        }
        return true
    }
}

private class ExtEditOverlay(ctx: Context, private val onTap: () -> Unit) : View(ctx) {
    var glRef: ExtSurfaceView? = null
    private var editing = false
    private var selected = false
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFFFFC107.toInt() }

    fun setState(e: Boolean, s: Boolean) {
        editing = e; selected = s
        visibility = if (e) VISIBLE else GONE
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val g = glRef ?: return
        if (!editing) return
        val r = g.screenRectPx
        if (r[2] > 0f && r[3] > 0f) {
            paint.strokeWidth = if (selected) 6f else 3f
            paint.alpha = if (selected) 255 else 95
            paint.pathEffect = DashPathEffect(floatArrayOf(if (selected) 32f else 18f, 18f), 0f)
            val inset = paint.strokeWidth / 2f
            canvas.drawRoundRect(r[0] + inset, r[1] + inset, r[0] + r[2] - inset, r[1] + r[3] - inset, 20f, 20f, paint)
        }
        postInvalidateOnAnimation()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (editing && event.actionMasked == MotionEvent.ACTION_DOWN) { onTap(); return true }
        return false
    }
}

private class DsPresentation(
    private val owner: Activity, display: Display, private val openPanel: Boolean, private val hostContent: Boolean, lowLatency: Boolean, cloneFrame: Boolean, touchSink: ((Boolean, Int) -> Unit)?, onTap: () -> Unit
) : Presentation(owner, display) {
    private var panelSession: GamePanelActivity.Session? = null

    fun showOnPanel(): Boolean {
        if (!hostContent) {
            show()
            return true
        }
        panelSession = GamePanelActivity.open(owner, display, buildContent())
        return panelSession != null
    }

    override fun dismiss() {
        if (hostContent) {
            panelSession?.close()
            panelSession = null
        } else super.dismiss()
    }

    override fun onStart() {
        super.onStart()
        if (openPanel) panelSession = GamePanelActivity.open(owner, display)
    }

    override fun onStop() {
        panelSession?.close()
        panelSession = null
        super.onStop()
    }

    val glView = ExtSurfaceView(context, lowLatency).apply { this.touchSink = touchSink }
    private val frame = if (cloneFrame) PhantomFrame(context) { listOf(glView.screenRectPx) } else null
    private val overlay = ExtEditOverlay(context, onTap).apply { glRef = glView; visibility = View.GONE }
    private val pauseShade = View(context).apply { setBackgroundColor(0xD6000000.toInt()); visibility = View.GONE }
    lateinit var content: FrameLayout
        private set

    private fun buildContent(): FrameLayout {
        runCatching {
            val dm = android.util.DisplayMetrics()
            @Suppress("DEPRECATION") display.getRealMetrics(dm)
            val physical = DeviceProfiles.dpiFor(context, display)
            ExternalLayout.dpi = floatArrayOf(physical ?: dm.xdpi, physical ?: dm.ydpi, dm.densityDpi.toFloat())
            com.seedlessds.app.AppLog.w("reconDS", "EXTERNAL dpi=${dm.xdpi}x${dm.ydpi} density=${dm.densityDpi} ${dm.widthPixels}x${dm.heightPixels}")
        }
        val root = FrameLayout(context).also { content = it }
        root.addView(glView, FrameLayout.LayoutParams(-1, -1))
        frame?.let { root.addView(it, FrameLayout.LayoutParams(-1, -1)) }
        root.addView(overlay, FrameLayout.LayoutParams(-1, -1))
        root.addView(pauseShade, FrameLayout.LayoutParams(-1, -1))
        return root
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        setContentView(buildContent())
        window?.let { w ->
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(w, false)
            androidx.core.view.WindowInsetsControllerCompat(w, glView).apply {
                hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior =
                    androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }
    fun setEdit(editing: Boolean, selected: Boolean) = overlay.setState(editing, selected)
    fun setPauseShade(shown: Boolean) { pauseShade.visibility = if (shown) View.VISIBLE else View.GONE }
    fun applyDisplaySettings() { overlay.invalidate(); frame?.invalidate() }
}

class ExternalDisplayManager(private val ctx: Activity, private val lowLatency: Boolean, private val cloneFrame: Boolean = false) {
    private val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private var presentation by mutableStateOf<DsPresentation?>(null)
    private var started = false
    private var pauseShade = false

    @Volatile var touchSink: ((Boolean, Int) -> Unit)? = null

    private val listener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refresh()
        override fun onDisplayRemoved(displayId: Int) = refresh()
        override fun onDisplayChanged(displayId: Int) = refresh()
    }

    fun start() {
        if (started || SettingsRepo.current.extDisplayType == 0) return
        started = true
        dm.registerDisplayListener(listener, null)
        refresh()
    }

    fun stop() {
        started = false
        ExternalInfoController.reservePanel(this, null)
        DualScreenPresets.setMainOnLowerPanel(false)
        ExternalSurface.attached = false
        runCatching { dm.unregisterDisplayListener(listener) }
        dismiss()
    }

    internal val controlsHost: FrameLayout? get() = presentation?.content
    val isConnected: Boolean get() = presentation != null
    @Volatile var onTap: (() -> Unit)? = null
    @Volatile private var editing = false
    @Volatile private var extSelected = false
    fun applyDisplaySettings() { presentation?.applyDisplaySettings() }
    fun setPauseShade(shown: Boolean) { pauseShade = shown; presentation?.setPauseShade(shown) }
    fun setEdit(editing: Boolean, selected: Boolean) {
        this.editing = editing; this.extSelected = selected
        presentation?.setEdit(editing, selected)
    }

    private fun isRealDisplay(d: Display): Boolean =
        d.state == Display.STATE_ON && (d.flags and Display.FLAG_PRIVATE) == 0

    private fun dismiss() {
        ExternalSurface.clear()
        presentation?.dismiss()
        presentation = null
    }

    private fun refresh() {
        if (!started) return
        val own = ContextCompat.getDisplayOrDefault(ctx)
        val presentations = dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .filter { it.displayId != own.displayId && it.isValid && isRealDisplay(it) }
        val partner = if (own.isBuiltInPanel()) {
            presentations.firstOrNull { it.isBuiltInPanel() } ?: dm.getDisplay(Display.DEFAULT_DISPLAY)?.takeIf {
                ctx is GameActivity && it.displayId != own.displayId && it.isValid && isRealDisplay(it) &&
                    it.isBuiltInPanel() && GamePanelActivity.canOpen(ctx, it)
            }
        } else null
        val disp = partner ?: presentations.firstOrNull()
        val builtInPair = partner != null
        if (ctx is GameActivity) ExternalInfoController.reservePanel(this, disp?.displayId)
        DualScreenPresets.setMainOnLowerPanel(builtInPair && disp?.displayId == Display.DEFAULT_DISPLAY)
        if (disp == null) {
            dismiss()
            ExternalSurface.attached = false
            return
        }
        if (presentation?.display?.displayId == disp.displayId) return
        dismiss()
        val openPanel = ctx is GameActivity && builtInPair && own.displayId == Display.DEFAULT_DISPLAY
        val hostContent = presentations.none { it.displayId == disp.displayId }
        val next = DsPresentation(ctx, disp, openPanel, hostContent, lowLatency, cloneFrame, touchSink) { onTap?.invoke() }
        next.setEdit(editing, extSelected)
        next.setPauseShade(pauseShade)
        presentation = next.takeIf { runCatching { it.showOnPanel() }.getOrDefault(false) }
        ExternalSurface.attached = presentation != null
        if (presentation == null) ExternalInfoController.reservePanel(this, null)
    }
}

internal fun Display.isBuiltInPanel(): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        when (deviceProductInfo?.connectionToSinkType) {
            DeviceProductInfo.CONNECTION_TO_SINK_BUILT_IN -> return true
            DeviceProductInfo.CONNECTION_TO_SINK_DIRECT, DeviceProductInfo.CONNECTION_TO_SINK_TRANSITIVE -> return false
            DeviceProductInfo.CONNECTION_TO_SINK_UNKNOWN, null -> Unit
        }
    }
    return flags and Display.FLAG_PRIVATE == 0 && (name == "Built-in Screen" || name == "Built-in Screen#2")
}
