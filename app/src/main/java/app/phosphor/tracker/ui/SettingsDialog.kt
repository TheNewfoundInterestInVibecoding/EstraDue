package app.phosphor.tracker.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.phosphor.tracker.data.DiscreetIconAlias
import app.phosphor.tracker.data.PhosphorThemeMode
import app.phosphor.tracker.pk.ScheduleAnchorMode
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun SettingsDialog(
    state: PhosphorUiState,
    vm: PhosphorViewModel,
    onDismiss: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onSelectTheme: (PhosphorThemeMode) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onPreviewCelebration: () -> Unit
) {
    val p = LocalPhosphorPalette.current
    val prefs = state.prefs
    val ctx = LocalContext.current

    var backupPass by remember { mutableStateOf("") }
    var importOpen by remember { mutableStateOf(false) }
    var importPayload by remember { mutableStateOf("") }
    var wipeConfirm by remember { mutableStateOf(false) }
    var uninstallConfirm by remember { mutableStateOf(false) }

    // Real Android file pickers for one-tap editable JSON/CSV files!
    val saveJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            vm.exportBackup(backupPass.ifBlank { null }) { content ->
                runCatching {
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
                    vm.flashBanner(if (backupPass.isNotBlank()) "Saved encrypted backup" else "Saved backup file")
                }.onFailure { vm.flashBanner("Could not save file") }
            }
        }
    }
    val openJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val txt = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() }.getOrNull()
            if (!txt.isNullOrBlank()) {
                vm.importBackup(txt, backupPass.ifBlank { null }) { _, msg -> vm.flashBanner(msg) }
            } else vm.flashBanner("Could not read file")
        }
    }
    val saveCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            vm.exportCsv { csv ->
                runCatching {
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
                    vm.flashBanner("Saved CSV file")
                }.onFailure { vm.flashBanner("Could not save CSV") }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(p.bgDeep.copy(alpha = 0.97f))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("SETTINGS", color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 1.4.sp)
                PhosphorOutlineButton("DONE", onClick = onDismiss)
            }

            // 1. Themes, Animation & Opt-In Mascot
            TerminalPanel(
                title = "THEMES & ATMOSPHERE",
                trailing = {
                    PhosphorOutlineButton("PREVIEW ALL", onClick = onOpenThemePicker)
                }
            ) {
                ChipFlowRow {
                    PhosphorThemeMode.entries.forEach { mode ->
                        SquareToggleChip(mode.label, prefs.themeMode == mode, { onSelectTheme(mode) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                ToggleRow("Scene wallpaper background", "Show atmospheric art / pixel scenery behind panels", prefs.ambientBgEnabled) { on ->
                    vm.updatePrefs { it.copy(ambientBgEnabled = on) }
                }
                ToggleRow("Living theme animations", "Petals, rain, snow, clouds, birds, fireflies, lighthouse", prefs.particlesEnabled) { on ->
                    vm.updatePrefs { it.copy(particlesEnabled = on) }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("BACKGROUND BLUR", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp)
                    SegmentedBar(
                        options = listOf("SHARP", "SOFT", "DREAMY"),
                        selectedIndex = prefs.blurLevel.coerceIn(0, 2),
                        onSelect = { lvl -> vm.updatePrefs { it.copy(blurLevel = lvl) } }
                    )
                }
                ToggleRow("Reduce motion", "Pause camera drift & ambient particles", prefs.reduceMotion) { on ->
                    vm.updatePrefs { it.copy(reduceMotion = on) }
                }
                ToggleRow("Pixel companion mascot (opt-in)", "Off by default · Show animated pixel mascot on Home", prefs.mascotOptIn) { on ->
                    vm.updatePrefs { it.copy(mascotOptIn = on) }
                }
                ToggleRow("Subtle CRT scanlines", "Faint horizontal terminal lines", prefs.scanlinesEnabled) { on ->
                    vm.updatePrefs { it.copy(scanlinesEnabled = on) }
                }
                ToggleRow("Haptic feedback", "Subtle ticks on actions & confirm", prefs.hapticsEnabled) { on ->
                    vm.updatePrefs { it.copy(hapticsEnabled = on) }
                }
                Text("CURVE GLOW (${(prefs.glowIntensity * 100).roundToInt()}%)", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                Slider(
                    value = prefs.glowIntensity.toFloat(),
                    onValueChange = { v -> vm.updatePrefs { it.copy(glowIntensity = v.toDouble()) } },
                    valueRange = 0f..1.4f,
                    colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.accentMuted)
                )
            }

            // 2. Start Date & Target Range
            TerminalPanel(title = "START DATE & TARGET RANGE") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Start: ${prefs.startDateIso}", color = p.textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(String.format("Reminder time: %02d:%02d", prefs.defaultHour, prefs.defaultMinute), color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PhosphorOutlineButton("DATE", onClick = {
                            val d = runCatching { LocalDate.parse(prefs.startDateIso) }.getOrElse { LocalDate.now() }
                            DatePickerDialog(ctx, { _, y, m, day ->
                                vm.updatePrefs { it.copy(startDateIso = LocalDate.of(y, m + 1, day).toString()) }
                            }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                        })
                        PhosphorOutlineButton("TIME", onClick = {
                            TimePickerDialog(ctx, { _, h, m ->
                                vm.updatePrefs { it.copy(defaultHour = h, defaultMinute = m) }
                            }, prefs.defaultHour, prefs.defaultMinute, true).show()
                        })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("TARGET: ${prefs.targetLowPgMl.roundToInt()}–${prefs.targetHighPgMl.roundToInt()} pg/mL", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp)
                Spacer(Modifier.height(6.dp))
                ChipFlowRow {
                    SquareToggleChip("WPATH 100–200", prefs.targetLowPgMl == 100.0 && prefs.targetHighPgMl == 200.0, {
                        vm.updatePrefs { it.copy(targetLowPgMl = 100.0, targetHighPgMl = 200.0) }
                    })
                    SquareToggleChip("MONO 200–400", prefs.targetLowPgMl == 200.0 && prefs.targetHighPgMl == 400.0, {
                        vm.updatePrefs { it.copy(targetLowPgMl = 200.0, targetHighPgMl = 400.0) }
                    })
                    SquareToggleChip("HIGH 250–500", prefs.targetLowPgMl == 250.0 && prefs.targetHighPgMl == 500.0, {
                        vm.updatePrefs { it.copy(targetLowPgMl = 250.0, targetHighPgMl = 500.0) }
                    })
                }
            }

            // 3. Scheduling & Notifications
            TerminalPanel(title = "SCHEDULING & NOTIFICATIONS") {
                ToggleRow("Injection reminders", "Exact-alarm prompts with Done / Snooze / Skip", prefs.shotRemindersEnabled) { on ->
                    vm.updatePrefs { it.copy(shotRemindersEnabled = on) }
                }
                Text("DEFAULT MISSED / LATE DOSE MODE", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                Spacer(Modifier.height(6.dp))
                SegmentedBar(
                    options = ScheduleAnchorMode.entries.map { it.shortLabel },
                    selectedIndex = ScheduleAnchorMode.entries.indexOf(prefs.anchorMode),
                    onSelect = { idx -> vm.updatePrefs { it.copy(anchorMode = ScheduleAnchorMode.entries[idx]) } }
                )
                Spacer(Modifier.height(8.dp))
                ToggleRow("Auto-deduct active vial", "Includes dead-space loss per draw", prefs.autoDecrementVial) { on ->
                    vm.updatePrefs { it.copy(autoDecrementVial = on) }
                }
                ToggleRow("Auto-deduct supplies", "Updates needles, syringes & swabs", prefs.autoDecrementSupplies) { on ->
                    vm.updatePrefs { it.copy(autoDecrementSupplies = on) }
                }
            }

            // 4. Privacy & Security (Biometric is OPT-IN!)
            TerminalPanel(title = "PRIVACY & SECURITY") {
                ToggleRow("Biometric / Device Lock (opt-in)", "Off by default · Fingerprint / Face / PIN on launch", prefs.biometricLockEnabled, onToggleBiometric)
                ToggleRow("Discreet notifications", "Shows 'Routine check-in' on lock screen", prefs.discreetNotifications) { on ->
                    vm.updatePrefs { it.copy(discreetNotifications = on) }
                }
                ToggleRow("Block screenshots (FLAG_SECURE)", "Blurs recent-apps preview too", prefs.secureScreenEnabled) { on ->
                    vm.updatePrefs { it.copy(secureScreenEnabled = on) }
                }
                Spacer(Modifier.height(8.dp))
                Text("LAUNCHER NAME & ICON", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                Spacer(Modifier.height(6.dp))
                ChipFlowRow {
                    DiscreetIconAlias.entries.forEach { alias ->
                        SquareToggleChip(alias.label, prefs.iconAlias == alias, { vm.switchIconAlias(alias) })
                    }
                }
            }

            // 5. Backups & Self-Delete / Uninstall App!
            TerminalPanel(title = "DATA, BACKUPS & UNINSTALL") {
                PhosphorField(
                    value = backupPass,
                    onValueChange = { backupPass = it },
                    label = "OPTIONAL AES-256 PASSPHRASE",
                    keyboardType = KeyboardType.Password,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhosphorButton("SAVE FILE", onClick = { saveJsonLauncher.launch("estradue_backup.json") }, modifier = Modifier.weight(1f))
                    PhosphorOutlineButton("OPEN FILE", onClick = { openJsonLauncher.launch(arrayOf("application/json", "text/*")) }, modifier = Modifier.weight(1f))
                    PhosphorOutlineButton("CSV", onClick = { saveCsvLauncher.launch("estradue_log.csv") }, modifier = Modifier.weight(0.75f))
                }
                Spacer(Modifier.height(8.dp))
                PhosphorOutlineButton("PASTE JSON INSTEAD", onClick = { importOpen = true }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhosphorOutlineButton("RESET SEED", onClick = { vm.resetToDefaultSeed() }, modifier = Modifier.weight(1f))
                    PhosphorOutlineButton("WIPE DATA", onClick = { wipeConfirm = true }, accentColor = p.warn, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                PhosphorOutlineButton(
                    text = "PREVIEW 1-YEAR CELEBRATION",
                    onClick = {
                        onDismiss()
                        onPreviewCelebration()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                PhosphorOutlineButton(
                    text = "DELETE & UNINSTALL APP",
                    onClick = { uninstallConfirm = true },
                    accentColor = p.danger,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            TerminalPanel(title = "MODEL & PRIVACY") {
                Text(
                    "Estimates are model-based mathematical projections, not lab results or medical advice. All data stays strictly local on this device with zero internet permission and zero telemetry.",
                    color = p.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.5.sp,
                    lineHeight = 14.sp
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (importOpen) {
        AlertDialog(
            onDismissRequest = { importOpen = false },
            containerColor = p.bgPanel.copy(alpha = 0.98f),
            title = { Text("RESTORE BACKUP", color = p.accent, fontFamily = FontFamily.Monospace) },
            text = {
                PhosphorField(importPayload, { importPayload = it }, "PASTE JSON OR ENCRYPTED BACKUP", singleLine = false, modifier = Modifier.fillMaxWidth().height(150.dp))
            },
            confirmButton = {
                PhosphorButton("RESTORE", onClick = {
                    vm.importBackup(importPayload, backupPass.ifBlank { null }) { ok, msg ->
                        vm.flashBanner(msg)
                        if (ok) { importOpen = false; importPayload = "" }
                    }
                })
            },
            dismissButton = { PhosphorOutlineButton("CANCEL", onClick = { importOpen = false }) }
        )
    }

    if (wipeConfirm) {
        AlertDialog(
            onDismissRequest = { wipeConfirm = false },
            containerColor = p.bgPanel.copy(alpha = 0.98f),
            title = { Text("WIPE ALL DATA?", color = p.warn, fontFamily = FontFamily.Monospace) },
            text = { Text("Permanently clears all logs, labs, vials, reminders, and settings on this device.", color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
            confirmButton = {
                PhosphorButton("WIPE", accentOverride = p.warn, onClick = { vm.wipeAllData(); wipeConfirm = false })
            },
            dismissButton = { PhosphorOutlineButton("CANCEL", onClick = { wipeConfirm = false }) }
        )
    }

    // Self-delete / uninstall confirmation dialog (uses Android's official ACTION_DELETE prompt!)
    if (uninstallConfirm) {
        AlertDialog(
            onDismissRequest = { uninstallConfirm = false },
            containerColor = p.bgPanel.copy(alpha = 0.98f),
            title = { Text("UNINSTALL APP?", color = p.danger, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Choose whether to wipe all local data first before opening Android's uninstall confirmation dialog.",
                    color = p.textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            },
            confirmButton = {
                PhosphorButton(
                    text = "WIPE & UNINSTALL",
                    accentOverride = p.danger,
                    onClick = {
                        vm.wipeAllData()
                        uninstallConfirm = false
                        val del = Intent(Intent.ACTION_DELETE, Uri.parse("package:${ctx.packageName}")).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { ctx.startActivity(del) }
                    }
                )
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PhosphorOutlineButton(
                        text = "UNINSTALL ONLY",
                        accentColor = p.danger,
                        onClick = {
                            uninstallConfirm = false
                            val del = Intent(Intent.ACTION_DELETE, Uri.parse("package:${ctx.packageName}")).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { ctx.startActivity(del) }
                        }
                    )
                    PhosphorOutlineButton("CANCEL", onClick = { uninstallConfirm = false })
                }
            }
        )
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPhosphorPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = p.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp)
            Text(subtitle, color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = p.onAccent, checkedTrackColor = p.accent)
        )
    }
}
