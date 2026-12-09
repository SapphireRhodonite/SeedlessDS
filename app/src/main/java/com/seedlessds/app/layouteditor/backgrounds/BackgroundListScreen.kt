package com.seedlessds.app.layouteditor.backgrounds

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.FloatingActionButton
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Scaffold
import androidx.compose.material.SnackbarDuration
import androidx.compose.material.SnackbarResult
import androidx.compose.material.Text
import androidx.compose.material.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.rememberScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.seedlessds.app.R
import com.seedlessds.app.layouteditor.domain.model.Background
import com.seedlessds.app.layouteditor.ui.common.WatermelonScreenScaffold
import com.seedlessds.app.layouteditor.ui.common.component.dialog.TextInputDialog
import com.seedlessds.app.layouteditor.ui.common.component.dialog.rememberTextInputDialogState
import com.seedlessds.app.layouteditor.ui.theme.watermelon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import java.util.UUID

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun BackgroundListScreen(
    store: LayoutBackgrounds,
    selectedBackgroundId: UUID?,
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope,
    onBackgroundSelected: (Background?) -> Unit,
    onPreviewBackgroundClick: (Background) -> Unit,
    onBackClick: () -> Unit,
) {
    val context = LocalContext.current
    val textInputDialogState = rememberTextInputDialogState()
    val scope = rememberCoroutineScope()
    var backgrounds by remember { mutableStateOf<List<Background>?>(null) }
    suspend fun refresh() { backgrounds = store.list() }
    LaunchedEffect(store) { refresh() }
    val addBackgroundLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val name = store.imageName(uri)
            if (name == null) {
                Toast.makeText(context, R.string.layout_gallery_background_add_processing_failed, Toast.LENGTH_LONG).show()
            } else textInputDialogState.show(initialText = name, onConfirm = { label ->
                scope.launch {
                    try {
                        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        store.put(Background(UUID.nameUUIDFromBytes(uri.toString().toByteArray()), label, uri))
                        refresh()
                    } catch (_: SecurityException) {
                        Toast.makeText(context, R.string.layout_gallery_background_add_processing_failed, Toast.LENGTH_LONG).show()
                    }
                }
            })
        }
    }
    val backgroundDeletedMessage = stringResource(R.string.layout_gallery_background_deleted)
    val undoMessage = stringResource(R.string.layout_profile_undo)
    val scaffoldState = rememberScaffoldState()
    val coroutineScope = rememberCoroutineScope()

    WatermelonScreenScaffold(
        title = stringResource(R.string.layout_gallery_backgrounds),
        onBack = onBackClick,
        scaffoldState = scaffoldState,
        actions = {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable {
                        addBackgroundLauncher.launch(arrayOf("image/png", "image/jpeg"))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.layout_gallery_add),
                    contentDescription = stringResource(R.string.layout_gallery_action_backgrounds_new),
                    tint = watermelon.text,
                    modifier = Modifier.size(24.dp),
                )
            }
        },
    ) { padding ->
        if (backgrounds == null) {
            Loading(Modifier
                .systemBarsPadding()
                .padding(padding)
                .fillMaxSize())
        } else {
            BackgroundList(
                modifier = Modifier.fillMaxSize(),
                contentPadding = padding,
                backgrounds = listOf(null) + backgrounds.orEmpty(),
                selectedBackgroundId = selectedBackgroundId,
                sharedTransitionScope = sharedTransitionScope,
                animatedContentScope = animatedContentScope,
                onBackgroundClick = {
                    onBackgroundSelected(it)
                },
                onPreviewBackgroundClick = {
                    onPreviewBackgroundClick(it)
                },
                onDeleteBackgroundClick = {
                    coroutineScope.launch {
                        store.remove(it); refresh()
                        val result = scaffoldState.snackbarHostState.showSnackbar(
                            message = backgroundDeletedMessage,
                            actionLabel = undoMessage,
                            duration = SnackbarDuration.Long,
                        )

                        if (result == SnackbarResult.ActionPerformed) {
                            store.put(it); refresh()
                        }
                    }
                },
            )
        }
    }

    TextInputDialog(
        title = stringResource(R.string.layout_gallery_background_name),
        dialogState = textInputDialogState,
    )
}

@Composable
private fun Loading(modifier: Modifier) {
    Box(modifier) {
        CircularProgressIndicator(
            modifier = Modifier.align(Alignment.Center),
            color = watermelon.red,
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun BackgroundList(
    modifier: Modifier,
    contentPadding: PaddingValues,
    backgrounds: List<Background?>,
    selectedBackgroundId: UUID?,
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope,
    onBackgroundClick: (Background?) -> Unit,
    onPreviewBackgroundClick: (Background) -> Unit,
    onDeleteBackgroundClick: (Background) -> Unit,
) {
    LazyVerticalGrid(
        modifier = modifier.consumeWindowInsets(contentPadding),
        columns = GridCells.Adaptive(minSize = 140.dp),
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(LocalLayoutDirection.current) + 16.dp,
            top = contentPadding.calculateTopPadding() + 16.dp,
            end = contentPadding.calculateEndPadding(LocalLayoutDirection.current) + 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp + 56.dp + 16.dp, // Add FAB size and FAB padding
        ),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(backgrounds) {
            if (it == null) {
                NoneBackgroundItem(
                    isSelected = selectedBackgroundId == null,
                    onClick = { onBackgroundClick(null) },
                )
            } else {
                BackgroundItem(
                    background = it,
                    isSelected = selectedBackgroundId == it.id,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedContentScope = animatedContentScope,
                    onClick = { onBackgroundClick(it) },
                    onPreviewClick = { onPreviewBackgroundClick(it) },
                    onDeleteClick = { onDeleteBackgroundClick(it) },
                )
            }
        }
    }
}
