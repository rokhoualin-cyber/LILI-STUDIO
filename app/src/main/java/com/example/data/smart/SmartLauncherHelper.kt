package com.example.data.smart

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import coil.Coil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

object SmartLauncherHelper {

    private val weatherClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Volatile
    private var cachedWeather: Pair<Long, WeatherSnapshot>? = null

    private val cityCoords = mapOf(
        "paris" to (48.8566 to 2.3522),
        "casablanca" to (33.5731 to -7.5898),
        "rabat" to (34.0209 to -6.8416),
        "marrakech" to (31.6295 to -7.9811),
        "alger" to (36.7538 to 3.0588),
        "tunis" to (36.8065 to 10.1815),
        "dubai" to (25.2048 to 55.2708),
        "le caire" to (30.0444 to 31.2357),
        "cairo" to (30.0444 to 31.2357),
        "riyadh" to (24.7136 to 46.6753),
        "london" to (51.5072 to -0.1276),
        "bruxelles" to (50.8503 to 4.3517),
        "lyon" to (45.7640 to 4.8357),
        "marseille" to (43.2965 to 5.3698)
    )

    fun loadInstalledApps(context: Context): List<InstalledAppInfo> {
        return runCatching {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val leanbackIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
            }
            val resolved = (pm.queryIntentActivities(intent, PackageManager.MATCH_ALL) +
                pm.queryIntentActivities(leanbackIntent, PackageManager.MATCH_ALL))
            val ownPkg = context.packageName
            resolved.mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == ownPkg) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg.substringAfterLast('.') }
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    category = categorizeApp(pkg, label)
                )
            }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase(Locale.ROOT) }
        }.getOrDefault(emptyList())
    }

    fun categorizeApp(packageName: String, label: String): String {
        val hay = "$packageName $label".lowercase(Locale.ROOT)
        return when {
            listOf("netflix", "disney", "amazon", "prime", "youtube", "vlc", "kodi", "plex", "spotify", "twitch", "shahid", "tod", "osn", "starz", "crunchyroll", "tv", "player", "video", "media", "iptv").any { hay.contains(it) } ->
                "Streaming"
            listOf("game", "play", "minecraft", "pubg", "roblox", "chess", "arcade", "emulator", "retro").any { hay.contains(it) } ->
                "Jeux"
            listOf("whatsapp", "telegram", "discord", "instagram", "facebook", "snap", "tiktok", "twitter", "x.", "chat", "mail", "gmail").any { hay.contains(it) } ->
                "Social"
            listOf("settings", "chrome", "browser", "files", "explorer", "clock", "calc", "calendar", "store", "vending").any { hay.contains(it) } ->
                "Système & Outils"
            else -> "Autres"
        }
    }

    fun launchApp(context: Context, packageName: String): Boolean {
        return runCatching {
            val pm = context.packageManager
            val intent = pm.getLaunchIntentForPackage(packageName)
                ?: pm.getLeanbackLaunchIntentForPackage(packageName)
                ?: return@runCatching false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAndroidSetting(context: Context, action: String): Boolean {
        return runCatching {
            val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }.getOrDefault(false)
        }
    }

    fun readMemoryAndStorage(context: Context): SystemMemorySnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val usedRamMb = (totalRamMb - availRamMb).coerceAtLeast(0L)

        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val totalStorageGb = if (stat != null) stat.totalBytes / 1_073_741_824.0 else 0.0
        val freeStorageGb = if (stat != null) stat.availableBytes / 1_073_741_824.0 else 0.0

        val cacheBytes = dirSizeBytes(context.cacheDir)
        val cacheMb = cacheBytes / (1024.0 * 1024.0)

        return SystemMemorySnapshot(
            usedRamMb = usedRamMb,
            totalRamMb = totalRamMb,
            cacheSizeMb = cacheMb,
            freeStorageGb = freeStorageGb,
            totalStorageGb = totalStorageGb
        )
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    suspend fun clearAppCacheSafely(context: Context): Double = withContext(Dispatchers.IO) {
        val beforeBytes = dirSizeBytes(context.cacheDir)
        runCatching {
            val loader = Coil.imageLoader(context)
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        }
        runCatching {
            context.cacheDir.listFiles()?.forEach { file ->
                file.deleteRecursively()
            }
        }
        val afterBytes = dirSizeBytes(context.cacheDir)
        ((beforeBytes - afterBytes).coerceAtLeast(0L)) / (1024.0 * 1024.0)
    }

    private fun dirSizeBytes(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) total += f.length()
        }
        return total
    }

    suspend fun fetchWeatherOpenMeteo(cityName: String): WeatherSnapshot? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cached = cachedWeather
        if (cached != null && now - cached.first < 30 * 60 * 1000L &&
            cached.second.cityName.equals(cityName, ignoreCase = true)
        ) {
            return@withContext cached.second
        }

        val coords = cityCoords[cityName.trim().lowercase(Locale.ROOT)] ?: cityCoords["paris"]!!
        runCatching {
            val url = "https://api.open-meteo.com/v1/forecast?latitude=${coords.first}&longitude=${coords.second}&current_weather=true"
            val req = Request.Builder().url(url).build()
            weatherClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string().orEmpty()
                val cw = json.parseToJsonElement(body).jsonObject["current_weather"]?.jsonObject ?: return@runCatching null
                val temp = cw["temperature"]?.jsonPrimitive?.doubleOrNull?.toInt() ?: return@runCatching null
                val code = cw["weathercode"]?.jsonPrimitive?.intOrNull ?: 0
                val snapshot = WeatherSnapshot(
                    tempCelsius = temp,
                    conditionFr = mapWmoCodeToFr(code),
                    cityName = cityName.ifBlank { "Paris" }
                )
                cachedWeather = now to snapshot
                snapshot
            }
        }.getOrNull()
    }

    private fun mapWmoCodeToFr(code: Int): String = when (code) {
        0 -> "Ciel dégagé"
        1, 2 -> "Peu nuageux"
        3 -> "Nuageux"
        45, 48 -> "Brouillard"
        51, 53, 55, 61, 63, 65 -> "Pluie"
        71, 73, 75 -> "Neige"
        80, 81, 82 -> "Averses"
        95, 96, 99 -> "Orage"
        else -> "Variable"
    }
}
