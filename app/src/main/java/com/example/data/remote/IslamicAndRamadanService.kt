package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

data class SurahSummary(
    val number: Int,
    val arabicName: String,
    val frenchName: String,
    val ayahCount: Int,
    val revelationType: String
)

data class QuranAyah(
    val numberInSurah: Int,
    val arabicText: String
)

data class QuranReciter(
    val id: String,
    val name: String,
    val baseAudioUrl: String
) {
    fun audioUrlForSurah(surahNumber: Int): String {
        val padded = surahNumber.toString().padStart(3, '0')
        return "$baseAudioUrl$padded.mp3"
    }
}

data class CityCoordinates(
    val city: String,
    val country: String,
    val labelAr: String,
    val latitude: Double,
    val longitude: Double
)

data class PrayerTimingsDay(
    val dateLabel: String,
    val hijriLabel: String,
    val imsak: String,
    val fajr: String,
    val sunrise: String,
    val dhuhr: String,
    val asr: String,
    val maghrib: String,
    val isha: String,
    val fromNetwork: Boolean
)

data class DhikrItem(
    val id: String,
    val category: String,
    val arabicText: String,
    val frenchMeaning: String,
    val targetCount: Int
)

class IslamicAndRamadanService(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun fetchSurahAyahs(surahNumber: Int): Result<List<QuranAyah>> = withContext(Dispatchers.IO) {
        val safeNum = surahNumber.coerceIn(1, 114)
        val offline = offlineSurahTexts[safeNum]
        val networkResult = runCatching {
            val req = Request.Builder()
                .url("https://api.alquran.cloud/v1/surah/$safeNum/quran-uthmani")
                .header("User-Agent", "LILI8K/1.0 (Android)")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val data = root["data"] as? JsonObject ?: error("Format invalide")
                val ayahs = data["ayahs"] as? JsonArray ?: error("Versets manquants")
                ayahs.mapNotNull { elem ->
                    val obj = elem as? JsonObject ?: return@mapNotNull null
                    val num = (obj["numberInSurah"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
                    val txt = (obj["text"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                    QuranAyah(numberInSurah = num, arabicText = txt)
                }.ifEmpty { error("Sourate vide") }
            }
        }
        if (networkResult.isSuccess) return@withContext networkResult
        if (offline != null) return@withContext Result.success(offline)
        networkResult
    }

    suspend fun fetchPrayerTimes(cityInfo: CityCoordinates): PrayerTimingsDay = withContext(Dispatchers.IO) {
        val cityEnc = URLEncoder.encode(cityInfo.city, "UTF-8")
        val countryEnc = URLEncoder.encode(cityInfo.country, "UTF-8")
        val net = runCatching {
            val url = "https://api.aladhan.com/v1/timingsByCity?city=$cityEnc&country=$countryEnc&method=2"
            val req = Request.Builder().url(url).header("User-Agent", "LILI8K/1.0 (Android)").build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val data = root["data"] as? JsonObject ?: error("No data")
                val timings = data["timings"] as? JsonObject ?: error("No timings")
                val dateObj = data["date"] as? JsonObject
                val readable = (dateObj?.get("readable") as? JsonPrimitive)?.contentOrNull.orEmpty()
                val hijriObj = dateObj?.get("hijri") as? JsonObject
                val hijriDay = (hijriObj?.get("day") as? JsonPrimitive)?.contentOrNull.orEmpty()
                val hijriMonth = ((hijriObj?.get("month") as? JsonObject)?.get("ar") as? JsonPrimitive)?.contentOrNull.orEmpty()
                val hijriYear = (hijriObj?.get("year") as? JsonPrimitive)?.contentOrNull.orEmpty()

                val fajr = timings.cleanTime("Fajr")
                val imsak = timings.cleanTime("Imsak").ifBlank { subtractMinutes(fajr, 10) }
                PrayerTimingsDay(
                    dateLabel = readable,
                    hijriLabel = listOf(hijriDay, hijriMonth, hijriYear).filter { it.isNotBlank() }.joinToString(" "),
                    imsak = imsak,
                    fajr = fajr,
                    sunrise = timings.cleanTime("Sunrise"),
                    dhuhr = timings.cleanTime("Dhuhr"),
                    asr = timings.cleanTime("Asr"),
                    maghrib = timings.cleanTime("Maghrib"),
                    isha = timings.cleanTime("Isha"),
                    fromNetwork = true
                )
            }
        }
        net.getOrElse { computeAstronomicalFallback(cityInfo, dayOffset = 0) }
    }

    suspend fun fetchRamadanImsakiyah(cityInfo: CityCoordinates): List<PrayerTimingsDay> = withContext(Dispatchers.IO) {
        val cityEnc = URLEncoder.encode(cityInfo.city, "UTF-8")
        val countryEnc = URLEncoder.encode(cityInfo.country, "UTF-8")
        val calNow = Calendar.getInstance()
        val hijriYearApprox = ((calNow.get(Calendar.YEAR) - 622) * 33 / 32)
        val net = runCatching {
            val url = "https://api.aladhan.com/v1/hijriCalendarByCity/$hijriYearApprox/9?city=$cityEnc&country=$countryEnc&method=2"
            val req = Request.Builder().url(url).header("User-Agent", "LILI8K/1.0 (Android)").build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val arr = root["data"] as? JsonArray ?: error("No calendar")
                arr.mapIndexedNotNull { idx, elem ->
                    val dayObj = elem as? JsonObject ?: return@mapIndexedNotNull null
                    val timings = dayObj["timings"] as? JsonObject ?: return@mapIndexedNotNull null
                    val dateObj = dayObj["date"] as? JsonObject
                    val readable = (dateObj?.get("readable") as? JsonPrimitive)?.contentOrNull.orEmpty()
                    val fajr = timings.cleanTime("Fajr")
                    val imsak = timings.cleanTime("Imsak").ifBlank { subtractMinutes(fajr, 10) }
                    PrayerTimingsDay(
                        dateLabel = readable,
                        hijriLabel = "${idx + 1} رمضان $hijriYearApprox",
                        imsak = imsak,
                        fajr = fajr,
                        sunrise = timings.cleanTime("Sunrise"),
                        dhuhr = timings.cleanTime("Dhuhr"),
                        asr = timings.cleanTime("Asr"),
                        maghrib = timings.cleanTime("Maghrib"),
                        isha = timings.cleanTime("Isha"),
                        fromNetwork = true
                    )
                }.ifEmpty { error("Empty") }
            }
        }
        net.getOrElse {
            (0 until 30).map { offset ->
                val day = computeAstronomicalFallback(cityInfo, dayOffset = offset)
                day.copy(hijriLabel = "${offset + 1} رمضان")
            }
        }
    }

    private fun JsonObject.cleanTime(key: String): String {
        val raw = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
        return raw.substringBefore(" ").trim().take(5)
    }

    companion object {
        private const val KAABA_LAT = 21.4225
        private const val KAABA_LON = 39.8262

        /**
         * Great-circle bearing from user coordinates to the Kaaba (in degrees 0..360 clockwise from North).
         */
        fun computeQiblaBearingDegrees(latitude: Double, longitude: Double): Double {
            val lat1 = Math.toRadians(latitude)
            val lon1 = Math.toRadians(longitude)
            val lat2 = Math.toRadians(KAABA_LAT)
            val lon2 = Math.toRadians(KAABA_LON)
            val dLon = lon2 - lon1
            val y = sin(dLon) * cos(lat2)
            val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
            val deg = Math.toDegrees(atan2(y, x))
            return (deg + 360.0) % 360.0
        }

        /**
         * Computes remaining time (label + HH:MM:SS) to either Iftar (Maghrib) or Suhoor/Imsak.
         */
        fun computeRamadanCountdown(timings: PrayerTimingsDay, nowCal: Calendar = Calendar.getInstance()): Pair<String, String> {
            val nowSec = nowCal.get(Calendar.HOUR_OF_DAY) * 3600 +
                nowCal.get(Calendar.MINUTE) * 60 +
                nowCal.get(Calendar.SECOND)
            val imsakSec = parseHmToSeconds(timings.imsak, defaultSec = 4 * 3600 + 30 * 60)
            val maghribSec = parseHmToSeconds(timings.maghrib, defaultSec = 18 * 3600 + 30 * 60)

            val (label, diffSec) = when {
                nowSec < imsakSec -> "الوقت المتبقي للإمساك والسحور" to (imsakSec - nowSec)
                nowSec < maghribSec -> "الوقت المتبقي لأذان المغرب (الإفطار)" to (maghribSec - nowSec)
                else -> "الوقت المتبقي لإمساك الغد" to ((24 * 3600 - nowSec) + imsakSec)
            }
            val h = diffSec / 3600
            val m = (diffSec % 3600) / 60
            val s = diffSec % 60
            return label to String.format("%02d:%02d:%02d", h, m, s)
        }

        private fun parseHmToSeconds(hm: String, defaultSec: Int): Int {
            val parts = hm.split(":")
            if (parts.size < 2) return defaultSec
            val h = parts[0].toIntOrNull() ?: return defaultSec
            val m = parts[1].toIntOrNull() ?: return defaultSec
            return h * 3600 + m * 60
        }

        private fun subtractMinutes(hm: String, mins: Int): String {
            val totalMin = (parseHmToSeconds(hm, 5 * 3600) / 60 - mins + 1440) % 1440
            return String.format("%02d:%02d", totalMin / 60, totalMin % 60)
        }

        fun computeAstronomicalFallback(cityInfo: CityCoordinates, dayOffset: Int): PrayerTimingsDay {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dayOffset) }
            val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
            val tzHours = TimeZone.getDefault().getOffset(cal.timeInMillis) / 3600000.0
            val gamma = 2.0 * PI / 365.0 * (dayOfYear - 1)
            val decl = 0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma)
            val eqTime = 229.18 * (0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma))
            val latRad = Math.toRadians(cityInfo.latitude)
            val solarNoon = 12.0 + tzHours - (cityInfo.longitude / 15.0) - (eqTime / 60.0)

            fun hourAngle(angleDeg: Double): Double {
                val cosHa = (sin(Math.toRadians(angleDeg)) - sin(latRad) * sin(decl)) /
                    (cos(latRad) * cos(decl))
                val clamped = cosHa.coerceIn(-0.99, 0.99)
                return Math.toDegrees(acos(clamped)) / 15.0
            }

            val fajrH = solarNoon - hourAngle(-18.0)
            val sunriseH = solarNoon - hourAngle(-0.833)
            val dhuhrH = solarNoon + 0.05
            val asrAngle = Math.toDegrees(atan2(1.0, 1.0 + tan(kotlin.math.abs(latRad - decl))))
            val asrH = solarNoon + hourAngle(asrAngle)
            val maghribH = solarNoon + hourAngle(-0.833)
            val ishaH = solarNoon + hourAngle(-17.0)

            fun fmt(hours: Double): String {
                val totalMin = ((hours * 60.0).toInt() % 1440 + 1440) % 1440
                return String.format("%02d:%02d", floor(totalMin / 60.0).toInt(), totalMin % 60)
            }

            val dateStr = String.format(
                "%02d/%02d/%04d",
                cal.get(Calendar.DAY_OF_MONTH),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.YEAR)
            )
            val fajrStr = fmt(fajrH)
            return PrayerTimingsDay(
                dateLabel = dateStr,
                hijriLabel = "التوقيت الفلكي المحلي",
                imsak = subtractMinutes(fajrStr, 10),
                fajr = fajrStr,
                sunrise = fmt(sunriseH),
                dhuhr = fmt(dhuhrH),
                asr = fmt(asrH),
                maghrib = fmt(maghribH),
                isha = fmt(ishaH),
                fromNetwork = false
            )
        }

        val supportedCities = listOf(
            CityCoordinates("Paris", "France", "باريس — فرنسا", 48.8566, 2.3522),
            CityCoordinates("Makkah", "Saudi Arabia", "مكة المكرمة", 21.4225, 39.8262),
            CityCoordinates("Madinah", "Saudi Arabia", "المدينة المنورة", 24.4672, 39.6112),
            CityCoordinates("Casablanca", "Morocco", "الدار البيضاء — المغرب", 33.5731, -7.5898),
            CityCoordinates("Rabat", "Morocco", "الرباط — المغرب", 34.0209, -6.8416),
            CityCoordinates("Algiers", "Algeria", "الجزائر — الجزائر", 36.7538, 3.0588),
            CityCoordinates("Tunis", "Tunisia", "تونس — تونس", 36.8065, 10.1815),
            CityCoordinates("Cairo", "Egypt", "القاهرة — مصر", 30.0444, 31.2357),
            CityCoordinates("Brussels", "Belgium", "بروكسل — بلجيكا", 50.8503, 4.3517),
            CityCoordinates("Lyon", "France", "ليون — فرنسا", 45.7640, 4.8357),
            CityCoordinates("Marseille", "France", "مرسيليا — فرنسا", 43.2965, 5.3698),
            CityCoordinates("Dubai", "United Arab Emirates", "دبي — الإمارات", 25.2048, 55.2708)
        )

        val reciters = listOf(
            QuranReciter("alafasy", "مشاري راشد العفاسي", "https://server8.mp3quran.net/afs/"),
            QuranReciter("muaqly", "ماهر المعيقلي", "https://server12.mp3quran.net/maher/"),
            QuranReciter("basit", "عبد الباسط عبد الصمد", "https://server7.mp3quran.net/basit/"),
            QuranReciter("ghamdi", "سعد الغامدي", "https://server7.mp3quran.net/s_gmd/")
        )

        val adhkarList = listOf(
            DhikrItem("d1", "أذكار الصباح", "أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ.", "Nous voici au matin et la royauté appartient à Allah.", 1),
            DhikrItem("d2", "أذكار الصباح", "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، عَدَدَ خَلْقِهِ، وَرِضَا نَفْسِهِ، وَزِنَةَ عَرْشِهِ، وَمِدَادَ كَلِمَاتِهِ.", "Gloire et louange à Allah autant que Ses créatures.", 3),
            DhikrItem("d3", "أذكار المساء", "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ.", "Nous voici au soir et la royauté appartient à Allah.", 1),
            DhikrItem("d4", "تسابيح", "سُبْحَانَ اللَّهِ • الْحَمْدُ لِلَّهِ • اللَّهُ أَكْبَرُ", "Tasbih, Tahmid et Takbir après la prière.", 33),
            DhikrItem("d5", "دعاء الإفطار", "ذَهَبَ الظَّمَأُ وَابْتَلَّتِ الْعُرُوقُ، وَثَبَتَ الْأَجْرُ إِنْ شَاءَ اللَّهُ.", "La soif est partie, les veines sont désaltérées et la récompense est acquise.", 1),
            DhikrItem("d6", "دعاء ليلة القدر", "اللَّهُمَّ إِنَّكَ عَفُوٌّ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي.", "Ô Allah, Tu es Pardonneur et Tu aimes le pardon, alors pardonne-moi.", 7),
            DhikrItem("d7", "دعاء السحور والبركة", "اللَّهُمَّ بَارِكْ لَنَا فِي رَمَضَانَ وَتَقَبَّلْ صِيَامَنَا وَقِيَامَنَا.", "Ô Allah, bénis notre Ramadan et accepte notre jeûne.", 1)
        )

        val offlineSurahTexts: Map<Int, List<QuranAyah>> = mapOf(
            1 to listOf(
                QuranAyah(1, "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"),
                QuranAyah(2, "الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ"),
                QuranAyah(3, "الرَّحْمَٰنِ الرَّحِيمِ"),
                QuranAyah(4, "مَالِكِ يَوْمِ الدِّينِ"),
                QuranAyah(5, "إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ"),
                QuranAyah(6, "اهْدِنَا الصِّرَاطَ الْمُسْتَقِيمَ"),
                QuranAyah(7, "صِرَاطَ الَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ الْمَغْضُوبِ عَلَيْهِمْ وَلَا الضَّالِّينَ")
            ),
            112 to listOf(
                QuranAyah(1, "قُلْ هُوَ اللَّهُ أَحَدٌ"),
                QuranAyah(2, "اللَّهُ الصَّمَدُ"),
                QuranAyah(3, "لَمْ يَلِدْ وَلَمْ يُولَدْ"),
                QuranAyah(4, "وَلَمْ يَكُن لَّهُ كُفُوًا أَحَدٌ")
            ),
            113 to listOf(
                QuranAyah(1, "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ"),
                QuranAyah(2, "مِن شَرِّ مَا خَلَقَ"),
                QuranAyah(3, "وَمِن شَرِّ غَاسِقٍ إِذَا وَقَبَ"),
                QuranAyah(4, "وَمِن شَرِّ النَّفَّاثَاتِ فِي الْعُقَدِ"),
                QuranAyah(5, "وَمِن شَرِّ حَاسِدٍ إِذَا حَسَدَ")
            ),
            114 to listOf(
                QuranAyah(1, "قُلْ أَعُوذُ بِرَبِّ النَّاسِ"),
                QuranAyah(2, "مَلِكِ النَّاسِ"),
                QuranAyah(3, "إِلَٰهِ النَّاسِ"),
                QuranAyah(4, "مِن شَرِّ الْوَسْوَاسِ الْخَنَّاسِ"),
                QuranAyah(5, "الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ"),
                QuranAyah(6, "مِنَ الْجِنَّةِ وَالنَّاسِ")
            )
        )

        val all114Surahs: List<SurahSummary> = listOf(
            SurahSummary(1, "الفاتحة", "Al-Fatiha", 7, "مكية"),
            SurahSummary(2, "البقرة", "Al-Baqara", 286, "مدنية"),
            SurahSummary(3, "آل عمران", "Al-Imran", 200, "مدنية"),
            SurahSummary(4, "النساء", "An-Nisa", 176, "مدنية"),
            SurahSummary(5, "المائدة", "Al-Ma'ida", 120, "مدنية"),
            SurahSummary(6, "الأنعام", "Al-An'am", 165, "مكية"),
            SurahSummary(7, "الأعراف", "Al-A'raf", 206, "مكية"),
            SurahSummary(8, "الأنفال", "Al-Anfal", 75, "مدنية"),
            SurahSummary(9, "التوبة", "At-Tawba", 129, "مدنية"),
            SurahSummary(10, "يونس", "Yunus", 109, "مكية"),
            SurahSummary(11, "هود", "Hud", 123, "مكية"),
            SurahSummary(12, "يوسف", "Yusuf", 111, "مكية"),
            SurahSummary(13, "الرعد", "Ar-Ra'd", 43, "مدنية"),
            SurahSummary(14, "إبراهيم", "Ibrahim", 52, "مكية"),
            SurahSummary(15, "الحجر", "Al-Hijr", 99, "مكية"),
            SurahSummary(16, "النحل", "An-Nahl", 128, "مكية"),
            SurahSummary(17, "الإسراء", "Al-Isra", 111, "مكية"),
            SurahSummary(18, "الكهف", "Al-Kahf", 110, "مكية"),
            SurahSummary(19, "مريم", "Maryam", 98, "مكية"),
            SurahSummary(20, "طه", "Ta-Ha", 135, "مكية"),
            SurahSummary(21, "الأنبياء", "Al-Anbiya", 112, "مكية"),
            SurahSummary(22, "الحج", "Al-Hajj", 78, "مدنية"),
            SurahSummary(23, "المؤمنون", "Al-Mu'minun", 118, "مكية"),
            SurahSummary(24, "النور", "An-Nur", 64, "مدنية"),
            SurahSummary(25, "الفرقان", "Al-Furqan", 77, "مكية"),
            SurahSummary(26, "الشعراء", "Ash-Shu'ara", 227, "مكية"),
            SurahSummary(27, "النمل", "An-Naml", 93, "مكية"),
            SurahSummary(28, "القصص", "Al-Qasas", 88, "مكية"),
            SurahSummary(29, "العنكبوت", "Al-Ankabut", 69, "مكية"),
            SurahSummary(30, "الروم", "Ar-Rum", 60, "مكية"),
            SurahSummary(31, "لقمان", "Luqman", 34, "مكية"),
            SurahSummary(32, "السجدة", "As-Sajda", 30, "مكية"),
            SurahSummary(33, "الأحزاب", "Al-Ahzab", 73, "مدنية"),
            SurahSummary(34, "سبأ", "Saba", 54, "مكية"),
            SurahSummary(35, "فاطر", "Fatir", 45, "مكية"),
            SurahSummary(36, "يس", "Ya-Sin", 83, "مكية"),
            SurahSummary(37, "الصافات", "As-Saffat", 182, "مكية"),
            SurahSummary(38, "ص", "Sad", 88, "مكية"),
            SurahSummary(39, "الزمر", "Az-Zumar", 75, "مكية"),
            SurahSummary(40, "غافر", "Ghafir", 85, "مكية"),
            SurahSummary(41, "فصلت", "Fussilat", 54, "مكية"),
            SurahSummary(42, "الشورى", "Ash-Shura", 53, "مكية"),
            SurahSummary(43, "الزخرف", "Az-Zukhruf", 89, "مكية"),
            SurahSummary(44, "الدخان", "Ad-Dukhan", 59, "مكية"),
            SurahSummary(45, "الجاثية", "Al-Jathiya", 37, "مكية"),
            SurahSummary(46, "الأحقاف", "Al-Ahqaf", 35, "مكية"),
            SurahSummary(47, "محمد", "Muhammad", 38, "مدنية"),
            SurahSummary(48, "الفتح", "Al-Fath", 29, "مدنية"),
            SurahSummary(49, "الحجرات", "Al-Hujurat", 18, "مدنية"),
            SurahSummary(50, "ق", "Qaf", 45, "مكية"),
            SurahSummary(51, "الذاريات", "Adh-Dhariyat", 60, "مكية"),
            SurahSummary(52, "الطور", "At-Tur", 49, "مكية"),
            SurahSummary(53, "النجم", "An-Najm", 62, "مكية"),
            SurahSummary(54, "القمر", "Al-Qamar", 55, "مكية"),
            SurahSummary(55, "الرحمن", "Ar-Rahman", 78, "مدنية"),
            SurahSummary(56, "الواقعة", "Al-Waqi'a", 96, "مكية"),
            SurahSummary(57, "الحديد", "Al-Hadid", 29, "مدنية"),
            SurahSummary(58, "المجادلة", "Al-Mujadila", 22, "مدنية"),
            SurahSummary(59, "الحشر", "Al-Hashr", 24, "مدنية"),
            SurahSummary(60, "الممتحنة", "Al-Mumtahana", 13, "مدنية"),
            SurahSummary(61, "الصف", "As-Saff", 14, "مدنية"),
            SurahSummary(62, "الجمعة", "Al-Jumu'a", 11, "مدنية"),
            SurahSummary(63, "المنافقون", "Al-Munafiqun", 11, "مدنية"),
            SurahSummary(64, "التغابن", "At-Taghabun", 18, "مدنية"),
            SurahSummary(65, "الطلاق", "At-Talaq", 12, "مدنية"),
            SurahSummary(66, "التحريم", "At-Tahrim", 12, "مدنية"),
            SurahSummary(67, "الملك", "Al-Mulk", 30, "مكية"),
            SurahSummary(68, "القلم", "Al-Qalam", 52, "مكية"),
            SurahSummary(69, "الحاقة", "Al-Haqqa", 52, "مكية"),
            SurahSummary(70, "المعارج", "Al-Ma'arij", 44, "مكية"),
            SurahSummary(71, "نوح", "Nuh", 28, "مكية"),
            SurahSummary(72, "الجن", "Al-Jinn", 28, "مكية"),
            SurahSummary(73, "المزمل", "Al-Muzzammil", 20, "مكية"),
            SurahSummary(74, "المدثر", "Al-Muddaththir", 56, "مكية"),
            SurahSummary(75, "القيامة", "Al-Qiyama", 40, "مكية"),
            SurahSummary(76, "الإنسان", "Al-Insan", 31, "مدنية"),
            SurahSummary(77, "المرسلات", "Al-Mursalat", 50, "مكية"),
            SurahSummary(78, "النبأ", "An-Naba", 40, "مكية"),
            SurahSummary(79, "النازعات", "An-Nazi'at", 46, "مكية"),
            SurahSummary(80, "عبس", "Abasa", 42, "مكية"),
            SurahSummary(81, "التكوير", "At-Takwir", 29, "مكية"),
            SurahSummary(82, "الانفطار", "Al-Infitar", 19, "مكية"),
            SurahSummary(83, "المطففين", "Al-Mutaffifin", 36, "مكية"),
            SurahSummary(84, "الانشقاق", "Al-Inshiqaq", 25, "مكية"),
            SurahSummary(85, "البروج", "Al-Buruj", 22, "مكية"),
            SurahSummary(86, "الطارق", "At-Tariq", 17, "مكية"),
            SurahSummary(87, "الأعلى", "Al-A'la", 19, "مكية"),
            SurahSummary(88, "الغاشية", "Al-Ghashiya", 26, "مكية"),
            SurahSummary(89, "الفجر", "Al-Fajr", 30, "مكية"),
            SurahSummary(90, "البلد", "Al-Balad", 20, "مكية"),
            SurahSummary(91, "الشمس", "Ash-Shams", 15, "مكية"),
            SurahSummary(92, "الليل", "Al-Layl", 21, "مكية"),
            SurahSummary(93, "الضحى", "Ad-Duha", 11, "مكية"),
            SurahSummary(94, "الشرح", "Ash-Sharh", 8, "مكية"),
            SurahSummary(95, "التين", "At-Tin", 8, "مكية"),
            SurahSummary(96, "العلق", "Al-Alaq", 19, "مكية"),
            SurahSummary(97, "القدر", "Al-Qadr", 5, "مكية"),
            SurahSummary(98, "البينة", "Al-Bayyina", 8, "مدنية"),
            SurahSummary(99, "الزلزلة", "Az-Zalzala", 8, "مدنية"),
            SurahSummary(100, "العاديات", "Al-Adiyat", 11, "مكية"),
            SurahSummary(101, "القارعة", "Al-Qari'a", 11, "مكية"),
            SurahSummary(102, "التكاثر", "At-Takathur", 8, "مكية"),
            SurahSummary(103, "العصر", "Al-Asr", 3, "مكية"),
            SurahSummary(104, "الهمزة", "Al-Humaza", 9, "مكية"),
            SurahSummary(105, "الفيل", "Al-Fil", 5, "مكية"),
            SurahSummary(106, "قريش", "Quraysh", 4, "مكية"),
            SurahSummary(107, "الماعون", "Al-Ma'un", 7, "مكية"),
            SurahSummary(108, "الكوثر", "Al-Kawthar", 3, "مكية"),
            SurahSummary(109, "الكافرون", "Al-Kafirun", 6, "مكية"),
            SurahSummary(110, "النصر", "An-Nasr", 3, "مدنية"),
            SurahSummary(111, "المسد", "Al-Masad", 5, "مكية"),
            SurahSummary(112, "الإخلاص", "Al-Ikhlas", 4, "مكية"),
            SurahSummary(113, "الفلق", "Al-Falaq", 5, "مكية"),
            SurahSummary(114, "الناس", "An-Nas", 6, "مكية")
        )
    }
}
