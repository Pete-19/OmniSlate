package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.omnislate.app.ui.theme.PlaymatPatternCanvas
import com.omnislate.app.ui.theme.TabletopPalette
import com.omnislate.app.ui.theme.TabletopThemeId
import com.omnislate.app.ui.theme.deriveScryfallArtCropUri
import java.io.File

@Composable
internal fun PlaymatBackdrop(
    tabletopThemeId: TabletopThemeId,
    commanderBackdropUri: String?,
    customPlaymatFile: File?,
    playmatDimAlpha: Float,
    tabletopPalette: TabletopPalette
) {
    // Full-bleed Playmat Texture or Commander Art / Custom Photo Backdrop
    if (tabletopThemeId == TabletopThemeId.COMMANDER_ART && !commanderBackdropUri.isNullOrBlank()) {
        val scryfallArtCropUri = remember(commanderBackdropUri) {
            deriveScryfallArtCropUri(commanderBackdropUri)
        }
        var artCropFailed by remember(commanderBackdropUri) { mutableStateOf(false) }
        val usePureArtCrop = scryfallArtCropUri != null && !artCropFailed

        if (usePureArtCrop) {
            AsyncImage(
                model = scryfallArtCropUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = BiasAlignment(0f, -0.35f),
                onError = { artCropFailed = true },
                modifier = Modifier
                    .fillMaxSize()
                    .blur(2.dp)
            )
        } else {
            // Offline / non-Scryfall fallback: zoom directly into the MTG card's upper artwork window
            AsyncImage(
                model = commanderBackdropUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = BiasAlignment(0f, -0.68f),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.38f
                        scaleY = 1.38f
                    }
                    .blur(2.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = playmatDimAlpha.coerceIn(0.25f, 0.88f)))
        )
    } else if (tabletopThemeId == TabletopThemeId.CUSTOM_IMAGE && customPlaymatFile != null) {
        AsyncImage(
            model = customPlaymatFile,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = playmatDimAlpha.coerceIn(0.25f, 0.88f)))
        )
    }
    // Procedural texture overlay (draws when preset has a pattern OR user picked an explicit override)
    PlaymatPatternCanvas(
        palette = tabletopPalette,
        modifier = Modifier.fillMaxSize()
    )
}
