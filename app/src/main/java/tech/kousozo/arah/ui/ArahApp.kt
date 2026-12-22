package tech.kousozo.arah.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tech.kousozo.arah.core.Geo
import tech.kousozo.arah.core.LatLon
import tech.kousozo.arah.domain.InstructionText
import tech.kousozo.arah.domain.ManeuverKind
import tech.kousozo.arah.domain.Place
import tech.kousozo.arah.domain.Route
import tech.kousozo.arah.domain.TravelMode
import tech.kousozo.arah.nav.DebugRouteSimulator
import tech.kousozo.arah.nav.NavUiState
import kotlin.math.roundToInt

private enum class Screen { MAIN, SETUP }

@Composable
fun ArahApp(vm: MainViewModel) {
    val planner by vm.planner.collectAsStateWithLifecycle()
    val nav by vm.nav.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var screen by rememberSaveable { mutableStateOf(Screen.MAIN) }
    var readiness by remember { mutableStateOf(DeviceReadiness.read(context)) }
    val snackbar = remember { SnackbarHostState() }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        readiness = DeviceReadiness.read(context)
        if (readiness.location) vm.refreshLocation()
    }

    LifecycleResumeEffect(Unit) {
        readiness = DeviceReadiness.read(context)
        if (readiness.location) vm.refreshLocation()
        onPauseOrDispose { }
    }

    LaunchedEffect(planner.message) {
        val message = planner.message ?: return@LaunchedEffect
        snackbar.showSnackbar(message)
        vm.clearMessage()
    }

    BackHandler(enabled = screen == Screen.SETUP) { screen = Screen.MAIN }

    Box(Modifier.fillMaxSize().background(ArahColors.current.canvas)) {
        when (screen) {
            Screen.MAIN -> MainScreen(
                planner = planner,
                nav = nav,
                readiness = readiness,
                onOpenSetup = { screen = Screen.SETUP },
                onRequestPermissions = { permissionLauncher.launch(DeviceReadiness.runtimePermissions()) },
                vm = vm,
            )
            Screen.SETUP -> SetupScreen(
                readiness = readiness,
                planner = planner,
                onBack = { screen = Screen.MAIN },
                onRequestPermissions = { permissionLauncher.launch(DeviceReadiness.runtimePermissions()) },
                onArrowsChange = vm::setArrows,
                onEarlyAlertsChange = vm::setEarlyAlerts,
                onWatchHudChange = vm::setWatchHud,
                onLiveUpdatesChange = vm::setLiveUpdates,
                onWatchMediaHudChange = vm::setWatchMediaHud,
            )
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
        )
    }
}

@Composable
private fun MainScreen(
    planner: PlannerState,
    nav: NavUiState,
    readiness: DeviceReadiness,
    onOpenSetup: () -> Unit,
    onRequestPermissions: () -> Unit,
    vm: MainViewModel,
) {
    val context = LocalContext.current
    val palette = ArahColors.current
    val mapController = rememberMapController()
    val active = nav as? NavUiState.Active
    val missingCount = listOf(!readiness.location, !readiness.notifications).count { it }
    val currentPos = active?.position ?: planner.myLocation

    Box(Modifier.fillMaxSize()) {
        // 1. Peta Mapbox penuh edge-to-edge
        MapPane(
            route = active?.route ?: planner.route,
            myLocation = currentPos,
            destination = active?.destination?.position ?: planner.selected?.position,
            follow = active != null,
            controller = mapController,
            modifier = Modifier.fillMaxSize(),
        )

        // 2. Scrim tipis di status bar agar elemen mengambang tetap lega
        Box(
            Modifier
                .fillMaxWidth()
                .height(96.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(palette.canvas.copy(alpha = 0.55f), Color.Transparent),
                    ),
                ),
        )

        // 3. Overlay Atas: AMap Turn HUD saat navigasi, atau Search Capsule saat merencanakan
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (active != null) {
                AmapTurnHud(
                    state = active,
                    missingCount = missingCount,
                    onOpenSetup = onOpenSetup,
                )
            } else {
                FloatingSearchBar(
                    state = planner,
                    missingCount = missingCount,
                    onQueryChange = vm::onQueryChange,
                    onClear = vm::clearRoute,
                    onOpenSetup = onOpenSetup,
                )
                if (planner.results.isNotEmpty()) {
                    SearchResultsSheet(
                        results = planner.results,
                        myLocation = currentPos,
                        onSelect = vm::selectPlace,
                    )
                }
                if (missingCount > 0) {
                    PermissionBanner(readiness, onRequestPermissions)
                }
                (nav as? NavUiState.Finished)?.let {
                    FinishedBanner(it.message, vm::dismissFinished)
                }
            }
        }

        // 4. Rel Kontrol Peta ala AMap (kanan) + Dock Bawah Neumorphism
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (planner.results.isEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Rel zoom menyatu (AMap style)
                    NeuSurface(
                        cornerRadius = 17.dp,
                        color = palette.surfaceElevated,
                        elevation = 4.dp,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clickable { mapController.zoomIn() },
                                contentAlignment = Alignment.Center,
                            ) {
                                ArahIcons.Plus(color = palette.ink, size = 18.dp)
                            }
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(1.dp)
                                    .background(palette.rimDark),
                            )
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clickable { mapController.zoomOut() },
                                contentAlignment = Alignment.Center,
                            ) {
                                ArahIcons.Minus(color = palette.ink, size = 18.dp)
                            }
                        }
                    }

                    // Tombol Recenter GPS (AMap crosshair)
                    if (currentPos != null) {
                        NeuIconButton(
                            onClick = { mapController.recenter(currentPos) },
                            size = 44.dp,
                            cornerRadius = 16.dp,
                        ) {
                            ArahIcons.Crosshair(color = palette.accentBlue, size = 20.dp)
                        }
                    }
                }
            }

            if (active != null) {
                AmapTelemetryDock(
                    state = active,
                    onStop = { vm.stopNavigation(context) },
                    onToggleSimulation = { vm.toggleSimulation(context) },
                    onMediaKey = { code -> vm.sendMediaKey(context, code) },
                )
            } else {
                PlannerDock(
                    state = planner,
                    onModeChange = vm::setMode,
                    onStart = { vm.startNavigation(context) },
                    onClear = vm::clearRoute,
                )
            }
        }
    }
}

@Composable
private fun FloatingSearchBar(
    state: PlannerState,
    missingCount: Int,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onOpenSetup: () -> Unit,
) {
    val palette = ArahColors.current
    val focus = LocalFocusManager.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        NeuSurface(
            modifier = Modifier.weight(1f),
            cornerRadius = 22.dp,
            color = palette.surfaceElevated,
            elevation = 5.dp,
        ) {
            Column(Modifier.padding(6.dp)) {
                NeuInsetWell(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 17.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ArahIcons.Search(
                            color = if (state.selected != null) palette.accentBlue else palette.inkMuted,
                            size = 18.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.weight(1f)) {
                            if (state.query.isEmpty()) {
                                Text(
                                    text = "Cari tujuan navigasi…",
                                    color = palette.inkMuted,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            BasicTextField(
                                value = state.query,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = palette.ink,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                cursorBrush = SolidColor(palette.accentBlue),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (state.query.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(palette.surfaceElevated)
                                    .clickable {
                                        focus.clearFocus()
                                        onClear()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                ArahIcons.Close(color = palette.inkSecondary, size = 12.dp)
                            }
                        }
                    }
                }
                if (state.searching || state.routing) {
                    Spacer(Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(palette.accentBlueSoft),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.45f)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(palette.accentBlue),
                        )
                    }
                }
            }
        }

        WatchSetupButton(missingCount = missingCount, onClick = onOpenSetup)
    }
}

@Composable
private fun WatchSetupButton(missingCount: Int, onClick: () -> Unit) {
    val palette = ArahColors.current
    Box {
        NeuIconButton(
            onClick = onClick,
            size = 54.dp,
            cornerRadius = 19.dp,
            color = palette.surfaceElevated,
        ) {
            ArahIcons.Watch(color = palette.ink, size = 23.dp)
        }
        if (missingCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(palette.accentCoral),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "$missingCount",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
private fun SearchResultsSheet(
    results: List<Place>,
    myLocation: LatLon?,
    onSelect: (Place) -> Unit,
) {
    val palette = ArahColors.current
    val focus = LocalFocusManager.current
    NeuSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 24.dp,
        color = palette.surfaceElevated,
        elevation = 6.dp,
    ) {
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
            itemsIndexed(
                results,
                key = { _, it -> "${it.name}|${it.position.lat}|${it.position.lon}" },
            ) { idx, place ->
                val distText = myLocation?.let {
                    InstructionText.formatDistance(Geo.distanceMeters(it, place.position))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            focus.clearFocus()
                            onSelect(place)
                        }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(palette.surfaceInset),
                        contentAlignment = Alignment.Center,
                    ) {
                        ArahIcons.RoutePin(color = palette.accentBlue, size = 17.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = place.name,
                            color = palette.ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (place.subtitle.isNotEmpty()) {
                            Text(
                                text = place.subtitle,
                                color = palette.inkMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (distText != null) {
                        Spacer(Modifier.width(8.dp))
                        NeuSignalBadge(
                            text = distText,
                            bg = palette.surfaceInset,
                            fg = palette.inkSecondary,
                        )
                    }
                }
                if (idx < results.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = palette.rimDark,
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionBanner(readiness: DeviceReadiness, onRequest: () -> Unit) {
    val palette = ArahColors.current
    val missing = listOfNotNull(
        "lokasi".takeIf { !readiness.location },
        "notifikasi".takeIf { !readiness.notifications },
    ).joinToString(" & ")
    NeuSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        color = palette.accentCoralSoft,
        elevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArahIcons.Alert(color = palette.accentCoralText, size = 16.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Butuh izin $missing untuk kirim ke jam",
                color = palette.accentCoralText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.ink)
                    .clickable(onClick = onRequest)
                    .padding(horizontal = 13.dp, vertical = 7.dp),
            ) {
                Text("Izinkan", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun FinishedBanner(message: String, onDismiss: () -> Unit) {
    val palette = ArahColors.current
    NeuSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        color = palette.accentLime,
        elevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArahIcons.Check(color = palette.accentLimeText, size = 16.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                color = palette.accentLimeText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Tutup",
                color = palette.accentLimeText,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.clickable(onClick = onDismiss).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

/**
 * HUD Belokan atas ala AMap: kontras tinggi, terbaca dalam sepersekian detik saat berkendara,
 * dengan kotak vektor arah manuver + jarak besar.
 */
@Composable
private fun AmapTurnHud(
    state: NavUiState.Active,
    missingCount: Int,
    onOpenSetup: () -> Unit,
) {
    val palette = ArahColors.current
    val line = state.currentLine
    val nextIdx = state.snapshot?.nextManeuverIndex
    val nextKind: ManeuverKind? = nextIdx?.let { state.route.maneuvers.getOrNull(it)?.kind }
    val distLabel = state.snapshot?.distanceToNextMeters?.let { InstructionText.formatDistance(it) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        NeuSurface(
            modifier = Modifier.weight(1f),
            cornerRadius = 24.dp,
            color = palette.hudBg,
            elevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.accentBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    ArahIcons.ManeuverGlyph(kind = nextKind, color = Color.White, size = 30.dp)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = when {
                                state.rerouting -> "Hitung ulang…"
                                distLabel != null -> distLabel
                                else -> "GPS…"
                            },
                            color = palette.accentAmber,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp,
                        )
                    }
                    Text(
                        text = when {
                            state.rerouting -> "Mencari rute baru"
                            state.waitingForGps && state.snapshot == null -> "Menunggu sinyal GPS"
                            line != null -> line.title
                            else -> "Ikuti rute"
                        },
                        color = palette.hudInk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (line != null && !state.rerouting) {
                        Text(
                            text = line.body,
                            color = palette.hudSubtle,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        WatchSetupButton(missingCount = missingCount, onClick = onOpenSetup)
    }
}

@Composable
private fun PlannerDock(
    state: PlannerState,
    onModeChange: (TravelMode) -> Unit,
    onStart: () -> Unit,
    onClear: () -> Unit,
) {
    val palette = ArahColors.current
    val route = state.route
    val selected = state.selected

    NeuSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 28.dp,
        color = palette.surface,
        elevation = 6.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Rel cekung 4 mode perjalanan ala AMap + pill extruded untuk mode aktif
            NeuInsetWell(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TravelMode.entries.forEach { mode ->
                        val active = state.mode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .then(
                                    if (active) {
                                        Modifier.background(palette.surfaceElevated)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable { onModeChange(mode) }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                ArahIcons.ModeIcon(
                                    mode = mode,
                                    color = if (active) palette.accentBlue else palette.inkMuted,
                                    size = 18.dp,
                                )
                                Text(
                                    text = if (mode == TravelMode.PEDESTRIAN) "Jalan" else mode.label,
                                    color = if (active) palette.ink else palette.inkMuted,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            if (route != null && selected != null) {
                RoutePreviewDockContent(
                    route = route,
                    destination = selected,
                    onStart = onStart,
                    onClear = onClear,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (state.routing) "Menghitung rute…" else "Navigasi REDMI Watch",
                            color = palette.ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (state.myLocation != null) {
                                "Pilih tujuan di atas untuk membuat rute"
                            } else {
                                "Mengunci posisi GPS HP…"
                            },
                            color = palette.inkMuted,
                            fontSize = 12.sp,
                        )
                    }
                    NeuSignalBadge(
                        text = if (state.myLocation != null) "GPS Siap" else "Mencari GPS",
                        bg = if (state.myLocation != null) palette.accentLime else palette.accentAmber,
                        fg = if (state.myLocation != null) palette.accentLimeText else palette.accentAmberText,
                        leading = {
                            if (state.myLocation != null) {
                                ArahIcons.Check(color = palette.accentLimeText, size = 12.dp)
                            } else {
                                ArahIcons.Crosshair(color = palette.accentAmberText, size = 12.dp)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RoutePreviewDockContent(
    route: Route,
    destination: Place,
    onStart: () -> Unit,
    onClear: () -> Unit,
) {
    val palette = ArahColors.current
    val (distNumber, distUnit) = splitDistance(route.totalMeters)
    val turnCount = route.maneuvers.count { it.kind.announced }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = destination.name,
                color = palette.ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            NeuSignalBadge(
                text = "$turnCount belokan",
                bg = palette.accentBlueSoft,
                fg = palette.accentBlueText,
            )
        }

        // Metrik utama dalam 2 kotak cekung + 1 aksen
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NeuInsetWell(
                modifier = Modifier.weight(1f),
                cornerRadius = 18.dp,
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text("JARAK", color = palette.inkMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = distNumber,
                            color = palette.ink,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.8).sp,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = distUnit,
                            color = palette.inkSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                }
            }
            NeuInsetWell(
                modifier = Modifier.weight(1f),
                cornerRadius = 18.dp,
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text("ESTIMASI", color = palette.inkMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Text(
                        text = InstructionText.formatDuration(route.totalSeconds),
                        color = palette.ink,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp,
                    )
                }
            }
        }

        // Tombol aksi: Batal + Mulai Navigasi (AMap primary blue pill)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NeuIconButton(
                onClick = onClear,
                size = 52.dp,
                cornerRadius = 18.dp,
                color = palette.surfaceElevated,
            ) {
                ArahIcons.Close(color = palette.inkSecondary, size = 16.dp)
            }
            NeuSurface(
                modifier = Modifier.weight(1f).height(52.dp),
                cornerRadius = 18.dp,
                color = palette.accentBlue,
                elevation = 4.dp,
                onClick = onStart,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    ArahIcons.Navigate(color = Color.White, size = 18.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Mulai Navigasi",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun AmapTelemetryDock(
    state: NavUiState.Active,
    onStop: () -> Unit,
    onToggleSimulation: () -> Unit,
    onMediaKey: (Int) -> Unit,
) {
    val palette = ArahColors.current
    val remaining = state.snapshot?.remainingMeters ?: state.route.totalMeters
    val remainingSec = state.snapshot?.remainingSeconds ?: state.route.totalSeconds
    val (distNumber, distUnit) = splitDistance(remaining)
    val progressFraction = if (state.route.totalMeters > 0.0) {
        ((state.route.totalMeters - remaining) / state.route.totalMeters).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val progressPct = (progressFraction * 100f).roundToInt()

    val (badgeText, badgeBg, badgeFg) = when {
        state.simulating -> Triple("Simulasi 10 m/s", palette.accentAmber, palette.accentAmberText)
        state.rerouting -> Triple("Hitung Ulang", palette.accentBlueSoft, palette.accentBlueText)
        state.snapshot?.isOffRoute == true -> Triple("Keluar Rute", palette.accentCoralSoft, palette.accentCoralText)
        state.waitingForGps -> Triple("Menunggu GPS", palette.accentAmber, palette.accentAmberText)
        else -> Triple("GPS Aktif", palette.accentLime, palette.accentLimeText)
    }

    NeuSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 28.dp,
        color = palette.surface,
        elevation = 6.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = state.destination.name,
                    color = palette.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                NeuSignalBadge(text = badgeText, bg = badgeBg, fg = badgeFg)
            }

            // Progres bar cekung + %
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NeuProgressBar(
                    progress = progressFraction,
                    modifier = Modifier.weight(1f),
                    fillColor = if (state.simulating) palette.accentAmber else palette.accentBlue,
                )
                Text(
                    text = "$progressPct%",
                    color = palette.inkSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            // 3-stat telemetri
            NeuInsetWell(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TelemetryStat(value = "$distNumber $distUnit", label = "Sisa Jarak", modifier = Modifier.weight(1f))
                    TelemetryStat(
                        value = InstructionText.formatDuration(remainingSec),
                        label = "Sisa Waktu",
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        modifier = Modifier.weight(0.9f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                    ) {
                        ArahIcons.ModeIcon(mode = state.route.mode, color = palette.accentBlue, size = 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = state.route.mode.label,
                            color = palette.ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }

            state.status?.let { msg ->
                Text(
                    text = msg,
                    color = palette.accentCoral,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // Kontrol musik cepat (meneruskan langsung ke Spotify / YouTube Music meski Watch Media HUD aktif)
            NeuInsetWell(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ArahIcons.MusicNote(color = palette.accentBlue, size = 15.dp)
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "Musik",
                            color = palette.inkSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeuIconButton(
                            onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
                            size = 34.dp,
                            cornerRadius = 11.dp,
                        ) {
                            ArahIcons.SkipPrev(color = palette.ink, size = 14.dp)
                        }
                        NeuIconButton(
                            onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
                            size = 34.dp,
                            cornerRadius = 11.dp,
                            color = palette.accentBlueSoft,
                        ) {
                            ArahIcons.PlayPause(color = palette.accentBlueText, size = 15.dp)
                        }
                        NeuIconButton(
                            onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) },
                            size = 34.dp,
                            cornerRadius = 11.dp,
                        ) {
                            ArahIcons.SkipNext(color = palette.ink, size = 14.dp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NeuSurface(
                    modifier = Modifier.weight(1f).height(48.dp),
                    cornerRadius = 16.dp,
                    color = palette.accentCoralSoft,
                    elevation = 3.dp,
                    onClick = onStop,
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        ArahIcons.StopSquare(color = palette.accentCoralText, size = 14.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Akhiri",
                            color = palette.accentCoralText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
                if (DebugRouteSimulator.AVAILABLE) {
                    NeuSurface(
                        modifier = Modifier.weight(1.2f).height(48.dp),
                        cornerRadius = 16.dp,
                        color = if (state.simulating) palette.hudBg else palette.surfaceElevated,
                        elevation = 3.dp,
                        onClick = onToggleSimulation,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            if (state.simulating) {
                                ArahIcons.StopSquare(color = palette.accentAmber, size = 13.dp)
                            } else {
                                ArahIcons.Play(color = palette.accentBlue, size = 14.dp)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (state.simulating) "Stop Simulasi" else "Simulasi 10 m/s",
                                color = if (state.simulating) palette.hudInk else palette.ink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryStat(value: String, label: String, modifier: Modifier = Modifier) {
    val palette = ArahColors.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = value,
            color = palette.ink,
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            color = palette.inkMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun splitDistance(meters: Double): Pair<String, String> {
    val safe = meters.coerceAtLeast(0.0)
    return if (safe >= 1000.0) {
        val km = safe / 1000.0
        val num = if (km >= 10.0) "%.1f".format(km) else "%.2f".format(km)
        num to "km"
    } else {
        "${safe.roundToInt()}" to "m"
    }
}
