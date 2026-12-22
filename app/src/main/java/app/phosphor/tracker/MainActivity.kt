package app.phosphor.tracker

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import app.phosphor.tracker.data.InjectionEntity
import app.phosphor.tracker.pk.EsterType
import app.phosphor.tracker.ui.AtmosphericBackdrop
import app.phosphor.tracker.ui.CheckInSheet
import app.phosphor.tracker.ui.ConfettiPalette
import app.phosphor.tracker.ui.HealthScreen
import app.phosphor.tracker.ui.HomeScreen
import app.phosphor.tracker.ui.InventoryScreen
import app.phosphor.tracker.ui.LevelsScreen
import app.phosphor.tracker.ui.LivingEvents
import app.phosphor.tracker.ui.LocalPhosphorPalette
import app.phosphor.tracker.ui.PhosphorButton
import app.phosphor.tracker.ui.PhosphorTheme
import app.phosphor.tracker.ui.PhosphorUiState
import app.phosphor.tracker.ui.PhosphorViewModel
import app.phosphor.tracker.ui.PixelConfettiBurst
import app.phosphor.tracker.ui.PixelVialEmblem
import app.phosphor.tracker.ui.ScanlineOverlay
import app.phosphor.tracker.ui.ScheduleScreen
import app.phosphor.tracker.ui.SettingsDialog
import app.phosphor.tracker.ui.ThemePickerSheet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    private val vm: PhosphorViewModel by viewModels()
    private val notifPermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.refreshWidgetsAndAlarms()
    }

    private var lockedState = mutableStateOf(false)
    private var openTabIntent = mutableStateOf<String?>(null)
    private var openCheckInIntent = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        handleDeepLink(intent)

        // Biometric lock is strictly OPT-IN (default false!)
        val prefs = runBlocking { (application as PhosphorApp).store.flow.first() }
        if (prefs.biometricLockEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lockedState.value = true
            promptBiometricUnlock()
        }

        setContent {
            val state by vm.uiState.collectAsState()
            val locked by lockedState
            val deepTab by openTabIntent
            val deepCheckIn by openCheckInIntent
            var themeTrigger by remember { mutableIntStateOf(0) }

            LaunchedEffect(state.prefs.secureScreenEnabled) {
                if (state.prefs.secureScreenEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Flip system bar icons cleanly for light mode (DAYLIGHT) vs dark themes!
            LaunchedEffect(state.prefs.themeMode) {
                val isLight = state.prefs.themeMode.isLight
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = isLight
                    isAppearanceLightNavigationBars = isLight
                }
            }

            PhosphorTheme(state.prefs.themeMode) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // FULL-BLEED DEPTH-OF-FIELD BLURRED + LIVING ANIMATED SCENE + THEME-SWITCH RIPPLE!
                    AtmosphericBackdrop(
                        themeMode = state.prefs.themeMode,
                        ambientBgEnabled = state.prefs.ambientBgEnabled,
                        particlesEnabled = state.prefs.particlesEnabled,
                        blurLevel = state.prefs.blurLevel,
                        reduceMotion = state.prefs.reduceMotion,
                        transitionTrigger = themeTrigger
                    )

                    if (locked) {
                        LockedOverlay(onUnlockClick = { promptBiometricUnlock() })
                    } else {
                        MainShell(
                            state = state,
                            vm = vm,
                            deepTab = deepTab,
                            deepCheckIn = deepCheckIn,
                            onClearDeepLinks = { openTabIntent.value = null; openCheckInIntent.value = false },
                            onSelectTheme = { mode ->
                                vm.updatePrefs { it.copy(themeMode = mode) }
                                themeTrigger++
                            },
                            onToggleBiometric = { enable ->
                                vm.updatePrefs { it.copy(biometricLockEnabled = enable) }
                                vm.flashBanner(if (enable) "Biometric lock enabled for next launch" else "Biometric lock disabled")
                            }
                        )
                    }
                    ScanlineOverlay(enabled = state.prefs.scanlinesEnabled)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        intent?.getStringExtra("open_tab")?.let { openTabIntent.value = it }
        if (intent?.getBooleanExtra("open_checkin", false) == true) {
            openCheckInIntent.value = true
        }
    }

    private fun promptBiometricUnlock() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            lockedState.value = false
            return
        }
        runCatching {
            val prompt = BiometricPrompt.Builder(this)
                .setTitle("Unlock EstraDue")
                .setSubtitle("Verify your identity to view your log")
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                .build()
            prompt.authenticate(
                CancellationSignal(),
                mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        lockedState.value = false
                    }
                }
            )
        }.onFailure {
            lockedState.value = false
        }
    }
}

@Composable
private fun LockedOverlay(onUnlockClick: () -> Unit) {
    val p = LocalPhosphorPalette.current
    Column(
        modifier = Modifier.fillMaxSize().background(p.bgPanel).padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PixelVialEmblem(size = 56.dp)
        Spacer(Modifier.height(16.dp))
        Text("LOCKED", color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = 2.sp)
        Spacer(Modifier.height(8.dp))
        Text("Biometric protection is active.", color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp)
        Spacer(Modifier.height(22.dp))
        PhosphorButton("UNLOCK", onClick = onUnlockClick)
    }
}

@Composable
private fun MainShell(
    state: PhosphorUiState,
    vm: PhosphorViewModel,
    deepTab: String?,
    deepCheckIn: Boolean,
    onClearDeepLinks: () -> Unit,
    onSelectTheme: (app.phosphor.tracker.data.PhosphorThemeMode) -> Unit,
    onToggleBiometric: (Boolean) -> Unit
) {
    val p = LocalPhosphorPalette.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var tab by remember { mutableIntStateOf(0) } // 0=HOME, 1=LEVELS, 2=SCHED, 3=STOCK, 4=HEALTH
    var scheduleSubTab by remember { mutableIntStateOf(0) }
    var checkInOpen by remember { mutableStateOf(false) }
    var editingInjection by remember { mutableStateOf<InjectionEntity?>(null) }
    var checkInDefaultMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var settingsOpen by remember { mutableStateOf(false) }
    var themePickerOpen by remember { mutableStateOf(false) }
    var confettiTrigger by remember { mutableIntStateOf(0) }
    var confettiPalette by remember { mutableStateOf(ConfettiPalette.DEFAULT) }
    var confettiText by remember { mutableStateOf<String?>(null) }
    var autoCelebrated by remember { mutableStateOf(false) }

    fun fireCelebration(palette: ConfettiPalette, text: String?) {
        confettiPalette = palette
        confettiText = text
        confettiTrigger++
    }

    LaunchedEffect(state.prefs.seeded, state.prefs.startDateIso) {
        if (state.prefs.seeded && !autoCelebrated) {
            autoCelebrated = true
            val sd = runCatching { java.time.LocalDate.parse(state.prefs.startDateIso) }.getOrElse { java.time.LocalDate.now() }
            val days = java.time.temporal.ChronoUnit.DAYS.between(sd, java.time.LocalDate.now()).coerceAtLeast(0L)
            val m = LivingEvents.evaluate(java.time.LocalDate.now(), java.time.LocalTime.now(), days, state.injections.count { it.status == "LOGGED" }, false, false, null)
            if (m != null && m.isMajorCelebration) {
                fireCelebration(m.palette, m.message)
            }
        }
    }

    LaunchedEffect(deepTab, deepCheckIn) {
        when (deepTab) {
            "levels" -> tab = 1
            "schedule" -> { tab = 2; scheduleSubTab = 0 }
            "reminders" -> { tab = 2; scheduleSubTab = 2 }
            "inventory" -> tab = 3
            "health" -> tab = 4
        }
        if (deepCheckIn) {
            editingInjection = null
            checkInDefaultMs = System.currentTimeMillis()
            checkInOpen = true
        }
        if (deepTab != null || deepCheckIn) onClearDeepLinks()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = Color.Black.copy(alpha = 0.55f),
        drawerContent = {
            // Left Rail Drawer inspired directly by the reference screenshots!
            ModalDrawerSheet(
                drawerContainerColor = p.bgPanel.copy(alpha = 0.96f),
                drawerContentColor = p.textPrimary,
                modifier = Modifier.width(268.dp).fillMaxHeight().border(1.dp, p.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(vertical = 14.dp)
                ) {
                    // Brand header
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PixelVialEmblem(size = 34.dp)
                        Column {
                            Text("ESTRADUE", color = p.textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 1.6.sp)
                            Text("v${BuildConfig.VERSION_NAME} · ${state.prefs.themeMode.label}", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = p.border)
                    Spacer(Modifier.height(12.dp))

                    DrawerSectionLabel("TRACK")
                    DrawerItem(R.drawable.ic_nav_home, "HOME", tab == 0) { tab = 0; scope.launch { drawerState.close() } }
                    DrawerItem(R.drawable.ic_nav_levels, "LEVELS & REGIMEN", tab == 1) { tab = 1; scope.launch { drawerState.close() } }
                    DrawerItem(R.drawable.ic_nav_calendar, "CALENDAR & LOG", tab == 2 && scheduleSubTab != 2) { tab = 2; scheduleSubTab = 1; scope.launch { drawerState.close() } }
                    DrawerItem(R.drawable.ic_nav_bell, "CUSTOM REMINDERS", tab == 2 && scheduleSubTab == 2) { tab = 2; scheduleSubTab = 2; scope.launch { drawerState.close() } }

                    Spacer(Modifier.height(14.dp))
                    DrawerSectionLabel("TOOLS")
                    DrawerItem(R.drawable.ic_nav_syringe, "DOSE & VIAL STOCK", tab == 3) { tab = 3; scope.launch { drawerState.close() } }
                    DrawerItem(R.drawable.ic_nav_labs, "LABS & NOTES", tab == 4) { tab = 4; scope.launch { drawerState.close() } }

                    Spacer(Modifier.weight(1f))
                    HorizontalDivider(color = p.border)
                    Spacer(Modifier.height(10.dp))

                    // Bottom rail controls matching the screenshots' `THEME` & `SETTINGS` footer!
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .border(1.dp, p.border, RoundedCornerShape(2.dp))
                            .background(p.bgInput)
                            .clickable {
                                scope.launch { drawerState.close() }
                                themePickerOpen = true
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(painterResource(R.drawable.ic_palette), contentDescription = null, tint = p.accent, modifier = Modifier.size(16.dp))
                        Text("THEME · ${state.prefs.themeMode.label}", color = p.textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .border(1.dp, p.border, RoundedCornerShape(2.dp))
                            .clickable {
                                scope.launch { drawerState.close() }
                                settingsOpen = true
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(painterResource(R.drawable.ic_settings), contentDescription = null, tint = p.textSecondary, modifier = Modifier.size(16.dp))
                        Text("SETTINGS & UNINSTALL", color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp)
                    }
                }
            }
        }
    ) {
        Scaffold(
            containerColor = Color.Transparent, // Lets the living animated scene shine through!
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(p.bgPanelHeader)
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(2.dp))
                                    .border(1.dp, p.border, RoundedCornerShape(2.dp))
                                    .clickable { scope.launch { drawerState.open() } }
                                    .padding(6.dp)
                            ) {
                                Icon(painterResource(R.drawable.ic_menu), contentDescription = "Menu", tint = p.textPrimary, modifier = Modifier.size(18.dp))
                            }
                            Text(
                                "ESTRADUE",
                                color = p.textPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                letterSpacing = 1.8.sp
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            // Crisp Theme Picker button in top bar — zero content overlap!
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(2.dp))
                                    .border(1.dp, p.border, RoundedCornerShape(2.dp))
                                    .clickable {
                                        if (state.prefs.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                        themePickerOpen = true
                                    }
                                    .padding(6.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_palette),
                                    contentDescription = "Themes",
                                    tint = p.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(p.accent)
                                    .clickable {
                                        if (state.prefs.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                        editingInjection = null
                                        checkInDefaultMs = System.currentTimeMillis()
                                        checkInOpen = true
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(painterResource(R.drawable.ic_plus), contentDescription = null, tint = p.onAccent, modifier = Modifier.size(13.dp))
                                Text("LOG", color = p.onAccent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 0.8.sp)
                            }
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = p.border)
                }
            },
            bottomBar = {
                // Clean, uncluttered 4-item bar using crisp real vector drawable icons!
                val navItems = listOf(
                    Triple(0, R.drawable.ic_nav_home, "HOME"),
                    Triple(1, R.drawable.ic_nav_levels, "LEVELS"),
                    Triple(2, R.drawable.ic_nav_calendar, "CALENDAR"),
                    Triple(3, R.drawable.ic_nav_syringe, "DOSE")
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(p.bgPanelHeader)
                        .navigationBarsPadding()
                ) {
                    HorizontalDivider(thickness = 1.dp, color = p.border)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        navItems.forEach { (idx, iconRes, label) ->
                            val active = tab == idx
                            val iconScale by animateFloatAsState(if (active) 1.12f else 0.96f, spring(dampingRatio = 0.5f), label = "nav_sc")
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (active) p.accentMuted else Color.Transparent)
                                    .then(if (active) Modifier.border(1.dp, p.borderBright.copy(alpha = 0.7f), RoundedCornerShape(2.dp)) else Modifier)
                                    .clickable {
                                        if (state.prefs.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        tab = idx
                                        if (idx == 2 && scheduleSubTab == 2) scheduleSubTab = 1
                                    }
                                    .padding(vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (active) {
                                    Box(Modifier.width(20.dp).height(2.dp).background(p.accent))
                                } else {
                                    Spacer(Modifier.height(2.dp))
                                }
                                Icon(
                                    painter = painterResource(id = iconRes),
                                    contentDescription = label,
                                    tint = if (active) p.accent else p.textMuted,
                                    modifier = Modifier.size(18.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                                )
                                Text(
                                    label,
                                    color = if (active) p.accent else p.textMuted,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 8.5.sp,
                                    letterSpacing = 0.8.sp
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        val dir = if (targetState >= initialState) 1 else -1
                        (slideInHorizontally(tween(280)) { it / 10 * dir } + fadeIn(tween(260))) togetherWith
                            (slideOutHorizontally(tween(220)) { -it / 10 * dir } + fadeOut(tween(180)))
                    },
                    label = "tab_transition"
                ) { activeTab ->
                    when (activeTab) {
                        0 -> HomeScreen(
                            state = state,
                            vm = vm,
                            onOpenCheckIn = {
                                editingInjection = null
                                checkInDefaultMs = System.currentTimeMillis()
                                checkInOpen = true
                            },
                            onOpenCheckInFor = { ts ->
                                editingInjection = null
                                checkInDefaultMs = ts
                                checkInOpen = true
                            },
                            onOpenLevels = { tab = 1 },
                            onOpenReminders = { tab = 2; scheduleSubTab = 2 },
                            onOpenSchedule = { tab = 2; scheduleSubTab = 0 },
                            onCelebrate = { pal, msg -> fireCelebration(pal, msg) }
                        )
                        1 -> LevelsScreen(state = state, vm = vm)
                        2 -> ScheduleScreen(
                            state = state,
                            vm = vm,
                            initialSubTab = scheduleSubTab,
                            onEditInjection = { item ->
                                editingInjection = item
                                checkInOpen = true
                            },
                            onNewInjection = { ts ->
                                editingInjection = null
                                checkInDefaultMs = ts
                                checkInOpen = true
                            }
                        )
                        3 -> InventoryScreen(state = state, vm = vm)
                        else -> HealthScreen(state = state, vm = vm)
                    }
                }

                state.statusBanner?.let { msg ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp, start = 16.dp, end = 16.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(p.bgElevated)
                            .border(1.dp, p.accent, RoundedCornerShape(2.dp))
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Text("■ $msg", color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.5.sp)
                    }
                }
            }
        }
    }

    if (checkInOpen) {
        val primaryBlock = state.blocks.filter { it.isRepeating }.maxByOrNull { it.fromDay }
        CheckInSheet(
            editing = editingInjection,
            defaultEster = state.timeline?.primaryEster ?: EsterType.EV_IM,
            defaultDoseMg = primaryBlock?.doseMg,
            primaryIntervalDays = state.timeline?.primaryIntervalDays ?: 5.0,
            defaultTimestampMs = checkInDefaultMs,
            suggestedSiteId = state.suggestedSite.id,
            vials = state.vials,
            onDismiss = { checkInOpen = false; editingInjection = null },
            onSave = { entity ->
                if (state.prefs.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                vm.logInjection(entity)
            },
            onDelete = { item -> vm.deleteInjection(item) }
        )
    }

    if (themePickerOpen) {
        ThemePickerSheet(
            current = state.prefs.themeMode,
            particlesEnabled = state.prefs.particlesEnabled,
            ambientBgEnabled = state.prefs.ambientBgEnabled,
            blurLevel = state.prefs.blurLevel,
            onSelect = onSelectTheme,
            onToggleParticles = { on -> vm.updatePrefs { it.copy(particlesEnabled = on) } },
            onToggleAmbientBg = { on -> vm.updatePrefs { it.copy(ambientBgEnabled = on) } },
            onSelectBlurLevel = { lvl -> vm.updatePrefs { it.copy(blurLevel = lvl) } },
            onDismiss = { themePickerOpen = false }
        )
    }

    if (settingsOpen) {
        SettingsDialog(
            state = state,
            vm = vm,
            onDismiss = { settingsOpen = false },
            onOpenThemePicker = { themePickerOpen = true },
            onSelectTheme = onSelectTheme,
            onToggleBiometric = onToggleBiometric,
            onPreviewCelebration = {
                val p = LivingEvents.oneYearPreview()
                fireCelebration(p.palette, p.message)
            }
        )
    }

    PixelConfettiBurst(
        trigger = confettiTrigger,
        palette = confettiPalette,
        bannerText = confettiText
    )
}

@Composable
private fun DrawerSectionLabel(text: String) {
    val p = LocalPhosphorPalette.current
    Text(
        text = text,
        color = p.textMuted,
        fontFamily = FontFamily.Monospace,
        fontSize = 9.sp,
        letterSpacing = 1.4.sp,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
    )
}

@Composable
private fun DrawerItem(iconRes: Int, label: String, active: Boolean, onClick: () -> Unit) {
    val p = LocalPhosphorPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(if (active) p.accentMuted else Color.Transparent)
            .then(if (active) Modifier.border(1.dp, p.borderBright.copy(alpha = 0.85f), RoundedCornerShape(2.dp)) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            tint = if (active) p.accent else p.textMuted,
            modifier = Modifier.size(17.dp)
        )
        Text(
            text = label,
            color = if (active) p.textPrimary else p.textSecondary,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            fontSize = 11.sp,
            letterSpacing = 0.8.sp
        )
    }
}
