package com.example.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Expense
import com.example.data.model.UiState
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ThemeMode
import com.example.notifications.DailyReminderScheduler
import com.example.security.BiometricLockHelper
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.ExpenseDashboardState
import com.example.util.Formatters
import com.example.util.ReportExporter

@Composable
fun SettingsScreen(
    state: ExpenseDashboardState,
    appPreferences: AppPreferences,
    userDisplayName: String?,
    userEmail: String?,
    onUpdateDisplayName: (String) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onUpdateReminder: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    onOpenWalletManager: () -> Unit,
    onOpenCustomCategories: () -> Unit,
    onOpenFavoriteTemplates: () -> Unit,
    onNotify: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showEditNameDialog by remember { mutableStateOf(false) }
    val biometricSupported = remember(context) { BiometricLockHelper.canAuthenticate(context) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                DailyReminderScheduler.scheduleDailyReminder(context, appPreferences.reminderHour, appPreferences.reminderMinute)
                onUpdateReminder(true, appPreferences.reminderHour, appPreferences.reminderMinute)
                onNotify("Pengingat harian diaktifkan (${Formatters.formatClockTime(appPreferences.reminderHour, appPreferences.reminderMinute)}).")
            } else {
                onUpdateReminder(false, appPreferences.reminderHour, appPreferences.reminderMinute)
                onNotify("Izin notifikasi ditolak. Aktifkan di Pengaturan sistem.")
            }
        }
    )

    val allExpenses: List<Expense> = (state.expensesState as? UiState.Success)?.data.orEmpty()

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "settings_header") {
                Text("Pengaturan & Akun", style = MaterialTheme.typography.headlineSmall)
            }

            // 1. Account Card
            item(key = "account_settings_card") {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("account_settings_card"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(userDisplayName?.takeIf { it.isNotBlank() } ?: "Pengguna Google", style = MaterialTheme.typography.titleMedium)
                                if (!userEmail.isNullOrBlank()) {
                                    Text(userEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { showEditNameDialog = true }, modifier = Modifier.testTag("edit_profile_name_button")) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Ubah nama tampilan")
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(50), color = MintSuccess.copy(alpha = 0.14f)) {
                                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = MintSuccess, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Sinkronisasi Cloud Aktif", style = MaterialTheme.typography.labelSmall, color = MintSuccess, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Text("${allExpenses.size} catatan tersimpan", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.action_sign_out))
                        }
                    }
                }
            }

            // 2. Finance Management Shortcuts & Biometric Security
            item(key = "tools_security_card") {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("tools_security_card"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Keamanan & Kelola Data", style = MaterialTheme.typography.titleMedium)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Kunci Biometrik / PIN", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = if (biometricSupported) "Minta sidik jari atau kunci layar saat membuka aplikasi" else "Kunci perangkat belum diatur di sistem",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = appPreferences.biometricLockEnabled,
                                enabled = biometricSupported || appPreferences.biometricLockEnabled,
                                onCheckedChange = onToggleBiometricLock,
                                modifier = Modifier.testTag("biometric_lock_switch")
                            )
                        }

                        HorizontalDivider()

                        SettingsShortcutRow(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = "Dompet & Sumber Dana",
                            subtitle = "${state.walletBalances.size} sumber dana aktif",
                            onClick = onOpenWalletManager,
                            testTag = "settings_wallets_row"
                        )
                        SettingsShortcutRow(
                            icon = Icons.Rounded.Category,
                            title = "Kategori Kustom",
                            subtitle = "${state.customCategories.size} kategori buatan sendiri",
                            onClick = onOpenCustomCategories,
                            testTag = "settings_custom_categories_row"
                        )
                        SettingsShortcutRow(
                            icon = Icons.Rounded.Star,
                            title = "Template Favorit 1-Tap",
                            subtitle = "${state.favorites.size} template tersimpan",
                            onClick = onOpenFavoriteTemplates,
                            testTag = "settings_favorites_row"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Widgets, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Widget Layar Utama", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text("Tekan lama layar beranda > Widget > pilih CatatUang untuk lihat total hari ini & tombol + Catat.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // 3. Theme & Wallpaper Colors
            item(key = "theme_settings_card") {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("theme_settings_card"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Tampilan & Tema", style = MaterialTheme.typography.titleMedium)
                                Text("Pilih mode gelap, terang, atau ikuti sistem", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                val icon = when (mode) {
                                    ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                    ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                    ThemeMode.DARK -> Icons.Rounded.DarkMode
                                }
                                FilterChip(
                                    selected = appPreferences.themeMode == mode,
                                    onClick = { onSelectThemeMode(mode) },
                                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.weight(1f).testTag("theme_mode_${mode.name.lowercase()}")
                                )
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.ColorLens, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Warna Dinamis Wallpaper", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "Menyesuaikan palet warna dari wallpaper perangkat" else "Didukung penuh pada Android 12 ke atas",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(checked = appPreferences.dynamicColor, onCheckedChange = onToggleDynamicColor, modifier = Modifier.testTag("dynamic_color_switch"))
                        }
                    }
                }
            }

            // 4. Daily Reminder
            item(key = "daily_reminder_card") {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("daily_reminder_card"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Pengingat Catat Harian", style = MaterialTheme.typography.titleMedium)
                                    Text("Notifikasi rutin pukul ${Formatters.formatClockTime(appPreferences.reminderHour, appPreferences.reminderMinute)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Switch(
                                checked = appPreferences.reminderEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !DailyReminderScheduler.hasNotificationPermission(context)) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            DailyReminderScheduler.scheduleDailyReminder(context, appPreferences.reminderHour, appPreferences.reminderMinute)
                                            onUpdateReminder(true, appPreferences.reminderHour, appPreferences.reminderMinute)
                                            onNotify("Pengingat harian aktif pukul ${Formatters.formatClockTime(appPreferences.reminderHour, appPreferences.reminderMinute)}.")
                                        }
                                    } else {
                                        DailyReminderScheduler.cancelDailyReminder(context)
                                        onUpdateReminder(false, appPreferences.reminderHour, appPreferences.reminderMinute)
                                        onNotify("Pengingat harian dinonaktifkan.")
                                    }
                                },
                                modifier = Modifier.testTag("daily_reminder_switch")
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            onUpdateReminder(appPreferences.reminderEnabled, hour, minute)
                                            if (appPreferences.reminderEnabled) DailyReminderScheduler.scheduleDailyReminder(context, hour, minute)
                                            onNotify("Jam pengingat diubah ke ${Formatters.formatClockTime(hour, minute)}.")
                                        },
                                        appPreferences.reminderHour,
                                        appPreferences.reminderMinute,
                                        true
                                    ).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("pick_reminder_time_button")
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ubah Jam (${Formatters.formatClockTime(appPreferences.reminderHour, appPreferences.reminderMinute)})")
                            }
                            TextButton(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !DailyReminderScheduler.hasNotificationPermission(context)) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        val sent = DailyReminderScheduler.showReminderNotification(context)
                                        onNotify(if (sent) "Notifikasi percobaan dikirim." else "Izin notifikasi belum aktif.")
                                    }
                                },
                                modifier = Modifier.testTag("test_reminder_button")
                            ) { Text("Tes") }
                        }
                    }
                }
            }

            // 5. Full Export Card
            item(key = "backup_export_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("Ekspor Semua Data", style = MaterialTheme.typography.titleMedium)
                        Text("Simpan seluruh riwayat (${allExpenses.size} transaksi) ke CSV atau PDF.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (allExpenses.isEmpty()) onNotify("Belum ada transaksi untuk diekspor.")
                                    else runCatching {
                                        val file = ReportExporter.exportCsvToCache(
                                            context = context,
                                            expenses = allExpenses,
                                            filePrefix = "catatuang_semua",
                                            customCategories = state.customCategories,
                                            walletNamesById = state.walletNamesById
                                        )
                                        ReportExporter.shareFile(context, file, "text/csv", "Ekspor Semua Transaksi (CSV)")
                                    }.onFailure { onNotify("Gagal mengekspor CSV.") }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("CSV")
                            }
                            Button(
                                onClick = {
                                    if (allExpenses.isEmpty()) onNotify("Belum ada transaksi untuk diekspor.")
                                    else runCatching {
                                        val file = ReportExporter.exportPdfToCache(
                                            context = context,
                                            expenses = allExpenses,
                                            periodLabel = "Semua Riwayat",
                                            totalAmount = allExpenses.sumOf { it.amount },
                                            filePrefix = "catatuang_semua",
                                            customCategories = state.customCategories,
                                            walletNamesById = state.walletNamesById
                                        )
                                        ReportExporter.shareFile(context, file, "application/pdf", "Ekspor Semua Transaksi (PDF)")
                                    }.onFailure { onNotify("Gagal mengekspor PDF.") }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("PDF")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditNameDialog) {
        var nameInput by remember(userDisplayName) { mutableStateOf(userDisplayName.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Ubah Nama Tampilan") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { if (it.length <= 50) nameInput = it },
                    label = { Text("Nama tampilan") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val cleaned = nameInput.trim()
                    if (cleaned.isNotEmpty()) onUpdateDisplayName(cleaned)
                    showEditNameDialog = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showEditNameDialog = false }) { Text("Batal") } }
        )
    }
}

@Composable
private fun SettingsShortcutRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
