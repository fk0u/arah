package tech.kousozo.arah.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.kousozo.arah.domain.ManeuverKind
import tech.kousozo.arah.notify.Notifier

private const val MI_FITNESS_PACKAGE = "com.xiaomi.wearable"

@Composable
fun SetupScreen(
    readiness: DeviceReadiness,
    planner: PlannerState,
    onBack: () -> Unit,
    onRequestPermissions: () -> Unit,
    onArrowsChange: (Boolean) -> Unit,
    onEarlyAlertsChange: (Boolean) -> Unit,
    onWatchHudChange: (Boolean) -> Unit,
    onLiveUpdatesChange: (Boolean) -> Unit,
    onWatchMediaHudChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = ArahColors.current

    Column(
        modifier
            .fillMaxSize()
            .background(palette.canvas)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header neumorphism dengan tombol kembali pahatan + judul terpusat
        Box(Modifier.fillMaxWidth()) {
            NeuIconButton(
                onClick = onBack,
                size = 46.dp,
                cornerRadius = 16.dp,
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                ArahIcons.Back(color = palette.ink, size = 20.dp)
            }
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Setup Jam",
                    color = palette.ink,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp,
                )
                Text(
                    text = "REDMI Watch 6 Active",
                    color = palette.inkMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            NeuIconButton(
                onClick = { sendTest(context, planner.arrows, planner.watchHud) },
                size = 46.dp,
                cornerRadius = 16.dp,
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                ArahIcons.Bell(color = palette.accentBlue, size = 19.dp)
            }
        }

        // Baris status sistem dengan ikon vektor (tanpa emoji)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            NeuSignalBadge(
                text = if (readiness.location) "Lokasi Aktif" else "Lokasi Belum",
                bg = if (readiness.location) palette.accentLime else palette.accentCoralSoft,
                fg = if (readiness.location) palette.accentLimeText else palette.accentCoralText,
                leading = {
                    if (readiness.location) {
                        ArahIcons.Check(palette.accentLimeText, 12.dp)
                    } else {
                        ArahIcons.Alert(palette.accentCoralText, 12.dp)
                    }
                },
            )
            NeuSignalBadge(
                text = if (readiness.notifications) "Notifikasi Aktif" else "Notifikasi Belum",
                bg = if (readiness.notifications) palette.accentLime else palette.accentCoralSoft,
                fg = if (readiness.notifications) palette.accentLimeText else palette.accentCoralText,
                leading = {
                    if (readiness.notifications) {
                        ArahIcons.Check(palette.accentLimeText, 12.dp)
                    } else {
                        ArahIcons.Alert(palette.accentCoralText, 12.dp)
                    }
                },
            )
            NeuSignalBadge(
                text = if (readiness.batteryUnrestricted) "Baterai Bebas" else "Baterai Dibatasi",
                bg = if (readiness.batteryUnrestricted) palette.accentBlueSoft else palette.accentAmber,
                fg = if (readiness.batteryUnrestricted) palette.accentBlueText else palette.accentAmberText,
            )
        }

        // Kartu Hero: Tes Notifikasi ke Jam
        NeuSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 26.dp,
            color = palette.surfaceElevated,
            elevation = 5.dp,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.accentBlueSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            ArahIcons.Watch(color = palette.accentBlue, size = 20.dp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Tes Koneksi Jam",
                                color = palette.ink,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "Verifikasi getar & teks belokan",
                                color = palette.inkMuted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
                Text(
                    text = "Tekan tombol di bawah lalu kunci layar HP. Jam harus bergetar dan menampilkan contoh instruksi dalam beberapa detik.",
                    color = palette.inkSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                NeuSurface(
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    cornerRadius = 16.dp,
                    color = palette.accentBlue,
                    elevation = 4.dp,
                    onClick = { sendTest(context, planner.arrows, planner.watchHud) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        ArahIcons.Bell(color = Color.White, size = 18.dp)
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = "Kirim Notifikasi Tes",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }

        // Preferensi Tampilan di Jam (memakai NeuPillToggle custom)
        NeuSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 26.dp,
            color = palette.surface,
            elevation = 5.dp,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Tampilan di Jam",
                    color = palette.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                NeuToggleRow(
                    title = "Simbol panah belokan",
                    subtitle = "Matikan kalau karakter panah tampil sebagai kotak di jam.",
                    checked = planner.arrows,
                    onChange = onArrowsChange,
                )
                NeuToggleRow(
                    title = "Peringatan awal",
                    subtitle = "Kirim 2 notifikasi per belokan (sebelum & saat belok).",
                    checked = planner.earlyAlerts,
                    onChange = onEarlyAlertsChange,
                )
                NeuToggleRow(
                    title = "Live HUD di Widget Musik Jam",
                    subtitle = "Tampilkan jarak belokan real-time tiap ~1,5 dtk di layar Musik jam tanpa getar. Tombol Play/Next/Prev tetap mengontrol musik HP.",
                    checked = planner.watchMediaHud,
                    onChange = onWatchMediaHudChange,
                )
                NeuToggleRow(
                    title = "Mini-HUD progres di jam",
                    subtitle = "Tampilkan bar progres [====----] % + sisa jarak & ETA di notifikasi jam.",
                    checked = planner.watchHud,
                    onChange = onWatchHudChange,
                )
                NeuToggleRow(
                    title = "Update berkala jalan lurus",
                    subtitle = "Kirim status jarak tiap ~400 m (min 30 dtk) di jalan lurus panjang.",
                    checked = planner.liveUpdates,
                    onChange = onLiveUpdatesChange,
                )
            }
        }

        // Panduan Langkah 1-4
        SetupStepCard(
            number = 1,
            title = "Izin lokasi & notifikasi",
            body = "Pastikan izin lokasi dan notifikasi Arah aktif agar setiap belokan diteruskan ke jam.",
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!readiness.location || !readiness.notifications) {
                    NeuActionPill(
                        text = "Izinkan sekarang",
                        bg = palette.accentBlue,
                        fg = Color.White,
                        onClick = onRequestPermissions,
                    )
                }
                NeuActionPill(
                    text = "Setelan notifikasi Arah",
                    bg = palette.surfaceElevated,
                    fg = palette.ink,
                    onClick = { openAppNotificationSettings(context) },
                )
            }
        }

        SetupStepCard(
            number = 2,
            title = "Aktifkan Arah di Mi Fitness",
            body = "Buka Mi Fitness → REDMI Watch 6 Active → Notifikasi aplikasi → nyalakan, lalu aktifkan Arah di daftar aplikasi.",
        ) {
            NeuActionPill(
                text = "Buka Mi Fitness",
                bg = palette.accentBlueSoft,
                fg = palette.accentBlueText,
                onClick = { openMiFitness(context) },
            )
        }

        SetupStepCard(
            number = 3,
            title = "Jangan batasi baterai (HyperOS/MIUI)",
            body = "Atur Penghemat baterai → Tanpa batasan dan nyalakan Mulai otomatis untuk Arah serta Mi Fitness.",
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NeuActionPill(
                    text = "Optimasi baterai",
                    bg = palette.surfaceElevated,
                    fg = palette.ink,
                    onClick = { openBatterySettings(context) },
                )
                NeuActionPill(
                    text = "Info Arah",
                    bg = palette.surfaceElevated,
                    fg = palette.ink,
                    onClick = { openAppDetails(context, context.packageName) },
                )
                NeuActionPill(
                    text = "Info Mi Fitness",
                    bg = palette.surfaceElevated,
                    fg = palette.ink,
                    onClick = { openAppDetails(context, MI_FITNESS_PACKAGE) },
                )
            }
        }

        SetupStepCard(
            number = 4,
            title = "Layar HP saat berkendara",
            body = "Banyak versi Mi Fitness hanya meneruskan notifikasi saat layar HP terkunci. Nyalakan opsi teruskan saat layar menyala kalau ada, atau kunci layar setelah navigasi dimulai.",
        )

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SetupStepCard(
    number: Int,
    title: String,
    body: String,
    actions: (@Composable () -> Unit)? = null,
) {
    val palette = ArahColors.current
    NeuSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 24.dp,
        color = palette.surface,
        elevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NeuInsetWell(
                    modifier = Modifier.size(30.dp),
                    cornerRadius = 11.dp,
                ) {
                    Text(
                        text = "$number",
                        color = palette.accentBlue,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = title,
                    color = palette.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = body,
                color = palette.inkSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            actions?.invoke()
        }
    }
}

@Composable
private fun NeuActionPill(
    text: String,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
) {
    NeuSurface(
        cornerRadius = 14.dp,
        color = bg,
        elevation = 3.dp,
        onClick = onClick,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun NeuToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val palette = ArahColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = palette.ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                color = palette.inkMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        NeuPillToggle(checked = checked, onCheckedChange = onChange)
    }
}

private fun sendTest(context: Context, arrows: Boolean, watchHud: Boolean) {
    val title = if (arrows) "← Belok kiri · 200 m" else "Belok kiri · 200 m"
    val body = if (watchHud) {
        "Jl. Juanda · Tes dari Arah\n[====----] 50% · 2.4 km · 6 mnt"
    } else {
        "Jl. Juanda · Tes dari Arah"
    }
    val ok = Notifier(context).postTurn(title, body, ManeuverKind.LEFT)
    val message = if (ok) "Notifikasi tes terkirim. Cek jam kamu." else "Gagal: izin notifikasi Arah belum aktif"
    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
}

private fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    launch(context, intent) { openAppDetails(context, context.packageName) }
}

private fun openBatterySettings(context: Context) {
    launch(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) {
        openAppDetails(context, context.packageName)
    }
}

private fun openAppDetails(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
    launch(context, intent) { Toast.makeText(context, "Setelan tidak bisa dibuka", Toast.LENGTH_SHORT).show() }
}

private fun openMiFitness(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(MI_FITNESS_PACKAGE)
    if (intent == null) {
        Toast.makeText(context, "Mi Fitness tidak ditemukan di HP ini", Toast.LENGTH_SHORT).show()
        return
    }
    launch(context, intent) { Toast.makeText(context, "Mi Fitness tidak bisa dibuka", Toast.LENGTH_SHORT).show() }
}

private inline fun launch(context: Context, intent: Intent, onFail: () -> Unit) {
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        onFail()
    } catch (e: SecurityException) {
        onFail()
    }
}
