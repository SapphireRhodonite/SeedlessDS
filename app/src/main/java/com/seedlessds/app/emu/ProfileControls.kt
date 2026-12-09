package com.seedlessds.app.emu

import androidx.compose.foundation.layout.fillMaxSize
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import android.view.HapticFeedbackConstants
import com.seedlessds.core.SeedlessCore
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import com.seedlessds.app.layouteditor.domain.model.layout.LayoutComponent
import com.seedlessds.app.layouteditor.domain.model.layout.LayoutComponent.*
import com.seedlessds.app.layouteditor.domain.model.layout.PositionedLayoutComponent
import com.seedlessds.app.layouteditor.domain.model.layout.VirtualButtonMode
import com.seedlessds.app.layouteditor.ui.common.componentbuilders.SingleButtonLayoutComponentViewBuilder
import com.seedlessds.app.layouteditor.utils.getLayoutComponentName
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val cartridgeKeys = mapOf(
    BUTTON_A to EmulatorActivity.A, BUTTON_B to EmulatorActivity.B, BUTTON_X to EmulatorActivity.X,
    BUTTON_Y to EmulatorActivity.Y, BUTTON_L to EmulatorActivity.L, BUTTON_R to EmulatorActivity.R,
    BUTTON_START to EmulatorActivity.START, BUTTON_SELECT to EmulatorActivity.SELECT,
)

@Composable
internal fun ProfileControls(
    pieces: List<PositionedLayoutComponent>, glView: DsGlView, settings: DsSettings,
    opacity: Float, hidden: Boolean, hideAll: Boolean, mapped: KeyMap.Mapped, onCommand: (LayoutComponent) -> Unit,
) {
    val density = LocalDensity.current
    val view = LocalView.current
    val haptic = { if (settings.hapticFeedback) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); Unit }
    if (hideAll) return
    for (piece in pieces) {
        val type = piece.component
        val action = when (type) {
            BUTTON_FAST_FORWARD_TOGGLE -> 1
            BUTTON_QUICK_SAVE -> 2
            BUTTON_QUICK_LOAD -> 3
            BUTTON_SWAP_SCREENS -> 4
            BUTTON_SWAP_LAYOUTS -> 5
            BUTTON_TOGGLE_SOFT_INPUT -> 6
            BUTTON_HOLD_MIC -> 7
            BUTTON_CYCLE_LAYOUT -> 8
            BUTTON_TURBO -> 9
            else -> null
        }
        if (action in mapped.actions || cartridgeKeys[type] in mapped.buttons) continue
        if (type.isScreen() || type == SLOT2_ANALOG || type == BUTTON_REWIND ||
            (hidden && type != BUTTON_TOGGLE_SOFT_INPUT)) continue
        key(type) {
            val rect = piece.rect
            val position = Modifier.absoluteOffset { IntOffset(rect.x, rect.y) }
            val alpha = (piece.alpha * opacity).coerceIn(0f, 1f)
            if (type == DPAD || type == BUTTONS) {
                Box(position) {
                    val cellDensity = minOf(rect.width, rect.height) / (if (type == DPAD) 156f else 168f)
                    CompositionLocalProvider(LocalDensity provides Density(cellDensity, density.fontScale)) {
                        if (type == DPAD) Dpad(Modifier, glView, alpha, haptic, false, settings.padStyle, mapped.buttons)
                        else FaceButtons(Modifier, glView, alpha, haptic, false, settings.padStyle, settings.slideFaceButtons, mapped.buttons)
                    }
                }
            } else {
                val size = with(density) { position.requiredSize(rect.width.toDp(), rect.height.toDp()) }
                val code = cartridgeKeys[type]
                val input = if (type == BUTTON_HOLD_MIC) Modifier.pointerInput(type) {
                    detectTapGestures(onPress = {
                        haptic()
                        SeedlessCore.whitenoise(true)
                        try { tryAwaitRelease() } finally { SeedlessCore.whitenoise(false) }
                    })
                } else if (code == null) Modifier.clickable { haptic(); onCommand(type) }
                    else keyGesture(glView, code, piece.buttonMode, haptic)
                val drawable = remember(type) { SingleButtonLayoutComponentViewBuilder(type).getInputDrawable() }
                Image(painterResource(drawable), stringResource(getLayoutComponentName(type)), size.alpha(alpha).then(input))
            }
        }
    }
}

@Composable
private fun keyGesture(glView: DsGlView, code: Int, mode: VirtualButtonMode, haptic: () -> Unit): Modifier {
    var down by remember(glView, code, mode) { mutableStateOf(false) }
    fun set(value: Boolean) {
        if (value != down) {
            down = value
            glView.setButton(code, value)
        }
    }
    DisposableEffect(glView, code, mode) { onDispose { set(false) } }
    val feedback by rememberUpdatedState(haptic)
    return Modifier.pointerInput(glView, code, mode) {
        detectTapGestures(onPress = {
            coroutineScope {
                set(if (mode == VirtualButtonMode.TOGGLE) !down else true)
                feedback()
                val turbo = if (mode == VirtualButtonMode.TURBO) launch {
                    while (true) { delay(50); set(!down) }
                } else null
                var released = false
                try { released = tryAwaitRelease() } finally {
                    turbo?.cancel()
                    if (!released || mode != VirtualButtonMode.TOGGLE) set(false)
                }
            }
        })
    }
}

@Composable
internal fun SecondaryProfileControls(host: android.widget.FrameLayout, content: @Composable () -> Unit) {
    val parent = rememberCompositionContext()
    val current by rememberUpdatedState(content)
    val owner = LocalView.current
    DisposableEffect(host, parent) {
        val controls = androidx.compose.ui.platform.ComposeView(host.context).apply {
            setViewTreeLifecycleOwner(owner.findViewTreeLifecycleOwner())
            setViewTreeSavedStateRegistryOwner(owner.findViewTreeSavedStateRegistryOwner())
            setParentCompositionContext(parent)
            setContent { Box(androidx.compose.ui.Modifier.fillMaxSize()) { current() } }
        }
        host.addView(controls, android.widget.FrameLayout.LayoutParams(-1, -1))
        onDispose { controls.disposeComposition(); host.removeView(controls) }
    }
}
