package com.example.data.iptv

import com.example.data.local.ChannelEntity
import com.example.data.local.VodItemEntity
import com.example.data.model.ChannelSection
import com.example.data.model.VodType
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale

data class M3uParseResult(
    val channels: List<ChannelEntity>,
    val vodItems: List<VodItemEntity>
)

object M3uParser {

    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s,]+))""")
    private val yearRegex = Regex("""\((\d{4})\)""")
    private val seriesEpisodeRegex = Regex("""(?i)\b(?:S\d{1,2}\s*E\d{1,3}|\d{1,2}\s*[x×]\s*\d{1,3}|season\s*\d{1,2}\s*episode\s*\d{1,3})\b""")
    private val seriesGroupKeywords = listOf("series", "séries", "serie", "tv shows", "tv-show", "shows", "seasons", "saisons", "episodes", "épisodes")
    private val directProtocols = listOf("http://", "https://", "rtsp://", "rtmp://", "udp://", "rtp://", "srt://", "mms://")

    private val sportKeywords = listOf(
        "sport", "sports", "foot", "football", "bein", "rmc sport", "canal+ sport",
        "eurosport", "dazn", "formula", "tennis", "rugby", "golf", "motogp"
    )
    private val sportWordRegex = Regex("""(?i)\b(f1|nba|ufc|nfl|nhl|mlb)\b""")
    private val replayKeywords = listOf(
        "replay", "catchup", "catch-up", "timeshift", "rattrapage", "vod tv"
    )
    private val movieKeywords = listOf(
        "film", "films", "movie", "movies", "vod", "cinema", "cinéma", "box office", "4k movies"
    )
    private val adultKeywords = listOf(
        "adult", "adults", "xxx", "18+", "+18", "erotic", "érotique", "for adults", "porn"
    )

    fun parse(
        content: String,
        subscriptionId: Long,
        directStreamName: String? = null,
        directStreamUrl: String? = null
    ): M3uParseResult {
        val cleanedContent = content.removePrefix("\uFEFF")
        val isHlsPlaylist = cleanedContent.contains("#EXT-X-TARGETDURATION") ||
            cleanedContent.contains("#EXT-X-STREAM-INF") ||
            cleanedContent.contains("#EXT-X-MEDIA-SEQUENCE")
        return parseLines(
            lines = cleanedContent.lineSequence(),
            subscriptionId = subscriptionId,
            directStreamName = directStreamName,
            directStreamUrl = directStreamUrl,
            isHlsPlaylist = isHlsPlaylist
        )
    }

    /**
     * Parses a playlist as a sequence of lines. Callers can feed a buffered network
     * reader directly so the complete M3U document is never copied into one String.
     */
    fun parseLines(
        lines: Sequence<String>,
        subscriptionId: Long,
        directStreamName: String? = null,
        directStreamUrl: String? = null,
        isHlsPlaylist: Boolean = false
    ): M3uParseResult {
        // Handle direct .m3u8 media/master playlists without materializing the body.
        if (isHlsPlaylist) {
            if (!directStreamUrl.isNullOrBlank()) {
                val single = ChannelEntity(
                    subscriptionId = subscriptionId,
                    externalId = "m3u8_${directStreamUrl.hashCode()}",
                    name = directStreamName?.takeIf { it.isNotBlank() } ?: "Flux Direct M3U8",
                    category = "Flux M3U8",
                    section = ChannelSection.LIVE,
                    streamUrl = directStreamUrl,
                    qualityBadge = detectQuality(directStreamName ?: "", directStreamUrl),
                    channelNumber = 1
                )
                return M3uParseResult(channels = listOf(single), vodItems = emptyList())
            }
        }

        val baseHttpUrl = directStreamUrl?.let { it.toHttpUrlOrNull() }
        val normalizedLines = lines.map { it.removePrefix("\uFEFF").trim() }
        val channels = mutableListOf<ChannelEntity>()
        val vodItems = mutableListOf<VodItemEntity>()

        var pendingName = ""
        var pendingLogo = ""
        var pendingGroup = "Général"
        var pendingExtGrp = ""
        var pendingTvgId = ""
        var pendingCatchupDays = 0
        var pendingCatchupSource = ""
        var pendingVlcUserAgent = ""
        var pendingVlcReferer = ""
        var pendingChannelNumber: Int? = null
        var channelIdx = 1

        for (line in normalizedLines) {
            if (line.isEmpty()) continue
            if (line.startsWith("#EXTM3U", ignoreCase = true)) continue

            if (line.startsWith("#EXTGRP:", ignoreCase = true)) {
                val grp = line.substringAfter(":").trim()
                if (grp.isNotEmpty()) {
                    pendingExtGrp = grp
                    if (pendingGroup == "Général" || pendingName.isNotBlank()) {
                        pendingGroup = grp
                    }
                }
                continue
            }

            if (line.startsWith("#EXTVLCOPT:", ignoreCase = true)) {
                val opt = line.substringAfter(":").trim()
                when {
                    opt.startsWith("http-user-agent=", ignoreCase = true) ->
                        pendingVlcUserAgent = opt.substringAfter("=").trim()
                    opt.startsWith("http-referrer=", ignoreCase = true) ||
                        opt.startsWith("http-referer=", ignoreCase = true) ->
                        pendingVlcReferer = opt.substringAfter("=").trim()
                }
                continue
            }

            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val commaIdx = findTitleCommaIndex(line)
                val attrSegment = if (commaIdx >= 0) line.substring(0, commaIdx) else line
                val attrs = mutableMapOf<String, String>()
                attrRegex.findAll(attrSegment).forEach { match ->
                    val value = match.groupValues[2].ifEmpty {
                        match.groupValues[3].ifEmpty { match.groupValues[4] }
                    }
                    attrs[match.groupValues[1].lowercase()] = value
                }
                val title = if (commaIdx >= 0 && commaIdx + 1 < line.length) {
                    line.substring(commaIdx + 1).trim()
                } else {
                    attrs["tvg-name"].orEmpty()
                }

                pendingName = title.ifBlank { attrs["tvg-name"].orEmpty().ifBlank { "Chaîne $channelIdx" } }
                pendingLogo = attrs["tvg-logo"].orEmpty()
                pendingGroup = attrs["group-title"]?.takeIf { it.isNotBlank() }
                    ?: pendingExtGrp.takeIf { it.isNotBlank() }
                    ?: "Général"
                pendingTvgId = attrs["tvg-id"].orEmpty()
                pendingChannelNumber = attrs["tvg-chno"]?.toIntOrNull()
                pendingCatchupDays = attrs["catchup-days"]?.toIntOrNull()
                    ?: if (attrs["catchup"]?.isNotBlank() == true) 3 else 0
                pendingCatchupSource = attrs["catchup-source"].orEmpty()
                continue
            }

            if (line.startsWith("#")) continue

            val resolvedStreamUrl = resolvePlaylistLineUrl(line, baseHttpUrl) ?: continue
            val finalStreamUrl = appendVlcOptionsIfNeeded(
                resolvedStreamUrl,
                pendingVlcUserAgent,
                pendingVlcReferer
            )

            val name = pendingName.ifBlank { "Flux $channelIdx" }
            val group = pendingGroup.ifBlank { "Général" }
            val lowerGroup = group.lowercase()
            val lowerName = name.lowercase()
            // Ignore signed URL query strings/fragments when detecting media extensions.
            val lowerUrl = resolvedStreamUrl.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)

            val isAdult = adultKeywords.any { lowerGroup.contains(it) || lowerName.contains(it) }
            val quality = detectQuality(name, resolvedStreamUrl)

            val looksLikeMovieFile = listOf(
                ".mp4", ".mkv", ".avi", ".mov", ".wmv", ".flv", ".webm",
                ".m4v", ".mpg", ".mpeg"
            ).any { lowerUrl.endsWith(it) } ||
                lowerUrl.contains("/movie/") ||
                movieKeywords.any { lowerGroup.contains(it) }

            // Series playlists are not always named with S01E01. Respect explicit
            // series/season/episode groups and common episode-number conventions too.
            // Generic provider labels (Netflix, Disney+, etc.) are intentionally not
            // treated as proof of a series because they can contain both films and shows.
            val looksLikeSeries = lowerUrl.contains("/series/") ||
                seriesGroupKeywords.any { lowerGroup.contains(it) } ||
                seriesEpisodeRegex.containsMatchIn(name)

            when {
                looksLikeSeries -> {
                    val year = yearRegex.find(name)?.groupValues?.getOrNull(1).orEmpty()
                    vodItems.add(
                        VodItemEntity(
                            subscriptionId = subscriptionId,
                            externalId = "m3u_ser_${resolvedStreamUrl.hashCode()}",
                            mediaType = VodType.SERIES,
                            title = name,
                            category = group,
                            posterUrl = pendingLogo,
                            backdropUrl = pendingLogo,
                            streamUrl = finalStreamUrl,
                            year = year,
                            genre = group,
                            isFeatured = vodItems.size < 6,
                            isAdult = isAdult,
                            qualityBadge = quality
                        )
                    )
                }
                looksLikeMovieFile -> {
                    val year = yearRegex.find(name)?.groupValues?.getOrNull(1).orEmpty()
                    vodItems.add(
                        VodItemEntity(
                            subscriptionId = subscriptionId,
                            externalId = "m3u_mov_${resolvedStreamUrl.hashCode()}",
                            mediaType = VodType.MOVIE,
                            title = name,
                            category = group,
                            posterUrl = pendingLogo,
                            backdropUrl = pendingLogo,
                            streamUrl = finalStreamUrl,
                            year = year,
                            genre = group,
                            isFeatured = vodItems.size < 6,
                            isAdult = isAdult,
                            qualityBadge = quality
                        )
                    )
                }
                else -> {
                    val section = when {
                        sportKeywords.any { lowerGroup.contains(it) || lowerName.contains(it) } ||
                            sportWordRegex.containsMatchIn("$lowerGroup $lowerName") -> ChannelSection.SPORT
                        pendingCatchupDays > 0 || replayKeywords.any { lowerGroup.contains(it) || lowerName.contains(it) } -> ChannelSection.REPLAY
                        else -> ChannelSection.LIVE
                    }
                    val number = pendingChannelNumber ?: channelIdx
                    channels.add(
                        ChannelEntity(
                            subscriptionId = subscriptionId,
                            externalId = "m3u_ch_${channelIdx}_${resolvedStreamUrl.hashCode()}",
                            name = name,
                            category = group,
                            section = section,
                            streamUrl = finalStreamUrl,
                            logoUrl = pendingLogo,
                            epgChannelId = pendingTvgId,
                            catchupDays = pendingCatchupDays,
                            catchupUrlTemplate = pendingCatchupSource,
                            isAdult = isAdult,
                            qualityBadge = quality,
                            channelNumber = number
                        )
                    )
                    channelIdx++
                }
            }

            // Reset all pending entry state cleanly so metadata never bleeds across channels
            pendingName = ""
            pendingLogo = ""
            pendingGroup = "Général"
            pendingExtGrp = ""
            pendingTvgId = ""
            pendingCatchupDays = 0
            pendingCatchupSource = ""
            pendingVlcUserAgent = ""
            pendingVlcReferer = ""
            pendingChannelNumber = null
        }

        return M3uParseResult(channels = channels, vodItems = vodItems)
    }

    private fun findTitleCommaIndex(extInfLine: String): Int {
        val afterPrefix = extInfLine.indexOf(':')
        val start = if (afterPrefix >= 0) afterPrefix + 1 else 0
        var inDoubleQuotes = false
        var inSingleQuotes = false
        for (i in start until extInfLine.length) {
            when (extInfLine[i]) {
                '"' -> if (!inSingleQuotes) inDoubleQuotes = !inDoubleQuotes
                '\'' -> if (!inDoubleQuotes) inSingleQuotes = !inSingleQuotes
                ',' -> if (!inDoubleQuotes && !inSingleQuotes) return i
            }
        }
        return -1
    }

    private fun resolvePlaylistLineUrl(line: String, baseHttpUrl: okhttp3.HttpUrl?): String? {
        val lower = line.lowercase()
        if (directProtocols.any { lower.startsWith(it) }) {
            return line
        }
        if (baseHttpUrl != null && !line.contains('<') && !line.contains(' ')) {
            val resolved = baseHttpUrl.resolve(line)?.toString()
            if (!resolved.isNullOrBlank()) return resolved
        }
        return null
    }

    private fun appendVlcOptionsIfNeeded(url: String, userAgent: String, referer: String): String {
        if (url.contains('|')) return url
        val extras = mutableListOf<String>()
        if (userAgent.isNotBlank()) extras.add("User-Agent=$userAgent")
        if (referer.isNotBlank()) extras.add("Referer=$referer")
        return if (extras.isEmpty()) url else "$url|${extras.joinToString("&")}"
    }

    fun detectQuality(name: String, url: String): String {
        val text = "$name $url".lowercase()
        return when {
            text.contains("8k") -> "8K"
            text.contains("4k") || text.contains("uhd") || text.contains("2160") -> "4K"
            text.contains("fhd") || text.contains("1080") -> "FHD"
            text.contains("hd") || text.contains("720") -> "HD"
            else -> "HD"
        }
    }
}
