package com.seedlessds.app.layouteditor.backgrounds

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.*
import com.seedlessds.app.layouteditor.domain.model.Background
import com.seedlessds.app.layouteditor.ui.theme.MelonTheme
import java.util.UUID

class LayoutGalleryActivity : ComponentActivity() {
    @OptIn(ExperimentalSharedTransitionApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val selected = intent.getStringExtra("selected")?.let(UUID::fromString)
        val store = LayoutBackgrounds(this)
        setContent {
            var preview by remember { mutableStateOf<Background?>(null) }
            BackHandler(preview != null) { preview = null }
            MelonTheme {
                SharedTransitionLayout {
                    AnimatedContent(preview, label = "Gallery") { image ->
                        if (image != null) BackgroundPreviewScreen(image, this@SharedTransitionLayout, this) { preview = null }
                        else BackgroundListScreen(store, selected, this@SharedTransitionLayout, this, { picked ->
                            setResult(RESULT_OK, Intent().putExtra("selected", picked?.id?.toString()))
                            finish()
                        }, { preview = it }, ::finish)
                    }
                }
            }
        }
    }
}
