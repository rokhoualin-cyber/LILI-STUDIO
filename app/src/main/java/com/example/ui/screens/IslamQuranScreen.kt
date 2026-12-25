package com.example.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.remote.CityCoordinates
import com.example.data.remote.IslamicAndRamadanService
import com.example.data.remote.PrayerTimingsDay
import com.example.data.remote.QuranAyah
import com.example.data.remote.SurahSummary
import com.example.ui.components.Lili3DOrbIcon
import com.example.ui.components.Lili3DPrismPanel
import com.example.ui.components.Lili3DStageBanner
import com.example.ui.components.LiliSearchField
import com.example.ui.components.LiliSectionHeader
import com.example.ui.components.liliFocusableCard
import com.example.ui.player.LiliAudioPlayerController
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun IslamQuranScreen(
    selectedCityName: String,
    audioController: LiliAudioPlayerController,
    isWideLayout: Boolean,
    onSelectCity: (CityCoordinates) -> Unit
) {
    val palette = LiliTheme.colors
    val context = LocalContext.current
    val isTv = LocalLiliDeviceType.current == LiliDeviceType.ANDROID_TV
    val scope = rememberCoroutineScope()
    val service = remember { IslamicAndRamadanService() }
    val audioState by audioController.state.collectAsStateWithLifecycle()

    val subTabs = listOf("القرآن الكريم", "مواقيت الصلاة", "الأذكار", "اتجاه القبلة")
    var selectedSubTab by remember { mutableIntStateOf(0) }

    var surahSearch by remember { mutableStateOf("") }
    var selectedSurah by remember { mutableStateOf(IslamicAndRamadanService.all114Surahs.first()) }
    var selectedReciter by remember { mutableStateOf(IslamicAndRamadanService.reciters.first()) }
    var ayahs by remember { mutableStateOf<List<QuranAyah>>(emptyList()) }
    var isLoadingSurah by remember { mutableStateOf(false) }
    var surahError by remember { mutableStateOf<String?>(null) }
    var selectedAyahNumber by remember { mutableIntStateOf(1) }

    val cityCoords = remember(selectedCityName) {
        IslamicAndRamadanService.supportedCities.firstOrNull {
            it.city.equals(selectedCityName, ignoreCase = true)
        } ?: IslamicAndRamadanService.supportedCities.first()
    }
    var prayerTimings by remember { mutableStateOf<PrayerTimingsDay?>(null) }
    val tasbihCounts = remember { mutableStateMapOf<String, Int>() }

    LaunchedEffect(selectedSurah.number) {
        isLoadingSurah = true
        surahError = null
        selectedAyahNumber = 1
        service.fetchSurahAyahs(selectedSurah.number)
            .onSuccess { ayahs = it }
            .onFailure {
                ayahs = emptyList()
                surahError = "تعذّر تحميل نص السورة بدون إنترنت. يمكنك الاستماع للتلاوة أو إعادة المحاولة عند توفر الاتصال."
            }
        isLoadingSurah = false
    }

    LaunchedEffect(cityCoords) {
        prayerTimings = service.fetchPrayerTimes(cityCoords)
    }

    val filteredSurahs = remember(surahSearch) {
        if (surahSearch.isBlank()) IslamicAndRamadanService.all114Surahs
        else IslamicAndRamadanService.all114Surahs.filter { s ->
            s.arabicName.contains(surahSearch) ||
                s.frenchName.contains(surahSearch, ignoreCase = true) ||
                s.number.toString() == surahSearch.trim()
        }
    }

    val padH = if (isTv) 40.dp else if (isWideLayout) 28.dp else 16.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = padH, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Lili3DStageBanner(
                backdropRes = R.drawable.bg3d_islam,
                shape = RoundedCornerShape(28.dp),
                accentTint = palette.primary,
                scrimStrength = 0.84f
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(if (isTv) 24.dp else 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Lili3DOrbIcon(icon = Icons.Rounded.Mosque, size = if (isTv) 54.dp else 46.dp, accentColor = palette.primary)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "ISLAM / CORAN — المركز الإسلامي",
                            style = if (isTv) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
                            color = palette.primarySoft,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "القرآن الكريم كاملًا (114 سورة)، التلاوات الصوتية، مواقيت الصلاة، الأذكار واتجاه القبلة.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                    Surface(
                        color = palette.primary.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(0.9.dp, palette.primary.copy(alpha = 0.6f))
                    ) {
                        Text("114", style = MaterialTheme.typography.labelLarge, color = palette.primarySoft, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(subTabs.indices.toList()) { idx ->
                    val selected = idx == selectedSubTab
                    Surface(
                        color = if (selected) palette.primary else palette.surfaceGlass,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.liliFocusableCard(
                            shape = RoundedCornerShape(12.dp),
                            onClick = { selectedSubTab = idx }
                        )
                    ) {
                        Text(
                            text = subTabs[idx],
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) palette.background else palette.primarySoft,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        when (selectedSubTab) {
            // 1. Quran Reader + Audio
            0 -> {
                item {
                    // Reciter & Playback Bar
                    Surface(
                        color = palette.surface.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "سورة ${selectedSurah.arabicName} (${selectedSurah.frenchName})",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = palette.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "القارئ: ${selectedReciter.name} • ${selectedSurah.ayahCount} آية • ${selectedSurah.revelationType}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.primarySoft
                                    )
                                }
                                val isCurrentSurahPlaying = audioState.streamUrl == selectedReciter.audioUrlForSurah(selectedSurah.number) && audioState.isPlaying
                                Button(
                                    onClick = {
                                        val url = selectedReciter.audioUrlForSurah(selectedSurah.number)
                                        if (audioState.streamUrl == url && audioState.streamUrl.isNotBlank()) {
                                            audioController.togglePlayPause()
                                        } else {
                                            audioController.playAudio(
                                                title = "سورة ${selectedSurah.arabicName}",
                                                subtitle = selectedReciter.name,
                                                streamUrl = url,
                                                isLive = false
                                            )
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.background),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isCurrentSurahPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isCurrentSurahPlaying) "إيقاف" else "استماع", fontWeight = FontWeight.Bold)
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(IslamicAndRamadanService.reciters, key = { it.id }) { reciter ->
                                    val active = reciter.id == selectedReciter.id
                                    Surface(
                                        color = if (active) palette.secondary.copy(alpha = 0.35f) else palette.surfaceGlass,
                                        shape = RoundedCornerShape(99.dp),
                                        border = BorderStroke(1.dp, if (active) palette.secondaryLight else palette.borderSubtle),
                                        modifier = Modifier.liliFocusableCard(
                                            shape = RoundedCornerShape(99.dp),
                                            onClick = { selectedReciter = reciter }
                                        )
                                    ) {
                                        Text(
                                            text = reciter.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.primarySoft,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    LiliSearchField(
                        query = surahSearch,
                        onQueryChange = { surahSearch = it },
                        placeholder = "ابحث عن سورة بالاسم أو الرقم (1 - 114)...",
                        testTag = "quran_search_field"
                    )
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filteredSurahs, key = { it.number }) { surah ->
                            val active = surah.number == selectedSurah.number
                            Surface(
                                color = if (active) palette.primary else palette.surfaceGlass,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.liliFocusableCard(
                                    shape = RoundedCornerShape(12.dp),
                                    onClick = { selectedSurah = surah }
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "${surah.number}. ${surah.arabicName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (active) palette.background else palette.primarySoft,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = surah.frenchName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) palette.background.copy(alpha = 0.8f) else palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                if (ayahs.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("اختيار الآية (${ayahs.size})", style = MaterialTheme.typography.labelLarge, color = palette.primary)
                            LazyRow(
                                modifier = Modifier.weight(1f).padding(start = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(ayahs, key = { it.numberInSurah }) { a ->
                                    val active = a.numberInSurah == selectedAyahNumber
                                    Surface(
                                        color = if (active) palette.primary else palette.surfaceGlass,
                                        shape = CircleShape,
                                        modifier = Modifier.liliFocusableCard(
                                            shape = CircleShape,
                                            onClick = { selectedAyahNumber = a.numberInSurah }
                                        )
                                    ) {
                                        Text(
                                            text = "${a.numberInSurah}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) palette.background else palette.primarySoft,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isLoadingSurah) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = palette.primary, modifier = Modifier.size(22.dp))
                            Text("جاري تحميل السورة...", color = palette.primarySoft)
                        }
                    }
                } else if (surahError != null) {
                    item {
                        Surface(
                            color = palette.surfaceGlass,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(surahError.orEmpty(), color = palette.textSecondary)
                                OutlinedButton(onClick = {
                                    scope.launch {
                                        isLoadingSurah = true
                                        service.fetchSurahAyahs(selectedSurah.number).onSuccess {
                                            ayahs = it
                                            surahError = null
                                        }
                                        isLoadingSurah = false
                                    }
                                }) {
                                    Text("إعادة المحاولة", color = palette.primary)
                                }
                            }
                        }
                    }
                } else {
                    val orderedAyahs = ayahs.drop((selectedAyahNumber - 1).coerceAtLeast(0))
                    items(orderedAyahs, key = { "ayah_${selectedSurah.number}_${it.numberInSurah}" }) { ayah ->
                        Surface(
                            color = if (ayah.numberInSurah == selectedAyahNumber) palette.primary.copy(alpha = 0.14f) else palette.surfaceGlass,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                0.9.dp,
                                if (ayah.numberInSurah == selectedAyahNumber) palette.primary else palette.borderSubtle
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = ayah.arabicText,
                                    color = palette.primarySoft,
                                    fontSize = 21.sp,
                                    lineHeight = 34.sp,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "سورة ${selectedSurah.arabicName} • الآية ${ayah.numberInSurah}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary
                                )
                            }
                        }
                    }
                }
            }

            // 2. Prayer Times
            1 -> {
                item {
                    CitySelectorRow(selectedCity = cityCoords, onSelectCity = onSelectCity)
                }
                prayerTimings?.let { t ->
                    item {
                        PrayerTimesCard(cityLabel = cityCoords.labelAr, timings = t)
                    }
                }
            }

            // 3. Adhkar
            2 -> {
                items(IslamicAndRamadanService.adhkarList, key = { it.id }) { dhikr ->
                    val count = tasbihCounts[dhikr.id] ?: 0
                    Surface(
                        color = palette.surfaceGlass,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .liliFocusableCard(
                                shape = RoundedCornerShape(16.dp),
                                onClick = { tasbihCounts[dhikr.id] = (count + 1) % (dhikr.targetCount + 1) }
                            )
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(dhikr.category, style = MaterialTheme.typography.labelMedium, color = palette.primary)
                                Text("$count / ${dhikr.targetCount}", style = MaterialTheme.typography.labelLarge, color = palette.primary, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = dhikr.arabicText,
                                fontSize = 19.sp,
                                lineHeight = 30.sp,
                                color = palette.primarySoft,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(dhikr.frenchMeaning, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                    }
                }
            }

            // 4. Qibla Compass
            3 -> {
                item {
                    CitySelectorRow(selectedCity = cityCoords, onSelectCity = onSelectCity)
                }
                item {
                    QiblaCompassCard(context = context, city = cityCoords)
                }
            }
        }
    }
}

@Composable
fun CitySelectorRow(
    selectedCity: CityCoordinates,
    onSelectCity: (CityCoordinates) -> Unit
) {
    val palette = LiliTheme.colors
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(IslamicAndRamadanService.supportedCities, key = { it.city }) { c ->
            val active = c.city.equals(selectedCity.city, ignoreCase = true)
            Surface(
                color = if (active) palette.primary else palette.surfaceGlass,
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier.liliFocusableCard(
                    shape = RoundedCornerShape(99.dp),
                    onClick = { onSelectCity(c) }
                )
            ) {
                Text(
                    text = c.labelAr,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (active) palette.background else palette.primarySoft,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
fun PrayerTimesCard(cityLabel: String, timings: PrayerTimingsDay) {
    val palette = LiliTheme.colors
    Lili3DStageBanner(
        backdropRes = R.drawable.bg3d_islam,
        shape = RoundedCornerShape(26.dp),
        accentTint = palette.primary,
        scrimStrength = 0.88f
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(cityLabel, style = MaterialTheme.typography.headlineSmall, color = palette.primarySoft, fontWeight = FontWeight.Bold)
                    Text("${timings.dateLabel} • ${timings.hijriLabel}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
                Lili3DOrbIcon(icon = Icons.Rounded.Mosque, size = 44.dp, accentColor = palette.primary)
            }
            val mainFive = listOf(
                "الفجر" to timings.fajr,
                "الظهر" to timings.dhuhr,
                "العصر" to timings.asr,
                "المغرب" to timings.maghrib,
                "العشاء" to timings.isha
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(mainFive) { (name, time) ->
                    Lili3DPrismPanel(
                        shape = RoundedCornerShape(20.dp),
                        accentColor = palette.primary,
                        elevation = 8.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(name, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                            Text(time, style = MaterialTheme.typography.titleLarge, color = palette.primarySoft, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("الإمساك: ${timings.imsak}", style = MaterialTheme.typography.labelLarge, color = palette.primary)
                Text("الشروق: ${timings.sunrise}", style = MaterialTheme.typography.labelLarge, color = palette.primarySoft)
            }
            Text(
                text = if (timings.fromNetwork) "المصدر: مواقيت AlAdhan المحدّثة" else "المصدر: حساب فلكي محلي دقيق (وضع عدم الاتصال)",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun QiblaCompassCard(context: Context, city: CityCoordinates) {
    val palette = LiliTheme.colors
    val qiblaBearing = remember(city) {
        IslamicAndRamadanService.computeQiblaBearingDegrees(city.latitude, city.longitude).toFloat()
    }
    var deviceAzimuth by remember { mutableFloatStateOf(0f) }
    var sensorAvailable by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        sensorAvailable = rotationSensor != null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rotMat = FloatArray(9)
                val orientation = FloatArray(3)
                SensorManager.getRotationMatrixFromVector(rotMat, event.values)
                SensorManager.getOrientation(rotMat, orientation)
                val deg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                deviceAzimuth = deg
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (rotationSensor != null) {
            sm.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            if (rotationSensor != null) sm.unregisterListener(listener)
        }
    }

    val needleAngle = (qiblaBearing - deviceAzimuth + 360f) % 360f

    Surface(
        color = palette.surfaceGlass,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Rounded.Explore, contentDescription = null, tint = palette.primary, modifier = Modifier.size(32.dp))
            Text("اتجاه القبلة — ${city.labelAr}", style = MaterialTheme.typography.titleLarge, color = palette.primary)
            Text(
                text = "الزاوية الدقيقة نحو الكعبة المشرفة: ${qiblaBearing.roundToInt()}° من الشمال الجغرافي",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.primarySoft,
                textAlign = TextAlign.Center
            )

            Box(modifier = Modifier.size(180.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(color = palette.borderSubtle, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f))
                    rotate(degrees = needleAngle) {
                        drawLine(
                            color = palette.primary,
                            start = Offset(size.width / 2f, size.height / 2f),
                            end = Offset(size.width / 2f, 18f),
                            strokeWidth = 10f,
                            cap = StrokeCap.Round
                        )
                    }
                }
                Text("القبلة", color = palette.primary, fontWeight = FontWeight.Bold)
            }

            Text(
                text = if (sensorAvailable) "بوصلة الجهاز مفعّلة — وجّه السهم الذهبي للأمام." else "جهاز التلفاز لا يحتوي على مستشعر بوصلة؛ اعتمد زاوية ${qiblaBearing.roundToInt()}° شرقًا من الشمال.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
