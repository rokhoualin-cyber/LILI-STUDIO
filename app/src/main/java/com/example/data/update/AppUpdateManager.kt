package com.example.data.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.BuildConfig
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
import java.io.File
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val releaseNotes: String,
    val downloadUrl: String,
    val isMandatory: Boolean = false
)

sealed interface AppUpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateCheckResult
    data object UpToDate : AppUpdateCheckResult
    data class Error(val message: String) : AppUpdateCheckResult
}

object AppUpdateManager {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun checkForUpdates(
        feedUrl: String,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        if (feedUrl.isBlank()) {
            return@withContext AppUpdateCheckResult.Error("Adresse du service de mise à jour non configurée.")
        }
        runCatching {
            val req = Request.Builder()
                .url(feedUrl.trim())
                .header("Accept", "application/vnd.github+json, application/json")
                .header("User-Agent", "LILI-STUDIO/${currentVersionName} (Android)")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    return@withContext AppUpdateCheckResult.Error(
                        "Aucune version publiée sur le canal de mise à jour. Réessayez plus tard."
                    )
                }
                if (!resp.isSuccessful) {
                    return@withContext AppUpdateCheckResult.Error("Service de mise à jour indisponible (HTTP ${resp.code}).")
                }
                val body = resp.body?.string().orEmpty()
                val obj = json.parseToJsonElement(body).jsonObject
                val parsed = parseReleaseJson(obj)
                    ?: return@withContext AppUpdateCheckResult.Error(
                        "Le flux de mise à jour ne contient pas de version valide."
                    )

                if (isNewerVersion(parsed.versionName, parsed.versionCode, currentVersionName, currentVersionCode)) {
                    AppUpdateCheckResult.UpdateAvailable(parsed)
                } else {
                    AppUpdateCheckResult.UpToDate
                }
            }
        }.getOrElse { err ->
            AppUpdateCheckResult.Error(err.message ?: "Impossible de vérifier les mises à jour.")
        }
    }

    fun parseReleaseJson(obj: JsonObject): AppUpdateInfo? {
        // Supports both GitHub Releases API JSON and simple manifest JSON {"versionName":"...", "versionCode":2, "apkUrl":"..."}
        val tagOrVer = (obj["tag_name"] as? JsonPrimitive)?.contentOrNull
            ?: (obj["versionName"] as? JsonPrimitive)?.contentOrNull
            ?: return null
        val cleanedVer = tagOrVer.trim().removePrefix("v").removePrefix("V")
        val explicitCode = (obj["versionCode"] as? JsonPrimitive)?.intOrNull ?: 0
        val notes = (obj["body"] as? JsonPrimitive)?.contentOrNull
            ?: (obj["releaseNotes"] as? JsonPrimitive)?.contentOrNull
            ?: ""

        var apkUrl = (obj["apkUrl"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        if (apkUrl.isBlank()) {
            val assets = obj["assets"] as? JsonArray
            apkUrl = assets?.firstNotNullOfOrNull { elem ->
                val a = elem as? JsonObject ?: return@firstNotNullOfOrNull null
                val url = (a["browser_download_url"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                url.takeIf { it.endsWith(".apk", ignoreCase = true) }
            }.orEmpty()
        }
        if (apkUrl.isBlank()) {
            apkUrl = (obj["html_url"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        }

        return AppUpdateInfo(
            versionName = cleanedVer,
            versionCode = explicitCode,
            releaseNotes = notes,
            downloadUrl = apkUrl
        )
    }

    fun isNewerVersion(
        remoteVersionName: String,
        remoteVersionCode: Int,
        currentVersionName: String,
        currentVersionCode: Int
    ): Boolean {
        if (remoteVersionCode > currentVersionCode) return true
        val remoteParts = remoteVersionName.split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val localParts = currentVersionName.split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    suspend fun downloadAndTriggerInstall(
        context: Context,
        downloadUrl: String,
        onProgress: (Int) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!downloadUrl.endsWith(".apk", ignoreCase = true)) {
                val browserIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(downloadUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(browserIntent)
                return@runCatching "Page de mise à jour ouverte."
            }

            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val apkFile = File(updatesDir, "lili8k-update.apk")
            val req = Request.Builder().url(downloadUrl).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Téléchargement échoué (HTTP ${resp.code}).")
                val body = resp.body ?: error("Fichier vide.")
                val total = body.contentLength()
                body.byteStream().use { input ->
                    apkFile.outputStream().use { out ->
                        val buf = ByteArray(16_384)
                        var copied = 0L
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            copied += read
                            if (total > 0) {
                                onProgress(((copied * 100) / total).toInt().coerceIn(0, 100))
                            }
                        }
                    }
                }
            }

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            "Installation de la mise à jour lancée."
        }
    }
}
