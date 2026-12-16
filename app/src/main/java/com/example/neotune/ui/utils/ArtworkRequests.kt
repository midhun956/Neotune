package com.example.neotune.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import com.example.neotune.data.model.artworkAt
import com.example.neotune.data.model.scaledArtPx

/**
 * Builds and remembers a constraint-aware, density-scaled Coil [ImageRequest]
 * so compact rows (~160px) and large cards (~480px) fetch and decode only the
 * pixels their slot actually needs.
 */
@Composable
fun rememberArtworkRequest(
    url: String?,
    basePx: Int,
    maxPx: Int = basePx,
): ImageRequest? {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val px = remember(density, basePx, maxPx) { scaledArtPx(basePx, density, maxPx) }
    return remember(context, url, px) {
        url.artworkAt(px)?.let { sizedUrl ->
            ImageRequest.Builder(context)
                .data(sizedUrl)
                .size(px)
                .precision(Precision.INEXACT)
                .build()
        }
    }
}

@Composable
fun ArtworkImage(
    url: String?,
    basePx: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    maxPx: Int = basePx,
) {
    val request = rememberArtworkRequest(url = url, basePx = basePx, maxPx = maxPx)
    if (request != null) {
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    }
}
