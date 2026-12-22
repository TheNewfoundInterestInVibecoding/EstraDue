package app.phosphor.tracker.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

enum class LivingBadge {
    CAKE,
    SNOW,
    FIREWORK,
    HEART,
    PUMPKIN,
    DUCK,
    SPARKLE,
    LEAF,
    SUN,
    MOON
}

enum class ConfettiPalette(val colors: List<Color>) {
    DEFAULT(listOf(Color(0xFF47F59E), Color(0xFFFFD670), Color(0xFF7BE8FF), Color(0xFFFF8DBB), Color(0xFFFFFFFF))),
    ANNIVERSARY(listOf(Color(0xFFFFD75E), Color(0xFFFF8DBB), Color(0xFF5CE1FF), Color(0xFFFFFFFF), Color(0xFF52F5A1))),
    TRANS_FLAG(listOf(Color(0xFF5BCEFA), Color(0xFFF5A9B8), Color(0xFFFFFFFF), Color(0xFF5BCEFA), Color(0xFFF5A9B8))),
    WINTER(listOf(Color(0xFFFFFFFF), Color(0xFFC5E5FF), Color(0xFF8CCBFF), Color(0xFFEBF6FF))),
    SPOOKY(listOf(Color(0xFFFF8C3A), Color(0xFFB388FF), Color(0xFF5EF59A), Color(0xFFFFD670))),
    SPRING(listOf(Color(0xFFFF9EC7), Color(0xFFFFE2EE), Color(0xFF9DF5BD), Color(0xFFFFFFFF)))
}

data class LivingMoment(
    val id: String,
    val tag: String,
    val message: String,
    val badge: LivingBadge,
    val palette: ConfettiPalette,
    val isMajorCelebration: Boolean = false
)

object LivingEvents {

    val VIAL_QUIPS = listOf(
        "Careful — don't shake oil vials like a maraca.",
        "Full of liquid confidence.",
        "Still clear, still local, still judging your sleep schedule.",
        "40 mg/mL of vibes (verify on your actual label).",
        "If you're reading this, unclench your jaw.",
        "Drink some water before you forget again."
    )

    val COUNTER_QUIPS = listOf(
        "Consistency looks good on you.",
        "EstraDue approves of your vibe today.",
        "100% offline. 0% snitching.",
        "Fun fact: sharks are older than trees, and you still stayed on schedule.",
        "Reminder: tiny steady steps count.",
        "Your chart called. It said stay hydrated."
    )

    fun evaluate(
        today: LocalDate,
        nowTime: LocalTime,
        totalDaysOnHrt: Long,
        loggedCount: Int,
        isDueToday: Boolean,
        isOverdue: Boolean,
        hoursSinceLastShot: Double?
    ): LivingMoment? {
        val m = today.monthValue
        val d = today.dayOfMonth

        // 1. Major HRT Day Milestones (highest priority!)
        val milestone = when (totalDaysOnHrt) {
            1095L -> LivingMoment("ms_1095", "3 YEARS", "Three full years on EstraDue. Legend status unlocked.", LivingBadge.CAKE, ConfettiPalette.ANNIVERSARY, true)
            1000L -> LivingMoment("ms_1000", "DAY 1000", "One thousand days. Four digits of dedication.", LivingBadge.FIREWORK, ConfettiPalette.ANNIVERSARY, true)
            730L -> LivingMoment("ms_730", "2 YEARS", "Happy 2 years on EstraDue! Double orbit complete.", LivingBadge.CAKE, ConfettiPalette.ANNIVERSARY, true)
            500L -> LivingMoment("ms_500", "DAY 500", "Halfway to 1000. Your calendar bows to you.", LivingBadge.SPARKLE, ConfettiPalette.ANNIVERSARY, true)
            365L -> LivingMoment("ms_365", "1 YEAR!", "Happy 1 year on EstraDue! One full orbit around the sun.", LivingBadge.CAKE, ConfettiPalette.ANNIVERSARY, true)
            200L -> LivingMoment("ms_200", "DAY 200", "Day 200 — still here, still glowing.", LivingBadge.SPARKLE, ConfettiPalette.DEFAULT, true)
            180L -> LivingMoment("ms_180", "6 MONTHS", "Half a year! Your vials are filing paperwork.", LivingBadge.CAKE, ConfettiPalette.ANNIVERSARY, true)
            100L -> LivingMoment("ms_100", "DAY 100", "Triple digits! Welcome to the Day 100 club.", LivingBadge.FIREWORK, ConfettiPalette.DEFAULT, true)
            69L -> LivingMoment("ms_69", "DAY 69", "Nice.", LivingBadge.SPARKLE, ConfettiPalette.SPRING, true)
            30L -> LivingMoment("ms_30", "1 MONTH", "One whole month on EstraDue. Certified steady vibes.", LivingBadge.CAKE, ConfettiPalette.DEFAULT, true)
            14L -> LivingMoment("ms_14", "2 WEEKS", "Two weeks down! Your calendar belongs to EstraDue now.", LivingBadge.SPARKLE, ConfettiPalette.DEFAULT, false)
            7L -> LivingMoment("ms_7", "1 WEEK", "One week in. You survived the needle drama.", LivingBadge.SPARKLE, ConfettiPalette.DEFAULT, false)
            0L -> LivingMoment("ms_0", "DAY 0", "Day 0. The plot thickens.", LivingBadge.SPARKLE, ConfettiPalette.TRANS_FLAG, true)
            else -> null
        }
        if (milestone != null) return milestone

        // 2. Special Calendar Dates & Holidays
        if (m == 3 && d == 31) {
            return LivingMoment("cal_tdov", "MAR 31", "Happy Trans Day of Visibility! Pixel fireworks just for you.", LivingBadge.FIREWORK, ConfettiPalette.TRANS_FLAG, true)
        }
        if (m == 4 && d == 1) {
            return LivingMoment("cal_af", "APR 1", "Breaking news: your estrogen was replaced with tiny ducks. (Just kidding.)", LivingBadge.DUCK, ConfettiPalette.DEFAULT, false)
        }
        if ((m == 12 && d == 31) || (m == 1 && d <= 2)) {
            return LivingMoment("cal_ny_${today.year}", "NEW YEAR", "New year, same steady trough. Cheers.", LivingBadge.FIREWORK, ConfettiPalette.ANNIVERSARY, true)
        }
        if (m == 12 && d in 23..26) {
            return LivingMoment("cal_xmas", "HOLIDAYS", "Cozy holidays! Don't lose your vial under the gift wrap.", LivingBadge.SNOW, ConfettiPalette.WINTER, false)
        }
        if (m == 12 && d in 21..22) {
            return LivingMoment("cal_solstice", "WINTER", "Longest night of the year. Warm your vial in your hands before drawing.", LivingBadge.SNOW, ConfettiPalette.WINTER, false)
        }
        if (m == 2 && d == 14) {
            return LivingMoment("cal_val", "FEB 14", "Happy Valentine's. Self-care includes never skipping shot day.", LivingBadge.HEART, ConfettiPalette.SPRING, false)
        }
        if (m == 10 && d in 28..31) {
            return LivingMoment("cal_spooky", "OCT $d", "Boo! Missing your dose is scarier than ghosts.", LivingBadge.PUMPKIN, ConfettiPalette.SPOOKY, false)
        }
        if (d == 13 && today.dayOfWeek == DayOfWeek.FRIDAY) {
            return LivingMoment("cal_fri13", "FRI 13TH", "Unlucky day? Nah. Just double-check your syringe markings.", LivingBadge.SPARKLE, ConfettiPalette.SPOOKY, false)
        }

        // 3. Shot-day & Just-logged Personality Lines
        if (hoursSinceLastShot != null && hoursSinceLastShot in 0.0..3.0) {
            return LivingMoment("shot_done_${today}", "NICE", "Done and dusted. Go grab a snack and drink some water.", LivingBadge.SPARKLE, ConfettiPalette.DEFAULT, false)
        }
        if (isOverdue) {
            return LivingMoment("shot_late_${today}", "HEY", "Your vial is glaring at you from the shelf.", LivingBadge.MOON, ConfettiPalette.DEFAULT, false)
        }
        if (isDueToday) {
            return LivingMoment("shot_due_${today}", "SHOT DAY", "Hydrate, deep breath, no rushing. You've got this.", LivingBadge.SPARKLE, ConfettiPalette.DEFAULT, false)
        }

        // 4. Logged Shot Streak Milestones
        val streak = when (loggedCount) {
            100 -> LivingMoment("stk_100", "100 SHOTS", "100 logged doses. Unstoppable.", LivingBadge.FIREWORK, ConfettiPalette.ANNIVERSARY, true)
            50 -> LivingMoment("stk_50", "50 SHOTS", "50 shots logged. You know the drill by heart.", LivingBadge.SPARKLE, ConfettiPalette.ANNIVERSARY, true)
            25 -> LivingMoment("stk_25", "25 SHOTS", "25 shots logged! Smooth operator.", LivingBadge.SPARKLE, ConfettiPalette.DEFAULT, false)
            10 -> LivingMoment("stk_10", "10 SHOTS", "10 injections logged. Basically a pro now (still not a doctor).", LivingBadge.SPARKLE, ConfettiPalette.DEFAULT, false)
            else -> null
        }
        if (streak != null) return streak

        // 5. Late-night / Early-bird check
        if (nowTime.hour in 0..4) {
            return LivingMoment("tod_night_${today}", "${nowTime.hour.let { if (it == 0) 12 else it }} AM", "Why are you checking your E2 chart this late? Go to sleep.", LivingBadge.MOON, ConfettiPalette.WINTER, false)
        }
        if (nowTime.hour in 5..7) {
            return LivingMoment("tod_early_${today}", "EARLY", "Early bird gets the steady trough.", LivingBadge.SUN, ConfettiPalette.SPRING, false)
        }

        // 6. Cozy Seasonal Fallback (always subtly alive!)
        return when (m) {
            12, 1, 2 -> LivingMoment("ssn_winter_${today.year}_$m", "WINTER", "Cozy winter mode: cold oil draws slow, so warm the vial in your palm first.", LivingBadge.SNOW, ConfettiPalette.WINTER, false)
            3, 4, 5 -> LivingMoment("ssn_spring_${today.year}_$m", "SPRING", "Spring energy! May your levels stay steadier than your allergies.", LivingBadge.LEAF, ConfettiPalette.SPRING, false)
            6, 7, 8 -> LivingMoment("ssn_summer_${today.year}_$m", "SUMMER", "Summer tip: keep vials away from heat & direct sun like fancy houseplants.", LivingBadge.SUN, ConfettiPalette.DEFAULT, false)
            else -> LivingMoment("ssn_autumn_${today.year}_$m", "AUTUMN", "Sweater weather + steady troughs. Peak comfort.", LivingBadge.LEAF, ConfettiPalette.SPOOKY, false)
        }
    }

    fun oneYearPreview(): LivingMoment = LivingMoment(
        id = "preview_1yr",
        tag = "1 YEAR!",
        message = "Happy 1 year on EstraDue! One full orbit around the sun.",
        badge = LivingBadge.CAKE,
        palette = ConfettiPalette.ANNIVERSARY,
        isMajorCelebration = true
    )
}

@Composable
fun LivingMomentBanner(
    moment: LivingMoment,
    onTap: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPhosphorPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(2.dp))
            .background(p.bgPanel)
            .border(1.dp, if (moment.isMajorCelebration) p.accent else p.borderBright.copy(alpha = 0.7f), RoundedCornerShape(2.dp))
            .clickable(onClick = onTap)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PixelMiniBadge(badge = moment.badge, accent = p.accent, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                moment.tag,
                color = if (moment.isMajorCelebration) p.accent else p.textSecondary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                letterSpacing = 1.sp
            )
            Text(
                moment.message,
                color = p.textPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
        Text(
            "×",
            color = p.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 15.sp,
            modifier = Modifier
                .clickable(onClick = onDismiss)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun PixelMiniBadge(badge: LivingBadge, accent: Color, modifier: Modifier = Modifier) {
    val grid = remember(badge) {
        when (badge) {
            LivingBadge.CAKE -> listOf(
                "...F....", "...W....", "..WWWW..", ".PPPPPP.", "WWWWWWWW", "CCCCCCCC", "WWWWWWWW", "CCCCCCCC"
            )
            LivingBadge.SNOW -> listOf(
                "...B....", ".B.B.B..", "..BBB...", "BBBBWBBB", "..BBB...", ".B.B.B..", "...B....", "........"
            )
            LivingBadge.FIREWORK -> listOf(
                ".P....B.", "...W....", "B.P.B.P.", "..WWWWW.", "P.B.W.B.", "...P....", ".B....P.", "........"
            )
            LivingBadge.HEART -> listOf(
                "........", ".PP..PP.", "PWWPPPPP", "PPPPPPPP", ".PPPPPP.", "..PPPP..", "...PP...", "........"
            )
            LivingBadge.PUMPKIN -> listOf(
                "...GG...", "..OOOO..", ".OFOOFO.", ".OOOOOO.", ".OFOOFO.", ".OOOOOO.", "..OOOO..", "........"
            )
            LivingBadge.DUCK -> listOf(
                "........", "..YYYY..", ".YYBYY..", ".YYYYYO.", "YYYYYYY.", ".YYYYY..", "..Y..Y..", "........"
            )
            LivingBadge.LEAF -> listOf(
                ".....GG.", "...GGGG.", "..GGGGG.", ".GGGGGG.", ".GGGG...", "..G.....", ".G......", "........"
            )
            LivingBadge.SUN -> listOf(
                "...Y....", ".Y.Y.Y..", "..YYY...", "YYYWWYYY", "..YYY...", ".Y.Y.Y..", "...Y....", "........"
            )
            LivingBadge.MOON -> listOf(
                "..BBB...", ".BWWB...", ".BWW....", ".BWW....", ".BWWB...", "..BBBB..", "........", "........"
            )
            LivingBadge.SPARKLE -> listOf(
                "...W....", "...W....", "..BWB...", "WWBWWBWW", "..BWB...", "...W....", "...W....", "........"
            )
        }
    }
    Canvas(modifier = modifier) {
        val cw = size.width / 8f
        val ch = size.height / 8f
        grid.forEachIndexed { r, row ->
            row.forEachIndexed { c, chPx ->
                val col = when (chPx) {
                    'W' -> Color.White
                    'B' -> Color(0xFF7BDFFF)
                    'P' -> Color(0xFFFF8DBB)
                    'C' -> accent
                    'F' -> Color(0xFFFFD86B)
                    'O' -> Color(0xFFFF8C3A)
                    'G' -> Color(0xFF5CE08C)
                    'Y' -> Color(0xFFFFDE6B)
                    else -> Color.Transparent
                }
                if (col != Color.Transparent) drawRect(col, Offset(c * cw, r * ch), Size(cw + 0.4f, ch + 0.4f))
            }
        }
    }
}

private data class ConfettiPiece(
    val x: Float, val speed: Float, val drift: Float, val phase: Float,
    val wPx: Int, val hPx: Int, val colorIdx: Int
)

/** Crisp pixel-grid-snapped confetti overlay — plays cleanly once per trigger, ZERO blurry vectors! */
@Composable
fun PixelConfettiBurst(
    trigger: Int,
    palette: ConfettiPalette,
    bannerText: String? = null,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis = 2600, easing = LinearEasing))
        }
    }
    val pieces = remember(trigger) {
        val rng = Random(trigger * 7919 + 13)
        List(78) {
            ConfettiPiece(
                x = rng.nextFloat(),
                speed = 0.65f + rng.nextFloat() * 0.95f,
                drift = (rng.nextFloat() - 0.5f) * 0.14f,
                phase = rng.nextFloat() * 6.28f,
                wPx = 1 + rng.nextInt(2),
                hPx = 1 + rng.nextInt(2),
                colorIdx = rng.nextInt(palette.colors.size)
            )
        }
    }

    if (progress.value < 0.999f) {
        val t = progress.value
        val stepT = floor(t * 36f) / 36f // crisp stepped retro feel!
        Box(modifier = modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val px = (size.width / 120f).coerceAtLeast(5f)
                val fade = if (t > 0.72f) (1f - (t - 0.72f) / 0.28f).coerceIn(0f, 1f) else 1f
                pieces.forEach { pc ->
                    val y = (-0.12f + stepT * 1.38f * pc.speed) * size.height
                    val x = (pc.x + sin(stepT * 7f + pc.phase) * 0.03f + stepT * pc.drift) * size.width
                    val sx = floor(x / px) * px
                    val sy = floor(y / px) * px
                    drawRect(
                        color = palette.colors[pc.colorIdx].copy(alpha = fade),
                        topLeft = Offset(sx, sy),
                        size = Size(px * pc.wPx, px * pc.hPx)
                    )
                }
            }
            AnimatedVisibility(
                visible = !bannerText.isNullOrBlank() && t < 0.78f,
                enter = fadeIn(tween(180)) + slideInVertically { -it / 2 },
                exit = fadeOut(tween(260)) + slideOutVertically { -it / 2 },
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 66.dp, start = 18.dp, end = 18.dp)
            ) {
                val p = LocalPhosphorPalette.current
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(p.bgDeep.copy(alpha = 0.96f))
                        .border(1.dp, p.accent, RoundedCornerShape(2.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        bannerText.orEmpty(),
                        color = p.accent,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
