package com.example.glass

import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

val walls = listOf(
    listOf(Color(0xFF0B1E5B), Color(0xFF7B2FF7), Color(0xFFFF6FB5)),
    listOf(Color(0xFF00363A), Color(0xFF00A6A6), Color(0xFFF4E285)),
    listOf(Color(0xFF2B0A3D), Color(0xFFE5383B), Color(0xFFFFB347)),
    listOf(Color(0xFF05070D), Color(0xFF1F4068), Color(0xFF62D2E8))
)

private var cached: Pair<String, ImageBitmap?>? = null

@Composable
fun Wallpaper(prefs: Prefs, modifier: Modifier = Modifier.fillMaxSize()) {
    val context = LocalContext.current
    val image = remember(prefs.photo) {
        prefs.photo?.let { uri -> cached?.takeIf { it.first == uri }?.second ?: runCatching {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, Uri.parse(uri))) { d, info, _ ->
                var sample = 1
                while (info.size.height / sample > 2400) sample *= 2
                d.setTargetSampleSize(sample)
            }.asImageBitmap()
        }.getOrNull().also { cached = uri to it } }
    }
    if (image != null) Image(image, null, modifier, contentScale = androidx.compose.ui.layout.ContentScale.Crop)
    else {
        val colors = walls[prefs.wallpaper.toInt()]
        Canvas(modifier) {
            drawRect(Brush.linearGradient(colors))
            drawCircle(colors[2].copy(alpha = .8f), size.width * .45f, Offset(size.width * .85f, size.height * .25f))
            drawCircle(colors[1].copy(alpha = .9f), size.width * .55f, Offset(size.width * .1f, size.height * .75f))
        }
    }
}

/** Стекло: размытая копия обоев точно под панелью + тинт Material You + блик по краю. */
@Composable
fun Glass(prefs: Prefs, modifier: Modifier = Modifier, radius: Dp = 28.dp,
    shape: Shape = RoundedCornerShape(radius), tint: Color? = null, content: @Composable BoxScope.() -> Unit) {
    var pos by remember { mutableStateOf(Offset.Zero) }
    val metrics = LocalContext.current.resources.displayMetrics
    val view = LocalView.current
    Box(modifier.onGloballyPositioned { pos = it.positionInRoot() }.clip(shape)) {
        Box(Modifier.matchParentSize().graphicsLayer { scaleX = 1.12f; scaleY = 1.12f }) {
            Wallpaper(prefs, Modifier.layout { measurable, constraints ->
                val w = view.width.takeIf { it > 0 } ?: metrics.widthPixels
                val h = view.height.takeIf { it > 0 } ?: metrics.heightPixels
                val placeable = measurable.measure(Constraints.fixed(w, h))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    // Compose центрирует слишком большой элемент, компенсируем это
                    placeable.place(-pos.x.roundToInt() + (w - constraints.maxWidth) / 2,
                        -pos.y.roundToInt() + (h - constraints.maxHeight) / 2)
                }
            }.blur(prefs.blur.dp, BlurredEdgeTreatment.Unbounded))
        }
        Box(Modifier.matchParentSize()
            .background(tint ?: MaterialTheme.colorScheme.primaryContainer.copy(alpha = .28f))
            .border(1.5.dp, Brush.linearGradient(listOf(Color.White.copy(.7f), Color.White.copy(.05f), Color.White.copy(.35f))), shape))
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            0f to Color.White.copy(.28f), .4f to Color.White.copy(.04f), 1f to Color.White.copy(.12f))))
        content()
    }
}
