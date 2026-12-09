package com.seedlessds.app.layouteditor.backgrounds

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.net.toUri
import com.seedlessds.app.layouteditor.domain.model.Background
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

internal class LayoutBackgrounds(context: Context) {
    private val app = context.applicationContext
    private val files = app.getSharedPreferences("layout_backgrounds", 0)
    private val names = app.getSharedPreferences("layout_background_names", 0)

    private fun model(id: UUID, value: String): Background {
        val uri = value.toUri()
        return Background(id, names.getString(id.toString(), null) ?: uri.lastPathSegment.orEmpty().substringAfterLast('/'), uri)
    }

    suspend fun get(id: UUID) = withContext(Dispatchers.IO) {
        files.getString(id.toString(), null)?.let { model(id, it) }
    }

    suspend fun list() = withContext(Dispatchers.IO) {
        files.all.mapNotNull { (key, value) ->
            val id = runCatching { UUID.fromString(key) }.getOrNull()
            if (id == null || value !is String) null else model(id, value)
        }.sortedBy { it.name }
    }

    suspend fun put(item: Background) = withContext(Dispatchers.IO) {
        val id = requireNotNull(item.id).toString()
        names.edit().putString(id, item.name).apply()
        files.edit().putString(id, item.uri.toString()).apply()
    }

    suspend fun remove(item: Background) = withContext(Dispatchers.IO) {
        val id = requireNotNull(item.id).toString()
        files.edit().remove(id).apply()
        names.edit().remove(id).apply()
    }

    suspend fun imageName(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            app.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0)?.substringBeforeLast('.') else null
            } ?: uri.lastPathSegment.orEmpty().substringAfterLast('/')
        } catch (_: SecurityException) { null }
        catch (_: java.io.IOException) { null }
    }
}
