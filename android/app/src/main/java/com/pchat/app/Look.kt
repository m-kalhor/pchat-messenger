package com.pchat.app

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/**
 * 1.9: the Telegram-like look: blue top bars, a patterned green-blue chat wallpaper (Sepan's own doodles,
 * the same tile as the web app's wallpaper.svg), green ticks on my bubbles. Dark mode gets a dark version.
 */
object Look {
    /** 1.28: the main colour the user picks in Settings (light value, dark value); 0 = Sepan blue */
    class Accent(val name: String, val light: Color, val dark: Color)
    val accents = listOf(
        Accent("آبی سپن", Color(0xFF2A73C9), Color(0xFF5EB5F7)),
        Accent("سبزآبی", Color(0xFF138A72), Color(0xFF4FD1B5)),
        Accent("بنفش", Color(0xFF7352C7), Color(0xFFB39DFF)),
        Accent("نارنجی", Color(0xFFD9691A), Color(0xFFFFB066)),
        Accent("صورتی", Color(0xFFC93A70), Color(0xFFFF8FB8)),
    )
    fun accent(i: Int): Accent = accents[i.coerceIn(0, accents.size - 1)]
    val headDark = Color(0xFF17212B)
    /** the accent on the always-dark call screens */
    val callAccent: Color get() = accent(Prefs.accent.value).light

    /** 1.28: Vazirmatn, shipped inside the app so every phone shows the same Persian letters */
    val font = FontFamily(
        Font(R.font.vazirmatn_regular, FontWeight.Normal),
        Font(R.font.vazirmatn_medium, FontWeight.Medium),
        Font(R.font.vazirmatn_medium, FontWeight.SemiBold),
        Font(R.font.vazirmatn_bold, FontWeight.Bold),
    )
    fun typography(): Typography {
        val t = Typography()
        fun TextStyle.v() = copy(fontFamily = font)
        return Typography(
            displayLarge = t.displayLarge.v(), displayMedium = t.displayMedium.v(), displaySmall = t.displaySmall.v(),
            headlineLarge = t.headlineLarge.v(), headlineMedium = t.headlineMedium.v(), headlineSmall = t.headlineSmall.v(),
            titleLarge = t.titleLarge.v(), titleMedium = t.titleMedium.v(), titleSmall = t.titleSmall.v(),
            bodyLarge = t.bodyLarge.v(), bodyMedium = t.bodyMedium.v(), bodySmall = t.bodySmall.v(),
            labelLarge = t.labelLarge.v(), labelMedium = t.labelMedium.v(), labelSmall = t.labelSmall.v(),
        )
    }

    @Composable
    fun dark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

    /** 1.30: dark mode in pure black (the OLED option) */
    @Composable
    fun black(): Boolean = dark() && Prefs.black.collectAsState().value

    /** the top bar colour: the accent in light mode, the usual dark blue-grey in dark mode (near-black in the OLED mode) */
    @Composable
    fun head(): Color = if (black()) headBlack else if (dark()) headDark else accent(Prefs.accent.collectAsState().value).light
    val headBlack = Color(0xFF0A0A0A)

    /** 1.30: the chat background presets (name, light colours, light doodle ink, dark colours, dark doodle ink) */
    class Wall(val name: String, val light: List<Color>, val lightInk: Color, val dark: List<Color>, val darkInk: Color)
    val walls = listOf(
        Wall("سپن", listOf(Color(0xFFD6E5C6), Color(0xFFBCD7CB), Color(0xFFC3D6E3)), Color(0xFF3D6B4F).copy(alpha = 0.16f),
            listOf(Color(0xFF0E1621), Color(0xFF10202A), Color(0xFF0F1D1B)), Color.White.copy(alpha = 0.06f)),
        Wall("آسمان", listOf(Color(0xFFCFE3F7), Color(0xFFE6F0FB), Color(0xFFD3E0F5)), Color(0xFF2A5C99).copy(alpha = 0.14f),
            listOf(Color(0xFF0F1B2D), Color(0xFF13233A), Color(0xFF0E1A2B)), Color(0xFF8FB8FF).copy(alpha = 0.07f)),
        Wall("هلو", listOf(Color(0xFFF9D9C8), Color(0xFFF6E6D8), Color(0xFFF3CFCF)), Color(0xFF8A4B3A).copy(alpha = 0.14f),
            listOf(Color(0xFF22161A), Color(0xFF2A1B1F), Color(0xFF1E1418)), Color(0xFFFFB8A0).copy(alpha = 0.07f)),
        Wall("نعنا", listOf(Color(0xFFCFEBDD), Color(0xFFE3F3EA), Color(0xFFC9E6E0)), Color(0xFF2F6B55).copy(alpha = 0.15f),
            listOf(Color(0xFF0E1E1A), Color(0xFF11261F), Color(0xFF0D1B19)), Color(0xFF8FF0C8).copy(alpha = 0.06f)),
        Wall("یاسی", listOf(Color(0xFFE2D9F3), Color(0xFFEEE8F8), Color(0xFFD8D3F0)), Color(0xFF5B4691).copy(alpha = 0.14f),
            listOf(Color(0xFF18142A), Color(0xFF1E1834), Color(0xFF151226)), Color(0xFFC8B8FF).copy(alpha = 0.07f)),
        Wall("شنی", listOf(Color(0xFFEFE6D2), Color(0xFFF6F0E3), Color(0xFFE8DDC6)), Color(0xFF7A6540).copy(alpha = 0.14f),
            listOf(Color(0xFF1C1A14), Color(0xFF232018), Color(0xFF191711)), Color(0xFFFFE6A8).copy(alpha = 0.06f)),
    )

    /** the user's own wallpaper photo (copied into the app, scaled down to the screen) */
    fun wallPhotoFile(ctx: android.content.Context) = java.io.File(ctx.filesDir, "wallpaper.jpg")

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun barColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = head(), scrolledContainerColor = head(),
        titleContentColor = Color.White, navigationIconContentColor = Color.White, actionIconContentColor = Color.White
    )

    /** the bar's second line (status / "online") */
    val barSub = Color.White.copy(alpha = 0.72f)

    private class P(val icon: Int, val x: Float, val y: Float, val rot: Float, val scale: Float)

    private val icons = listOf(
        "M4 5h16a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H10l-5 4v-4H4a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z",
        "M12 20s-7-4.5-7-10a4 4 0 0 1 7-2.5A4 4 0 0 1 19 10c0 5.5-7 10-7 10z",
        "M12 3l2.6 5.6 6 .7-4.5 4.1 1.2 6L12 16.4l-5.3 3 1.2-6-4.5-4.1 6-.7z",
        "M3 6h18v12H3z M3 6l9 7 9-7",
        "M6 3l3 4-2 2a12 12 0 0 0 8 8l2-2 4 3-2 3C10 21 3 14 3 5z",
        "M9 18V5l11-2v13 M9 18a3 3 0 1 1-6 0a3 3 0 0 1 6 0z M20 16a3 3 0 1 1-6 0a3 3 0 0 1 6 0z",
        "M7 18h10a4 4 0 0 0 0-8 6 6 0 0 0-11.5 1.5A3.3 3.3 0 0 0 7 18z",
        "M5 19C5 9 11 4 20 4c0 9-5 15-15 15z M5 19l8-8",
        "M3 8h4l2-3h6l2 3h4v11H3z M12 16a3 3 0 1 0 0-6a3 3 0 0 0 0 6z",
        "M3 11l18-8-6 18-3-7z M12 14l9-11",
        "M12 21a9 9 0 1 0 0-18a9 9 0 0 0 0 18z M8 14c1 1.3 2.3 2 4 2s3-.7 4-2 M9 9.5v.5 M15 9.5v.5",
        "M6 11h12v9H6z M8 11V8a4 4 0 0 1 8 0v3",
        "M12 4v4 M12 16v4 M4 12h4 M16 12h4",
        "M12 21a9 9 0 1 0 0-18a9 9 0 0 0 0 18z M12 7v5l3 2",
        "M4 20l4-1L19 8l-3-3L5 16z M14 7l3 3",
        "M12 2v3 M12 19v3 M2 12h3 M19 12h3 M12 16a4 4 0 1 0 0-8a4 4 0 0 0 0 8z",
    )
    /** (icon, x, y, rotation, scale) inside a 240-unit tile */
    private val placements = listOf(
        P(0, 33.2f, 35.1f, 8f, 1.09f),
        P(7, 84.6f, 27.2f, 8f, 1.14f),
        P(14, 143.7f, 25.7f, -8f, 1.17f),
        P(5, 218.4f, 36.0f, 25f, 1.15f),
        P(12, 41.6f, 91.2f, -15f, 1.31f),
        P(3, 112.6f, 83.1f, 0f, 1.17f),
        P(10, 169.2f, 95.5f, 0f, 1.06f),
        P(1, 226.4f, 88.6f, 25f, 1.17f),
        P(8, 32.8f, 146.4f, 8f, 1.3f),
        P(15, 95.3f, 158.2f, -15f, 1.28f),
        P(6, 151.4f, 142.9f, -15f, 1.17f),
        P(13, 203.5f, 152.3f, -25f, 1.21f),
        P(4, 44.2f, 218.2f, 0f, 1.23f),
        P(11, 105.4f, 215.8f, 0f, 1.16f),
        P(2, 172.1f, 216.6f, -25f, 1.12f),
        P(9, 216.5f, 207.8f, -25f, 1.25f),
    )

    private val paths: List<Path> by lazy { icons.map { PathParser().parsePathString(it).toPath() } }

    private const val TILE = 240f

    /** the chat background: a preset with doodles, the user's own photo, or a plain colour (Settings › ظاهر) */
    @Composable
    fun chatBackground(): Modifier {
        val style by Prefs.wallStyle.collectAsState()
        val dark = dark()
        val black = black()
        if (style == Prefs.WALL_PLAIN) return Modifier.drawBehind { drawRect(if (black) Color.Black else if (dark) Color(0xFF0E1621) else Color(0xFFE6EBEE)) }
        if (style == Prefs.WALL_PHOTO) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val ver by Prefs.wallPhotoVer.collectAsState()
            val photo by androidx.compose.runtime.produceState<ImageBitmap?>(null, ver) {
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadWallPhoto(ctx) }
            }
            val p = photo
            if (p != null) return Modifier.drawWithCache {
                // centre-crop the photo to the screen; a dark veil in dark mode keeps the bubbles readable
                val k = maxOf(size.width / p.width, size.height / p.height)
                val w = (p.width * k).toInt(); val h = (p.height * k).toInt()
                val ox = ((size.width - w) / 2).toInt(); val oy = ((size.height - h) / 2).toInt()
                onDrawBehind {
                    drawImage(p, dstOffset = androidx.compose.ui.unit.IntOffset(ox, oy), dstSize = androidx.compose.ui.unit.IntSize(w, h))
                    if (dark) drawRect(Color.Black.copy(alpha = if (black) 0.5f else 0.35f))
                }
            }
        }
        val wall = walls[if (style in walls.indices) style else 0]
        val stroke = if (dark) wall.darkInk else wall.lightInk
        val brush = Brush.linearGradient(if (black) wall.dark.map { Color(it.red * 0.45f, it.green * 0.45f, it.blue * 0.45f) } else if (dark) wall.dark else wall.light,
            start = Offset.Zero, end = Offset.Infinite)
        // drawn once into a bitmap per size (keyboard open / closed), so scrolling the chat costs nothing
        return Modifier.drawWithCache {
            val w = size.width.toInt().coerceAtLeast(1)
            val h = size.height.toInt().coerceAtLeast(1)
            val bmp = ImageBitmap(w, h)
            CanvasDrawScope().draw(this, layoutDirection, Canvas(bmp), Size(w.toFloat(), h.toFloat())) {
                drawRect(brush)
                val k = density // one tile unit = 1 dp
                val tile = TILE * k
                val style2 = Stroke(width = 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                var ty = 0f
                while (ty < this.size.height) {
                    var tx = -tile
                    while (tx < this.size.width + tile) {
                        for (p in placements) {
                            val cx = tx + p.x * k
                            val cy = ty + p.y * k
                            if (cx < -30 * k || cx > this.size.width + 30 * k) continue
                            translate(cx, cy) {
                                rotate(p.rot, pivot = Offset.Zero) {
                                    scale(p.scale * k, pivot = Offset.Zero) {
                                        translate(-12f, -12f) { drawPath(paths[p.icon], stroke, style = style2) }
                                    }
                                }
                            }
                        }
                        tx += tile
                    }
                    ty += tile
                }
            }
            onDrawBehind { drawImage(bmp) }
        }
    }

    /** reads the saved wallpaper photo, scaled down so it is never much bigger than the screen */
    fun loadWallPhoto(ctx: android.content.Context): ImageBitmap? = try {
        val f = wallPhotoFile(ctx)
        if (!f.exists()) null else {
            val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(f.path, o)
            val dm = ctx.resources.displayMetrics
            var sample = 1
            while (o.outWidth / (sample * 2) >= dm.widthPixels && o.outHeight / (sample * 2) >= dm.heightPixels) sample *= 2
            android.graphics.BitmapFactory.decodeFile(f.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
        }
    } catch (e: Throwable) { null }

    /** copies a picked photo into the app as the wallpaper (re-encoded, at most 2048 px on the long side) */
    fun saveWallPhoto(ctx: android.content.Context, uri: android.net.Uri): Boolean = try {
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, o) }
        var sample = 1
        while (maxOf(o.outWidth, o.outHeight) / (sample * 2) >= 2048) sample *= 2
        val b = ctx.contentResolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
        }
        if (b == null) false else {
            wallPhotoFile(ctx).outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, it) }
            true
        }
    } catch (e: Throwable) { false }
}

/**
 * 1.9: a chat bubble with a Telegram-like tail on the last bubble of a run. The tail side always keeps
 * [t] of room, so bubbles with and without a tail line up.
 */
class BubbleShape(private val mine: Boolean, private val tail: Boolean, private val r: Dp = 18.dp, private val t: Dp = 6.dp) : Shape {
    @Suppress("DEPRECATION")
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val rp = with(density) { r.toPx() }
        val tp = with(density) { t.toPx() }
        val left = if (mine) 0f else tp
        val right = if (mine) size.width - tp else size.width
        val small = if (tail) 0f else with(density) { 6.dp.toPx() } // 1.28: softer (r 18, 6 inside a run)
        val body = Path().apply {
            addRoundRect(RoundRect(left, 0f, right, size.height,
                topLeftCornerRadius = CornerRadius(rp), topRightCornerRadius = CornerRadius(rp),
                bottomRightCornerRadius = CornerRadius(if (mine) small else rp), bottomLeftCornerRadius = CornerRadius(if (mine) rp else small)))
        }
        if (!tail) return Outline.Generic(body)
        val th = minOf(with(density) { 12.dp.toPx() }, size.height)
        val h = size.height
        val tailPath = Path().apply {
            if (mine) { moveTo(right - 1f, h - th); quadraticBezierTo(right + 1f, h - 2f, size.width, h); lineTo(right - 1f, h) }
            else { moveTo(left + 1f, h - th); quadraticBezierTo(left - 1f, h - 2f, 0f, h); lineTo(left + 1f, h) }
            close()
        }
        val out = Path()
        out.op(body, tailPath, PathOperation.Union)
        return Outline.Generic(out)
    }
}
