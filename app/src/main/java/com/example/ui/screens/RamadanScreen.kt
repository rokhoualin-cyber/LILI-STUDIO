package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.ChannelEntity
import com.example.data.local.VodItemEntity
import com.example.data.preferences.UserSettings
import com.example.data.remote.CityCoordinates
import com.example.data.remote.IslamicAndRamadanService
import com.example.data.remote.PrayerTimingsDay
import com.example.ui.components.ChannelRowItem
import com.example.ui.components.Lili3DOrbIcon
import com.example.ui.components.Lili3DPrismPanel
import com.example.ui.components.Lili3DStageBanner
import com.example.ui.components.LiliSectionHeader
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType
import kotlinx.coroutines.delay

@Composable
fun RamadanScreen(
    userSettings: UserSettings,
    allChannels: List<ChannelEntity>,
    allVod: List<VodItemEntity>,
    favoriteKeys: Set<String>,
    parentalLockedAdult: Boolean,
    isWideLayout: Boolean,
    onSelectCity: (CityCoordinates) -> Unit,
    onUpdateRamadanAlerts: (iftar: Boolean, suhoor: Boolean, prayer: Boolean) -> Unit,
    onOpenQuran: () -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavoriteChannel: (ChannelEntity) -> Unit
) {
    val palette = LiliTheme.colors
    val context = LocalContext.current
    val isTv = LocalLiliDeviceType.current == LiliDeviceType.ANDROID_TV
    val service = remember { IslamicAndRamadanService() }

    val cityCoords = remember(userSettings.selectedCity) {
        IslamicAndRamadanService.supportedCities.firstOrNull {
            it.city.equals(userSettings.selectedCity, ignoreCase = true)
        } ?: IslamicAndRamadanService.supportedCities.first()
    }

    var todayTimings by remember { mutableStateOf(IslamicAndRamadanService.computeAstronomicalFallback(cityCoords, 0)) }
    var imsakiyah by remember { mutableStateOf<List<PrayerTimingsDay>>(emptyList()) }
    var countdownPair by remember { mutableStateOf(IslamicAndRamadanService.computeRamadanCountdown(todayTimings)) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    fun ensureNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(cityCoords) {
        todayTimings = service.fetchPrayerTimes(cityCoords)
        imsakiyah = service.fetchRamadanImsakiyah(cityCoords)
    }

    LaunchedEffect(todayTimings) {
        while (true) {
            countdownPair = IslamicAndRamadanService.computeRamadanCountdown(todayTimings)
            delay(1000L)
        }
    }

    val ramadanKeywords = listOf("ramadan", "iqraa", "mbc", "quran", "coran", "islamic", "sunna", "makkah", "samira")
    val ramadanChannels = remember(allChannels) {
        allChannels.filter { ch ->
            val hay = "${ch.name} ${ch.category} ${ch.currentProgram}".lowercase()
            ramadanKeywords.any { hay.contains(it) }
        }
    }

    val ramadanDuas = remember {
        IslamicAndRamadanService.adhkarList.filter { it.id in setOf("d5", "d6", "d7") }
    }

    val padH = if (isTv) 40.dp else if (isWideLayout) 28.dp else 16.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = padH, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LiliSectionHeader(
                icon = Icons.Rounded.NightlightRound,
                title = "RAMADAN — فضاء رمضان المبارك",
                subtitle = "إمساكية رمضان حسب المدينة، مواقيت الإمساك والإفطار، العدّاد التنازلي، الأذكار والبرامج الرمضانية."
            )
        }

        item {
            CitySelectorRow(selectedCity = cityCoords, onSelectCity = onSelectCity)
        }

        // 3D Crescent Lantern Terrace Countdown Monument
        item {
            Lili3DStageBanner(
                backdropRes = R.drawable.bg3d_ramadan,
                shape = RoundedCornerShape(30.dp),
                accentTint = palette.primary,
                scrimStrength = 0.84f
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(if (isTv) 28.dp else 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Lili3DOrbIcon(icon = Icons.Rounded.NightlightRound, size = 56.dp, circular = true, accentColor = palette.primary)
                    Text(countdownPair.first, style = MaterialTheme.typography.titleMedium, color = palette.primarySoft)
                    Text(
                        text = countdownPair.second,
                        style = MaterialTheme.typography.displayLarge,
                        color = palette.primary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(
                            "الإمساك" to todayTimings.imsak,
                            "الفجر" to todayTimings.fajr,
                            "الإفطار" to todayTimings.maghrib,
                            "العشاء" to todayTimings.isha
                        ).forEach { (label, value) ->
                            Lili3DPrismPanel(
                                shape = RoundedCornerShape(18.dp),
                                accentColor = palette.primary,
                                elevation = 8.dp,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                    Text(value, style = MaterialTheme.typography.titleMedium, color = palette.primarySoft, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onOpenQuran,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.background),
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.MenuBook, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("فتح المصحف والتلاوات", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Notification controls
        item {
            Surface(
                color = palette.surfaceGlass,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = palette.primary)
                        Text("تنبيهات رمضان والصلوات", style = MaterialTheme.typography.titleMedium, color = palette.primary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("تنبيه موعد الإفطار", color = palette.primarySoft)
                        Switch(
                            checked = userSettings.ramadanIftarAlertEnabled,
                            onCheckedChange = {
                                if (it) ensureNotificationPermissionIfNeeded()
                                onUpdateRamadanAlerts(it, userSettings.ramadanSuhoorAlertEnabled, userSettings.prayerAlertsEnabled)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = palette.primary, checkedThumbColor = palette.background)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("تنبيه الإمساك والسحور", color = palette.primarySoft)
                        Switch(
                            checked = userSettings.ramadanSuhoorAlertEnabled,
                            onCheckedChange = {
                                if (it) ensureNotificationPermissionIfNeeded()
                                onUpdateRamadanAlerts(userSettings.ramadanIftarAlertEnabled, it, userSettings.prayerAlertsEnabled)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = palette.primary, checkedThumbColor = palette.background)
                        )
                    }
                }
            }
        }

        // Ramadan Duas
        item {
            Text("أدعية وأذكار رمضان", style = MaterialTheme.typography.titleLarge, color = palette.primary)
        }
        items(ramadanDuas, key = { it.id }) { dua ->
            Surface(
                color = palette.surfaceGlass,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.9.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(dua.category, style = MaterialTheme.typography.labelMedium, color = palette.primary)
                    Text(dua.arabicText, fontSize = 18.sp, lineHeight = 28.sp, color = palette.primarySoft, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
                    Text(dua.frenchMeaning, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
            }
        }

        // Ramadan TV Programs
        if (ramadanChannels.isNotEmpty()) {
            item {
                Text("قنوات وبرامج رمضان في اشتراكاتك (${ramadanChannels.size})", style = MaterialTheme.typography.titleLarge, color = palette.primary)
            }
            items(ramadanChannels, key = { it.id }) { ch ->
                ChannelRowItem(
                    channel = ch,
                    isFavorite = favoriteKeys.contains("CH_${ch.id}"),
                    isLocked = parentalLockedAdult && ch.isAdult,
                    onPlay = { onPlayChannel(ch) },
                    onToggleFavorite = { onToggleFavoriteChannel(ch) }
                )
            }
        }

        // Imsakiyah Table
        item {
            Text("إمساكية رمضان — ${cityCoords.labelAr}", style = MaterialTheme.typography.titleLarge, color = palette.primary)
        }
        items(imsakiyah.take(30), key = { "${it.hijriLabel}_${it.dateLabel}" }) { day ->
            Surface(
                color = palette.surfaceGlass,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.6.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(day.hijriLabel, color = palette.primary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f))
                    Text("إمساك ${day.imsak}", color = palette.primarySoft, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    Text("فجر ${day.fajr}", color = palette.textSecondary, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    Text("إفطار ${day.maghrib}", color = palette.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
