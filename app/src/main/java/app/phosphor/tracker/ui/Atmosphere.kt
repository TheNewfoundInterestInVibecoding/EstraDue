package app.phosphor.tracker.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.phosphor.tracker.data.PhosphorThemeMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Full-bleed atmospheric backdrop:
 * - Pixel themes render razor-sharp 180×400 art with `FilterQuality.None` + pixel-grid-snapped
 *   12fps multi-frame sprite animations (ZERO blurry vector circles, ovals, or triangle strips!).
 * - Photo themes (Sakura, Crimson) keep lush bokeh blur + crisp pixel-art foreground sprites.
 * - Ocean alone keeps a very soft diffused lighthouse sweep beam (zero sharp polygon edges).
 */
@Composable
fun AtmosphericBackdrop(
    themeMode: PhosphorThemeMode,
    ambientBgEnabled: Boolean,
    particlesEnabled: Boolean,
    blurLevel: Int,
    reduceMotion: Boolean,
    transitionTrigger: Int,
    modifier: Modifier = Modifier
) {
    val p = LocalPhosphorPalette.current
    val isPixelTheme = themeMode != PhosphorThemeMode.SAKURA && themeMode != PhosphorThemeMode.CRIMSON

    // Distinct visual steps for SHARP, SOFT, and DREAMY on both pixel-art and photo themes.
    val targetBlur = when (blurLevel) {
        0 -> 0.dp
        2 -> if (isPixelTheme) 8.dp else 22.dp
        else -> if (isPixelTheme) 2.5.dp else 11.dp
    }
    val blurDp by animateDpAsState(targetBlur, tween(420), label = "bg_blur")

    val camInf = rememberInfiniteTransition(label = "kenburns")
    val drift by camInf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 42_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "drift"
    )
    // Subtle slow drift; keep pixel art stable on exact scale so pixels never shimmer/crawl awkwardly
    val scale = if (!reduceMotion && !isPixelTheme) 1.07f + 0.025f * sin(drift) else 1.01f
    val tx = if (!reduceMotion && !isPixelTheme) cos(drift * 0.8f) * 18f else 0f
    val ty = if (!reduceMotion && !isPixelTheme) sin(drift * 0.6f) * 12f else 0f

    Box(modifier = modifier.fillMaxSize().background(p.bgDeep)) {
        if (ambientBgEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = tx
                        translationY = ty
                    }
                    .then(if (blurDp > 0.dp) Modifier.blur(blurDp) else Modifier)
            ) {
                Crossfade(
                    targetState = themeMode,
                    animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
                    label = "bg_crossfade"
                ) { mode ->
                    val pal = paletteFor(mode)
                    val isPx = mode != PhosphorThemeMode.SAKURA && mode != PhosphorThemeMode.CRIMSON
                    val res = LocalContext.current.resources
                    val bmp = remember(pal.bgResId) {
                        ImageBitmap.imageResource(res, pal.bgResId)
                    }
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        filterQuality = if (isPx) FilterQuality.None else FilterQuality.High,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            // Light frosted atmospheric scrim so UI stays crisp without muting pixel art
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to p.bgScrim.copy(alpha = (p.bgScrim.alpha * 0.95f).coerceAtMost(0.50f)),
                                0.45f to p.bgScrim.copy(alpha = p.bgScrim.alpha * 0.30f),
                                1.0f to p.bgScrim.copy(alpha = (p.bgScrim.alpha * 0.90f).coerceAtMost(0.52f))
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = if (p.isLight) 0.04f else 0.24f))
                        )
                    )
            )
        }

        if (particlesEnabled && !reduceMotion) {
            PixelSceneAnimationLayer(mode = themeMode, color = p.particleColor, accent = p.accent)
        }

        // Theme-switch expanding pixel shockwave + stamp
        val ripple = remember { Animatable(1f) }
        LaunchedEffect(transitionTrigger) {
            if (transitionTrigger > 0) {
                ripple.snapTo(0f)
                ripple.animateTo(1f, tween(durationMillis = 720, easing = FastOutSlowInEasing))
            }
        }
        if (ripple.value < 0.999f) {
            val t = ripple.value
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maxR = hypot(size.width, size.height) * 1.1f
                val origin = Offset(size.width * 0.78f, size.height * 0.08f)
                drawRect(color = p.accent.copy(alpha = (1f - t) * 0.16f))
                drawCircle(p.accent.copy(alpha = (1f - t) * 0.80f), radius = maxR * t, center = origin, style = Stroke((1f - t) * 18f + 2f))
            }
            if (t < 0.82f) {
                val a = (1f - (t / 0.82f)).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .graphicsLayer { alpha = a; scaleX = 0.94f + t * 0.12f; scaleY = 0.94f + t * 0.12f }
                        .clip(RoundedCornerShape(2.dp))
                        .background(p.bgElevated.copy(alpha = 0.96f))
                        .border(1.dp, p.accent, RoundedCornerShape(2.dp))
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(
                        themeMode.label,
                        color = p.accent,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = 3.sp
                    )
                }
            }
        }
    }
}

private data class ParticleSeed(
    val x: Float, val y: Float, val speed: Float, val size: Int,
    val depth: Float, val phase: Float, val alpha: Float
)

// Hand-crafted pixel-art multi-frame sprite sheets!
private val SPRITE_SAKURA = listOf(
    listOf(".XX.", "XYYX", "XYYX", ".XX."),
    listOf("..X.", ".XYX", "XYY.", ".X.."),
    listOf("XXXX", "YYYY", ".XX."),
    listOf(".X..", ".YYX", ".XYX", "..X.")
)

private val SPRITE_FIREFLY = listOf(
    listOf("..A..", ".ABA.", "ABWBA", ".ABA.", "..A.."),
    listOf(".A.A.", "..B..", ".BWB.", "..B..", ".A.A."),
    listOf(".....", "..B..", ".BWB.", "..B..", ".....")
)

private val SPRITE_BIRD = listOf(
    listOf("X.......X", ".X.....X.", "..XX.XX..", "...XXX..."),
    listOf(".........", "XX.....XX", "..XX.XX..", "...XXX..."),
    listOf("...XXX...", "..XX.XX..", ".X.....X.", "X.......X"),
    listOf(".........", "..XX.XX..", "XX.XXX.XX", ".........")
)

private val SPRITE_SNOW_FLAKE = listOf(
    listOf("..X..", "..X..", "XXWXX", "..X..", "..X.."),
    listOf("X...X", ".X.X.", "..W..", ".X.X.", "X...X")
)

private val SPRITE_SMOKE = listOf(
    listOf(".AAA.", "ABABA", ".AAA."),
    listOf(".AAAA.", "ABBBBA", "ABBBBA", ".AAAA."),
    listOf("..AAA..", ".ABABA.", "A.B.B.A", ".A...A."),
    listOf(".A...A.", "...A...", ".A...A.")
)

private val SPRITE_CLOUD_WISP = listOf(
    listOf(".....XXXXXXX........", "..XXXXXXXXXXXXXX....", "XXXXXXXXXXXXXXXXXXX.", ".BBBBBBBBBBBBBBBBBB."),
    listOf("..XXXXX......XXX....", "XXXXXXXXXXXXXXXXXX..", ".BBBBBBBBBBBBBBBBB..")
)

private val SPRITE_SPLASH = listOf(
    listOf("..X.."),
    listOf(".X.X.", "X...X"),
    listOf("X...X", ".....")
)

private val SPRITE_BEACON_FLARE = listOf(
    listOf("..A..", "..B..", "ABWBA", "..B..", "..A.."),
    listOf("...B...", "..BWB..", "...B..."),
    listOf("..W..")
)

private fun DrawScope.drawPixelSprite(
    grid: List<String>,
    originX: Float,
    originY: Float,
    px: Float,
    palette: Map<Char, Color>,
    alphaScale: Float = 1f
) {
    val sx = floor(originX / px) * px
    val sy = floor(originY / px) * px
    grid.forEachIndexed { r, row ->
        row.forEachIndexed { c, ch ->
            val col = palette[ch] ?: return@forEachIndexed
            drawRect(
                color = col.copy(alpha = col.alpha * alphaScale),
                topLeft = Offset(sx + c * px, sy + r * px),
                size = Size(px + 0.4f, px + 0.4f)
            )
        }
    }
}

private fun DrawScope.drawPixelLineStepped(
    x0: Float, y0: Float, dx: Int, dy: Int, steps: Int, px: Float, color: Color
) {
    val bx = floor(x0 / px) * px
    val by = floor(y0 / px) * px
    for (i in 0 until steps) {
        val ix = (i * dx) / steps.coerceAtLeast(1)
        val iy = (i * dy) / steps.coerceAtLeast(1)
        drawRect(color, Offset(bx + ix * px, by + iy * px), Size(px + 0.3f, px + 0.3f))
    }
}

@Composable
private fun PixelSceneAnimationLayer(
    mode: PhosphorThemeMode,
    color: Color,
    accent: Color
) {
    val count = when (mode) {
        PhosphorThemeMode.MIDNIGHT -> 56
        PhosphorThemeMode.WINTER -> 48
        PhosphorThemeMode.SAKURA -> 32
        PhosphorThemeMode.DAYLIGHT -> 32
        PhosphorThemeMode.FOREST -> 24
        else -> 22
    }
    val seeds = remember(mode) {
        val rng = Random(mode.ordinal * 9973 + 41)
        List(count) {
            ParticleSeed(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                speed = 0.04f + rng.nextFloat() * 0.16f,
                size = 1 + rng.nextInt(3),
                depth = rng.nextFloat(),
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.32f + rng.nextFloat() * 0.62f
            )
        }
    }
    val inf = rememberInfiniteTransition(label = "px_living_$mode")
    val rawClock by inf.animateFloat(
        initialValue = 0f,
        targetValue = 120f,
        animationSpec = infiniteRepeatable(tween(120_000, easing = LinearEasing), RepeatMode.Restart),
        label = "clock"
    )
    // Crisp 12fps stepped pixel-art cadence (never mushy vector interpolation!)
    val clock = floor(rawClock * 12f) / 12f

    // ONLY Ocean gets a soft diffused lighthouse light beam (zero sharp polygon edges!)
    if (mode == PhosphorThemeMode.OCEAN) {
        Canvas(modifier = Modifier.fillMaxSize().blur(42.dp)) {
            val w = size.width
            val h = size.height
            val beamAngle = -10f + sin(rawClock * 0.65f) * 16f
            val origin = Offset(w * 0.81f, h * 0.365f)
            rotate(degrees = beamAngle, pivot = origin) {
                val beam = Path().apply {
                    moveTo(origin.x, origin.y - 12f)
                    lineTo(origin.x - w * 1.15f, origin.y - h * 0.14f)
                    lineTo(origin.x - w * 1.15f, origin.y + h * 0.08f)
                    lineTo(origin.x, origin.y + 12f)
                    close()
                }
                drawPath(
                    beam,
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0x002ED8FF), Color(0x366CE4FF), Color(0x66A8F4FF)),
                        startX = origin.x - w * 1.05f,
                        endX = origin.x
                    )
                )
            }
            val lampPulse = 0.60f + 0.40f * sin(rawClock * 2.5f)
            drawCircle(Color(0xFF9EEBFF).copy(alpha = 0.48f * lampPulse), radius = 58f, center = origin)
        }
    }

    // 100% authentic pixel-grid-snapped multi-frame sprite animations!
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        // Exact pixel block matching our 180×400 background art!
        val px = (w / 180f).coerceAtLeast(3f)

        when (mode) {
            PhosphorThemeMode.FOREST -> {
                // Shimmering portal mist pixels rising inside the ancient archway
                val archX0 = w * 0.395f
                val archX1 = w * 0.605f
                val archY0 = h * 0.665f
                val archY1 = h * 0.812f
                for (i in 0..11) {
                    val u = ((clock * 0.28f + i * 0.083f) % 1f)
                    val mx = archX0 + ((i * 37) % 100) / 100f * (archX1 - archX0)
                    val my = archY1 - u * (archY1 - archY0)
                    val sx = floor(mx / px) * px
                    val sy = floor(my / px) * px
                    drawRect(
                        Color(0xFFB2FFD5).copy(alpha = (1f - u) * 0.55f),
                        Offset(sx, sy),
                        Size(px, px)
                    )
                }
                // Animated 3-frame pixel fireflies drifting organically around the trees & portal
                seeds.forEachIndexed { i, s ->
                    val fy = ((s.y - clock * s.speed * 0.14f + sin(clock * 1.1f + s.phase) * 0.03f) % 1f + 1f) % 1f * h
                    val fx = ((s.x + cos(clock * 0.85f + s.phase) * 0.04f) % 1f + 1f) % 1f * w
                    val frame = ((clock * 3.5f + i).toInt()) % SPRITE_FIREFLY.size
                    val blink = (sin(clock * 2.2f + s.phase) * 0.5f + 0.5f)
                    if (blink > 0.22f) {
                        val pal = mapOf(
                            'A' to accent.copy(alpha = 0.26f),
                            'B' to accent.copy(alpha = 0.78f),
                            'W' to Color(0xFFEFFFF6)
                        )
                        drawPixelSprite(SPRITE_FIREFLY[frame], fx, fy, px, pal, alphaScale = s.alpha * blink)
                    }
                }
                // Occasional falling canopy pixel spore
                for (i in 0..9) {
                    val py = ((clock * (0.04f + (i % 3) * 0.015f) + i * 0.11f) % 1f) * h
                    val sx = floor(((i * 0.105f + sin(clock + i) * 0.015f) * w) / px) * px
                    val sy = floor(py / px) * px
                    drawRect(color.copy(alpha = 0.35f), Offset(sx, sy), Size(px, px))
                }
            }

            PhosphorThemeMode.OCEAN -> {
                // Shimmering stepped pixel moon reflection glints dancing on the water waves
                for (i in 0..13) {
                    val rowY = h * (0.675f + i * 0.023f)
                    val spread = w * (0.045f + i * 0.010f)
                    val gx = w * 0.255f + sin(clock * 1.9f + i * 1.4f) * spread * 0.65f
                    val gw = px * (2 + (i % 4) + ((clock * 2f + i).toInt() % 2))
                    val sx = floor(gx / px) * px
                    val sy = floor(rowY / px) * px
                    drawRect(Color(0xFFC2F5FF).copy(alpha = 0.35f + 0.35f * sin(clock * 3f + i)), Offset(sx, sy), Size(gw, px))
                }
                // Flapping pixel seabird crossing moonlit sky
                for (i in 0..1) {
                    val bx = ((clock * (0.032f + i * 0.011f) + i * 0.48f) % 1.24f - 0.12f) * w
                    val by = h * (0.29f + i * 0.06f) + sin(clock * 1.8f + i * 2f) * px * 2f
                    val frame = ((clock * 5f + i * 2).toInt()) % SPRITE_BIRD.size
                    drawPixelSprite(
                        SPRITE_BIRD[frame], bx, by, px,
                        mapOf('X' to Color(0xFF0A1D2B))
                    )
                }
                // Animated pixel sea-spray pops along lower-right rocky shore
                val sprays = listOf(0.74f to 0.92f, 0.84f to 0.87f, 0.92f to 0.83f)
                sprays.forEachIndexed { idx, (sxF, syF) ->
                    val frame = ((clock * 3.5f + idx * 1.7f).toInt()) % 5
                    if (frame < SPRITE_SPLASH.size) {
                        drawPixelSprite(SPRITE_SPLASH[frame], w * sxF, h * syF, px, mapOf('X' to Color(0xFFA8EDFF)), 0.72f)
                    }
                }
                // Subtle twinkling sky stars
                for (i in 0..10) {
                    val sx = (((i * 61 + 17) % 97) / 97f) * w
                    val sy = (((i * 37 + 9) % 83) / 83f) * h * 0.42f
                    val on = ((clock * 2.1f + i * 1.3f).toInt() % 3) != 0
                    if (on) drawRect(Color(0xFFE1F7FF).copy(alpha = 0.65f), Offset(floor(sx / px) * px, floor(sy / px) * px), Size(px, px))
                }
            }

            PhosphorThemeMode.SUNSET -> {
                // Multi-frame flapping pixel bird flock silhouetted over twilight sky
                for (i in 0..4) {
                    val bx = ((clock * (0.038f + i * 0.008f) + i * 0.19f) % 1.25f - 0.12f) * w
                    val by = h * (0.28f + (i % 3) * 0.048f) + sin(clock * 1.6f + i) * px * 1.8f
                    val frame = ((clock * 5.2f + i * 1.7f).toInt()) % SPRITE_BIRD.size
                    drawPixelSprite(
                        SPRITE_BIRD[frame], bx, by, px,
                        mapOf('X' to Color(0xCC241122))
                    )
                }
                // Stepped blinking red radio mast beacon
                val bPhase = ((clock * 1.6f).toInt()) % SPRITE_BEACON_FLARE.size
                drawPixelSprite(
                    SPRITE_BEACON_FLARE[bPhase],
                    w * 0.36f - px * 2f, h * 0.69f - px * 2f, px,
                    mapOf('A' to Color(0x66FF5E5E), 'B' to Color(0xFFFF7A6B), 'W' to Color(0xFFFFE6DC))
                )
                // Warm golden pixel dusk motes drifting lazily
                seeds.forEach { s ->
                    val py = ((s.y - clock * s.speed * 0.18f + sin(clock * 0.9f + s.phase) * 0.025f) % 1f + 1f) % 1f * h
                    val pxX = ((s.x + clock * s.speed * 0.12f) % 1f + 1f) % 1f * w
                    val sq = px * (if (s.size == 3) 1.5f else 1f)
                    drawRect(color.copy(alpha = s.alpha * 0.58f), Offset(floor(pxX / px) * px, floor(py / px) * px), Size(sq, sq))
                }
            }

            PhosphorThemeMode.WINTER -> {
                // Curling 4-frame pixel chimney smoke puffs drifting up from log cabin chimney!
                for (i in 0..4) {
                    val u = ((clock * 0.24f + i * 0.2f) % 1f)
                    val sx = w * 0.54f + u * w * 0.08f + sin(clock * 1.5f + i) * px * 2f
                    val sy = h * 0.725f - u * h * 0.15f
                    val frame = (u * SPRITE_SMOKE.size).toInt().coerceIn(0, SPRITE_SMOKE.lastIndex)
                    val sPal = mapOf(
                        'A' to Color(0xFFB4C8E0).copy(alpha = (1f - u) * 0.45f),
                        'B' to Color(0xFFE3EEF9).copy(alpha = (1f - u) * 0.65f)
                    )
                    drawPixelSprite(SPRITE_SMOKE[frame], sx, sy, px, sPal)
                }
                // Warm flickering hearth pixel inside cabin windows
                val hearthOn = ((clock * 4f).toInt() % 3) != 0
                if (hearthOn) {
                    drawRect(Color(0xFFFFD678).copy(alpha = 0.24f), Offset(floor(w * 0.45f / px) * px, floor(h * 0.798f / px) * px), Size(px * 4f, px * 3f))
                }
                // Twinkling pixel stars
                for (i in 0..14) {
                    val sx = (((i * 73 + 11) % 97) / 97f) * w
                    val sy = (((i * 41 + 5) % 83) / 83f) * h * 0.44f
                    val tw = ((clock * 2.5f + i).toInt() % 4)
                    val stColor = Color(0xFFF0F6FF).copy(alpha = if (tw == 0) 0.95f else 0.42f)
                    val ox = floor(sx / px) * px; val oy = floor(sy / px) * px
                    drawRect(stColor, Offset(ox, oy), Size(px, px))
                    if (tw == 0 && i % 3 == 0) {
                        drawRect(Color(0x88BFD6F5), Offset(ox - px, oy), Size(px, px))
                        drawRect(Color(0x88BFD6F5), Offset(ox + px, oy), Size(px, px))
                        drawRect(Color(0x88BFD6F5), Offset(ox, oy - px), Size(px, px))
                        drawRect(Color(0x88BFD6F5), Offset(ox, oy + px), Size(px, px))
                    }
                }
                // Authentic pixel snowflakes (1×1 dust, 2×2 soft flake, 5×5 cross-crystal sprites!)
                seeds.forEachIndexed { idx, s ->
                    val spd = s.speed * (0.45f + s.depth * 0.7f)
                    val py = ((s.y + clock * spd) % 1.06f - 0.03f) * h
                    val pxX = ((s.x + sin(clock * (0.9f + s.depth * 0.6f) + s.phase) * 0.02f) % 1.04f + 1.04f) % 1.04f * w
                    if (s.size == 3 && idx % 3 == 0) {
                        val f = ((clock * 2f + idx).toInt()) % SPRITE_SNOW_FLAKE.size
                        drawPixelSprite(
                            SPRITE_SNOW_FLAKE[f], pxX, py, px * 0.85f,
                            mapOf('X' to Color(0xFFC5DAF5), 'W' to Color.White),
                            alphaScale = s.alpha * 0.78f
                        )
                    } else {
                        val sq = if (s.size >= 2) px else px * 0.85f
                        drawRect(color.copy(alpha = s.alpha * 0.78f), Offset(floor(pxX / px) * px, floor(py / px) * px), Size(sq, sq))
                    }
                }
            }

            PhosphorThemeMode.MIDNIGHT -> {
                // Rare atmospheric lightning flash illuminating upper sky (2 discrete frames)
                val lp = ((clock * 0.35f) % 1f)
                if (lp > 0.975f && lp < 0.992f) drawRect(Color(0x1EE0EBFF))
                // Stepped blinking red radio mast beacons (NO smooth vector circle!)
                listOf(0.095f to 0.502f, 0.467f to 0.558f, 0.878f to 0.483f).forEachIndexed { i, (bx, by) ->
                    val frame = ((clock * 1.8f + i).toInt()) % 5
                    if (frame < SPRITE_BEACON_FLARE.size) {
                        drawPixelSprite(
                            SPRITE_BEACON_FLARE[frame],
                            w * bx - px * 2f, h * by - px * 2f, px,
                            mapOf('A' to Color(0x55FF4B5C), 'B' to Color(0xFFFF4B5C), 'W' to Color(0xFFFFD8DC))
                        )
                    }
                }
                // Crisp stepped pixel rain streaks + tiny rooftop splash crowns!
                seeds.forEachIndexed { idx, s ->
                    val spd = s.speed * (2.6f + s.depth * 2.2f)
                    val py = ((s.y + clock * spd) % 1.12f - 0.06f) * h
                    val pxX = ((s.x - clock * spd * 0.22f) % 1.12f + 1.12f) % 1.12f * w
                    val steps = 4 + s.size * 2
                    drawPixelLineStepped(pxX, py, -1, steps, steps, px * 0.8f, color.copy(alpha = s.alpha * (0.28f + s.depth * 0.32f)))
                    if (py > h * 0.93f && idx % 4 == 0) {
                        val spf = ((clock * 8f + idx).toInt()) % SPRITE_SPLASH.size
                        drawPixelSprite(SPRITE_SPLASH[spf], pxX, h * 0.96f, px * 0.8f, mapOf('X' to Color(0x99CBD6E8)))
                    }
                }
            }

            PhosphorThemeMode.DAYLIGHT -> {
                // Gently drifting sculpted pixel cloud wisps (NO plain rectangles!)
                for (i in 0..2) {
                    val cy = h * (0.14f + i * 0.16f)
                    val cx = ((clock * (0.015f + i * 0.005f) + i * 0.36f) % 1.35f - 0.20f) * w
                    val spr = SPRITE_CLOUD_WISP[i % SPRITE_CLOUD_WISP.size]
                    drawPixelSprite(
                        spr, cx, cy, px * 1.4f,
                        mapOf('X' to Color(0x70FFFFFF), 'B' to Color(0x55B8C2CF))
                    )
                }
                // Delicate pixel drizzle flecks
                seeds.forEach { s ->
                    val py = ((s.y + clock * s.speed * 1.4f) % 1.08f - 0.04f) * h
                    drawPixelLineStepped(s.x * w, py, -1, 3, 3, px * 0.8f, color.copy(alpha = s.alpha * 0.28f))
                }
            }

            PhosphorThemeMode.SAKURA -> {
                // Hand-crafted 4-frame tumbling pixel sakura blossom petals over the bokeh photo!
                seeds.forEachIndexed { idx, s ->
                    val spd = s.speed * (0.45f + s.depth * 0.55f)
                    val py = ((s.y + clock * spd) % 1.08f - 0.04f) * h
                    val pxX = ((s.x + sin(clock * 1.4f + s.phase) * 0.035f + clock * 0.025f) % 1.08f - 0.04f) * w
                    val frame = ((clock * (3.2f + s.depth * 2f) + idx).toInt()) % SPRITE_SAKURA.size
                    val sPx = px * (0.85f + s.depth * 0.55f)
                    drawPixelSprite(
                        SPRITE_SAKURA[frame], pxX, py, sPx,
                        mapOf('X' to Color(0xFFFF8DBB), 'Y' to Color(0xFFFFE2EE)),
                        alphaScale = s.alpha * 0.85f
                    )
                }
            }

            PhosphorThemeMode.CRIMSON -> {
                // Crisp rising pixel ember/ash sparks (ZERO blurry circle halos!)
                seeds.forEachIndexed { idx, s ->
                    val spd = s.speed * (0.55f + s.depth * 0.65f)
                    val py = ((s.y - clock * spd) % 1.08f + 1.08f) % 1.08f * h
                    val pxX = ((s.x + sin(clock * 2.1f + s.phase) * 0.038f) % 1f + 1f) % 1f * w
                    val sx = floor(pxX / px) * px
                    val sy = floor(py / px) * px
                    val flk = if (((clock * 6f + idx).toInt() % 3) == 0) 0.95f else 0.58f
                    drawRect(color.copy(alpha = s.alpha * flk), Offset(sx, sy), Size(px, px))
                    if (s.size >= 2) {
                        drawRect(accent.copy(alpha = s.alpha * flk * 0.55f), Offset(sx, sy + px), Size(px, px))
                    }
                    if (s.size == 3 && flk > 0.8f) {
                        drawRect(Color(0xFFFFECEA).copy(alpha = 0.72f), Offset(sx, sy), Size(px * 0.7f, px * 0.7f))
                    }
                }
            }
        }
    }
}

@Composable
fun FlipCounterDigits(value: String, modifier: Modifier = Modifier) {
    val p = LocalPhosphorPalette.current
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        value.forEach { ch ->
            if (ch == ':' || ch == ' ') {
                Text(ch.toString(), color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            } else {
                Box(
                    modifier = Modifier
                        .size(width = 34.dp, height = 46.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(p.bgInput)
                        .border(1.dp, p.borderBright.copy(alpha = 0.85f), RoundedCornerShape(3.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawLine(p.border.copy(alpha = 0.72f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 1f)
                    }
                    AnimatedContent(
                        targetState = ch,
                        transitionSpec = {
                            (slideInVertically { -it / 2 } + fadeIn(tween(260))) togetherWith
                                (slideOutVertically { it / 2 } + fadeOut(tween(180)))
                        },
                        label = "flip_digit"
                    ) { digit ->
                        Text(digit.toString(), color = p.textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    }
                }
            }
        }
    }
}

/** Hand-crafted 16×16 pixel vial sprite with glass specular edge, aluminum crimp & rising pixel bubble! */
@Composable
fun PixelVialEmblem(modifier: Modifier = Modifier, size: Dp = 42.dp) {
    val p = LocalPhosphorPalette.current
    val inf = rememberInfiniteTransition(label = "vial_px")
    val raw by inf.animateFloat(0f, 12f, infiniteRepeatable(tween(4800, easing = LinearEasing), RepeatMode.Restart), label = "v_t")
    val tick = raw.toInt()
    val bobY = when (tick % 4) { 1 -> -2f; 2 -> -3f; 3 -> -1f; else -> 0f }
    val grid = remember {
        listOf(
            ".....OOOOOO.....",
            ".....OCCCCO.....",
            "....OSSSSSSO....",
            "....OOOOOOOO....",
            ".....OGGGGO.....",
            "....OG....GO....",
            "...OG.G..G.GO...",
            "..OG..G..G..GO..",
            "..OGLLLLLLLLGO..",
            "..OGWDDDDDDDGO..",
            "..OGWDDDDDDDGO..",
            "..OGWDDDDDDDGO..",
            "..OGWDDDDDDDGO..",
            "..OGDDDDDDDDGO..",
            "...OGGGGGGGGO...",
            "....OOOOOOOO...."
        )
    }
    Canvas(modifier = modifier.size(size).graphicsLayer { translationY = bobY }) {
        val cw = this.size.width / grid[0].length
        val ch = this.size.height / grid.size
        val bubbleRow = 13 - (tick % 5)
        grid.forEachIndexed { r, row ->
            row.forEachIndexed { c, px ->
                val col = when {
                    r == bubbleRow && c == 10 && px == 'D' -> Color.White.copy(alpha = 0.85f)
                    px == 'O' -> p.textPrimary.copy(alpha = 0.88f)
                    px == 'C' -> p.textSecondary
                    px == 'S' -> p.textMuted
                    px == 'G' -> p.textPrimary.copy(alpha = 0.35f)
                    px == 'L' -> Color.White.copy(alpha = 0.72f)
                    px == 'D' -> p.accent.copy(alpha = 0.82f)
                    px == 'W' -> Color.White.copy(alpha = 0.50f)
                    else -> Color.Transparent
                }
                if (col != Color.Transparent) drawRect(col, Offset(c * cw, r * ch), Size(cw + 0.5f, ch + 0.5f))
            }
        }
    }
}

@Composable
fun PulseDot(color: Color, modifier: Modifier = Modifier, dotSize: Dp = 6.dp) {
    val inf = rememberInfiniteTransition(label = "pulse_dot")
    val ring by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "ring")
    Box(modifier = modifier.size(dotSize * 2.8f), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseR = dotSize.toPx() / 2f
            drawCircle(color.copy(alpha = (1f - ring) * 0.55f), radius = baseR * (1f + ring * 1.9f))
            drawCircle(color, radius = baseR)
        }
    }
}
