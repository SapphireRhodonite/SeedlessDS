package com.seedlessds.app.emu

import android.app.Activity
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.window.WindowSdkExtensions
import androidx.window.layout.*
import com.seedlessds.app.layouteditor.rememberEditorDisplays

internal class PanelVisit(val mode: PanelMode, val seam: FoldSeam?, val ratio: MutableState<Boolean>) {
    val routing get() = PanelRouting(mode, ratio.value, seam)
}

internal val LocalPanelVisit = staticCompositionLocalOf<PanelVisit?> { null }

@Suppress("RequiresWindowSdk")
@Composable
internal fun rememberPanelVisit(mirror: Boolean): PanelVisit {
    LocalPanelVisit.current?.let { return it }
    val view = LocalView.current
    val secondary = rememberEditorDisplays() != null
    val activity = remember(view) {
        generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()
    }
    val tracker = remember(activity) { activity?.let(WindowInfoTracker::getOrCreate) }
    var capable by remember(activity) { mutableStateOf(activity != null && (
        Build.VERSION.SDK_INT >= 30 && (activity.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE) ||
        (activity.getSystemService(android.content.Context.SENSOR_SERVICE) as? SensorManager)?.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE) != null) ||
        WindowSdkExtensions.getInstance().extensionVersion >= 6 && tracker?.supportedPostures?.isNotEmpty() == true)) }
    var features by remember(activity) { mutableStateOf(emptyList<FoldingFeature>()) }
    LaunchedEffect(activity, tracker) { if (activity != null && tracker != null)
        tracker.windowLayoutInfo(activity).collect { features = it.displayFeatures.filterIsInstance<FoldingFeature>() } }
    data class Bounds(val origin: IntOffset, val size: IntSize, val internal: Boolean, val dp: Float)
    var bounds by remember(view) { mutableStateOf<Bounds?>(null) }
    DisposableEffect(view, activity) {
        fun update() {
            val pos = IntArray(2)
            view.getLocationInWindow(pos)
            val d = view.display
            val maximum = activity?.let { WindowMetricsCalculator.getOrCreate().computeMaximumWindowMetrics(it).bounds }
            bounds = Bounds(IntOffset(pos[0], pos[1]), IntSize(view.width, view.height),
                d != null && (d.displayId == Display.DEFAULT_DISPLAY || d.isBuiltInPanel()),
                maximum?.let { minOf(it.width(),it.height()) / view.resources.displayMetrics.density } ?: 0f)
        }
        val listener = android.view.View.OnLayoutChangeListener { _,_,_,_,_,_,_,_,_ -> update() }
        val manager = view.context.getSystemService(android.content.Context.DISPLAY_SERVICE) as DisplayManager
        val displayListener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(id: Int) = update()
            override fun onDisplayRemoved(id: Int) = update()
            override fun onDisplayChanged(id: Int) = update()
        }
        view.addOnLayoutChangeListener(listener)
        manager.registerDisplayListener(displayListener, android.os.Handler(android.os.Looper.getMainLooper()))
        update()
        onDispose { view.removeOnLayoutChangeListener(listener); manager.unregisterDisplayListener(displayListener) }
    }
    val crossing = bounds?.let { b -> features.mapNotNull { f ->
        FoldSeam.inWindow(f,b.origin,b.size,requireDivider = false)?.let { f to it }
    } }.orEmpty()
    if (bounds?.internal == true && crossing.isNotEmpty()) SideEffect { capable = true }
    val mode = panelMode(secondary,mirror,bounds?.internal == true,crossing.isNotEmpty(),capable,
        if (features.isEmpty()) bounds?.dp ?: 0f else 0f)
    val ratio = remember(mode) { mutableStateOf(true) }
    val seam = if (mode == PanelMode.FOLD) crossing.firstOrNull { FoldSeam.divides(it.first) }?.second else null
    return PanelVisit(mode,seam,ratio)
}
