package com.seedlessds.app.emu

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.imageLoader
import androidx.compose.ui.unit.IntSize
import com.seedlessds.app.layouteditor.backgrounds.LayoutBackgrounds
import com.seedlessds.app.layouteditor.domain.model.Background
import com.seedlessds.app.layouteditor.domain.model.layout.BackgroundMode
import com.seedlessds.app.layouteditor.domain.model.layout.ScreenLayout

@Composable
internal fun ProfileBackground(screen: ScreenLayout, lcd: EditedLcdPair) {
    val id = screen.backgroundId ?: return
    val context = LocalContext.current
    val store = remember(context) { LayoutBackgrounds(context) }
    val image by produceState<Background?>(null, store, id) { value = store.get(id) }
    val uri = image?.takeIf { it.id == id }?.uri ?: return
    val alignment = when (screen.backgroundMode) {
        BackgroundMode.FIT_TOP -> Alignment.TopCenter
        BackgroundMode.FIT_BOTTOM -> Alignment.BottomCenter
        BackgroundMode.FIT_LEFT -> androidx.compose.ui.AbsoluteAlignment.CenterLeft
        BackgroundMode.FIT_RIGHT -> androidx.compose.ui.AbsoluteAlignment.CenterRight
        else -> Alignment.Center
    }
    AsyncImage(model = uri, contentDescription = null, alignment = alignment,
        contentScale = if (screen.backgroundMode == BackgroundMode.STRETCH) ContentScale.FillBounds else ContentScale.Fit,
        modifier = Modifier.fillMaxSize().drawWithContent {
            val a = lcd.top
            val b = lcd.bottom
            clipRect(a.x.toFloat(), a.y.toFloat(), a.right.toFloat(), a.bottom.toFloat(), ClipOp.Difference) {
                clipRect(b.x.toFloat(), b.y.toFloat(), b.right.toFloat(), b.bottom.toFloat(), ClipOp.Difference) {
                    this@drawWithContent.drawContent()
                }
            }
        })
}

@Composable
internal fun rememberPanelBackground(panel: ScreenLayout?, size: IntSize, enabled: Boolean): LayerBackground? {
    val context = LocalContext.current
    val id = panel?.backgroundId?.takeIf { enabled && size.width > 0 && size.height > 0 } ?: return null
    return androidx.compose.runtime.key(id, size, panel.backgroundMode) {
        val result by produceState<LayerBackground?>(null) {
            val image = LayoutBackgrounds(context).get(id) ?: return@produceState
            val request = coil.request.ImageRequest.Builder(context).data(image.uri)
                .size(size.width, size.height).allowHardware(false).build()
            val drawable = (context.imageLoader.execute(request) as? coil.request.SuccessResult)?.drawable
            (drawable as? android.graphics.drawable.BitmapDrawable)?.let { value = LayerBackground(it.bitmap, panel.backgroundMode) }
        }
        result
    }
}
