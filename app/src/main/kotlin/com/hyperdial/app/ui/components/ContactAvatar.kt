package com.hyperdial.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.hyperdial.app.data.util.PhoneNumberHelper

// Exact HyperOS/MIUI steel-blue default silhouette avatar palette from user screenshots
private val SilhouetteBgDark = Color(0xFFAEC0D6)
private val SilhouetteFgDark = Color(0xFF0A0D12)

/**
 * Lightweight, 120fps-friendly contact avatar.
 * Uses plain Coil AsyncImage (NO SubcomposeAsyncImage!) resized to the exact pixel dimensions
 * so LazyColumn scrolling stays zero-jank with hundreds of contacts/call logs.
 */
@Composable
fun ContactAvatar(
    displayName: String,
    photoUri: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    cacheKeySalt: Long = 0L,
    useMonogramFallback: Boolean = false,
    monogramColor: Color = Color(0xFF8C6B62)
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sizePx = remember(size, density) { with(density) { size.roundToPx().coerceAtLeast(64) } }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (useMonogramFallback) monogramColor else SilhouetteBgDark),
        contentAlignment = Alignment.Center
    ) {
        if (useMonogramFallback && photoUri.isNullOrBlank()) {
            val initial = remember(displayName) {
                PhoneNumberHelper.extractInitials(displayName).take(1).lowercase()
            }
            Text(
                text = initial,
                color = Color.White,
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.Medium
            )
        } else {
            // Draw crisp MIUI person silhouette underneath immediately so zero blank flash occurs
            PersonSilhouetteGlyph(modifier = Modifier.fillMaxSize())
        }

        if (!photoUri.isNullOrBlank()) {
            val request = remember(photoUri, sizePx, cacheKeySalt) {
                ImageRequest.Builder(context)
                    .data(photoUri)
                    .size(sizePx, sizePx)
                    .memoryCacheKey("${photoUri}_${sizePx}_$cacheKeySalt")
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun PersonSilhouetteGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Head
        drawCircle(
            color = SilhouetteFgDark,
            radius = w * 0.21f,
            center = Offset(w * 0.5f, h * 0.36f)
        )
        // Shoulders
        drawOval(
            color = SilhouetteFgDark,
            topLeft = Offset(w * 0.12f, h * 0.61f),
            size = Size(w * 0.76f, h * 0.54f)
        )
    }
}
