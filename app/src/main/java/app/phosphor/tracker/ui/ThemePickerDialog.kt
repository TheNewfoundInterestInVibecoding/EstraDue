package app.phosphor.tracker.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.phosphor.tracker.data.PhosphorThemeMode

/**
 * Interactive 8-Theme Selector Sheet with real miniature background artwork previews!
 * Selecting any theme immediately triggers the crossfade + radial phosphor reveal animation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerSheet(
    current: PhosphorThemeMode,
    particlesEnabled: Boolean,
    ambientBgEnabled: Boolean,
    blurLevel: Int,
    onSelect: (PhosphorThemeMode) -> Unit,
    onToggleParticles: (Boolean) -> Unit,
    onToggleAmbientBg: (Boolean) -> Unit,
    onSelectBlurLevel: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalPhosphorPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.bgPanel.copy(alpha = 0.98f),
        contentColor = p.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("THEMES & MOTION", color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.2.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SquareToggleChip("SCENE", ambientBgEnabled, { onToggleAmbientBg(!ambientBgEnabled) })
                    SquareToggleChip("ANIMATE", particlesEnabled, { onToggleParticles(!particlesEnabled) })
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("BACKGROUND BLUR", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, letterSpacing = 1.sp)
                SegmentedBar(
                    options = listOf("SHARP", "SOFT", "DREAMY"),
                    selectedIndex = blurLevel.coerceIn(0, 2),
                    onSelect = onSelectBlurLevel
                )
            }

            // 2-column grid of crisp live wallpaper preview cards
            val rows = PhosphorThemeMode.entries.chunked(2)
            rows.forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { mode ->
                        val pal = paletteFor(mode)
                        val active = mode == current
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(3.dp))
                                .border(if (active) 2.dp else 1.dp, if (active) pal.accent else p.border, RoundedCornerShape(3.dp))
                                .clickable { onSelect(mode) }
                        ) {
                            Box(modifier = Modifier.fillMaxWidth().height(78.dp)) {
                                Image(
                                    painter = painterResource(id = pal.bgResId),
                                    contentDescription = mode.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(78.dp).blur(if (blurLevel == 2) 5.dp else if (blurLevel == 1) 2.dp else 0.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp)
                                        .size(10.dp)
                                        .background(pal.accent)
                                        .border(1.dp, pal.textPrimary)
                                )
                                if (active) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .background(pal.accent)
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Text("ACTIVE", color = pal.onAccent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 7.5.sp)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(pal.bgPanelHeader)
                                    .padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mode.label, color = pal.textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.5.sp)
                                    Text(mode.subtitle, color = pal.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}
