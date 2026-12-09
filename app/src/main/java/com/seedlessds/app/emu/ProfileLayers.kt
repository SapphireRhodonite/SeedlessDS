package com.seedlessds.app.emu

import com.seedlessds.app.layouteditor.domain.model.Rect
import com.seedlessds.app.layouteditor.domain.model.layout.LayoutComponent
import com.seedlessds.app.layouteditor.domain.model.layout.PositionedLayoutComponent

internal data class ProfileLayer(val rect: Rect, val bottom: Boolean, val hybrid: Boolean, val alpha: Float)

internal data class ProfileLayers(val width: Int, val height: Int, val backToFront: List<ProfileLayer>, val individualTiles: Boolean = false, val hasBackground: Boolean = false) {
    val topTile = tile(false, 0)
    val bottomTile = tile(true, topTile.height)
    data class Tile(val bottom: Boolean, val rect: Rect)
    val tiles: List<Tile> = if (!individualTiles) listOf(Tile(false, topTile), Tile(true, bottomTile)) else buildList {
        var y = 0
        for (layer in backToFront) {
            val r = layer.rect
            if (none { it.bottom == layer.bottom && it.rect.width == r.width && it.rect.height == r.height }) {
                add(Tile(layer.bottom, Rect(0, y, r.width, r.height)))
                y += r.height
            }
        }
    }
    val atlasWidth = tiles.maxOfOrNull { it.rect.width } ?: 1
    val atlasHeight = tiles.lastOrNull()?.rect?.bottom ?: 1
    fun source(layer: ProfileLayer): Rect = if (individualTiles) tiles.first {
        it.bottom == layer.bottom && it.rect.width == layer.rect.width && it.rect.height == layer.rect.height
    }.rect else if (layer.bottom) bottomTile else topTile

    data class Direct(val x: Int, val y: Int, val copies: List<ProfileLayer>)

    fun direct(): Direct? {
        if (hasBackground || individualTiles || backToFront.size < 3 || backToFront.any { it.alpha != 1f }) return null
        val top = backToFront.firstOrNull { !it.bottom && it.rect.width == topTile.width && it.rect.height == topTile.height } ?: return null
        val bottom = backToFront.firstOrNull { it.bottom && it.rect.width == bottomTile.width && it.rect.height == bottomTile.height } ?: return null
        if (bottom.rect.x != top.rect.x || bottom.rect.y != top.rect.bottom) return null
        for ((index, layer) in backToFront.withIndex()) {
            val a = layer.rect
            for (i in 0 until index) {
                val b = backToFront[i].rect
                if (a.x < b.right && b.x < a.right && a.y < b.bottom && b.y < a.bottom) return null
            }
        }
        return Direct(top.rect.x, height - bottom.rect.bottom, backToFront.filter { it !== top && it !== bottom })
    }

    private fun tile(bottom: Boolean, y: Int): Rect {
        val layers = backToFront.filter { it.bottom == bottom }
        return Rect(0, y, layers.maxOfOrNull { it.rect.width } ?: 1, layers.maxOfOrNull { it.rect.height } ?: 1)
    }

    fun touchTarget(x: Float, y: Float): Rect? {
        for (i in backToFront.indices.reversed()) {
            val layer = backToFront[i]
            val r = layer.rect
            if (x < r.x || y < r.y || x >= r.right || y >= r.bottom) continue
            if (layer.bottom) return r
            if (layer.hybrid) return null
        }
        return null
    }

    companion object {
        fun from(w: Int, h: Int, pieces: List<PositionedLayoutComponent>, swap: Boolean, panel: Boolean = false, individualTiles: Boolean = false, hasBackground: Boolean = false): ProfileLayers? {
            val screens = pieces.filter { it.isScreen() }
            if (screens.isEmpty() && !panel) return null
            if (!panel && screens.size == 1 && screens[0].component == LayoutComponent.HYBRID_SCREEN && screens[0].alpha == 1f) return null
            if (!panel && screens.size == 2 && screens.none { it.component == LayoutComponent.HYBRID_SCREEN || it.alpha != 1f }) {
                val a = screens[0].rect
                val b = screens[1].rect
                if (a.right <= b.x || b.right <= a.x || a.bottom <= b.y || b.bottom <= a.y) return null
            }
            val layers = mutableListOf<ProfileLayer>()
            for (piece in screens.sortedBy { if (it.onTop) 0 else 1 }.asReversed()) {
                val r = piece.rect
                if (r.width !in 1..w || r.height !in 1..h || piece.alpha !in 0f..1f) return null
                if (panel) {
                    if (r.x <= -r.width || r.x >= w || r.y <= -r.height || r.y >= h) continue
                } else if (r.x !in 0..(w-r.width) || r.y !in 0..(h-r.height)) return null
                if (piece.component == LayoutComponent.HYBRID_SCREEN) {
                    val split = r.height / 2
                    if (split == 0) return null
                    layers += ProfileLayer(r.copy(height = split), false, true, piece.alpha)
                    layers += ProfileLayer(r.copy(y = r.y + split, height = r.height - split), true, true, piece.alpha)
                } else layers += ProfileLayer(r, (piece.component == LayoutComponent.BOTTOM_SCREEN) != swap, false, piece.alpha)
            }
            return ProfileLayers(w, h, layers, individualTiles, hasBackground)
        }
    }
}
