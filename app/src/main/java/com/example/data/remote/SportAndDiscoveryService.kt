package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class SportMatchItem(
    val id: String,
    val league: String,
    val homeTeam: String,
    val awayTeam: String,
    val homeScore: String,
    val awayScore: String,
    val dateText: String,
    val timeText: String,
    val statusText: String,
    val venue: String,
    val thumbUrl: String
)

data class SportStandingRow(
    val rank: Int,
    val teamName: String,
    val played: Int,
    val won: Int,
    val draw: Int,
    val loss: Int,
    val points: Int,
    val badgeUrl: String
)

data class NewsArticleItem(
    val id: String,
    val title: String,
    val summary: String,
    val source: String,
    val publishedAt: String,
    val linkUrl: String,
    val imageUrl: String = ""
)

data class CultureArticleItem(
    val title: String,
    val subtitle: String,
    val extract: String,
    val imageUrl: String,
    val pageUrl: String,
    val category: String
)

data class BookItem(
    val id: String,
    val title: String,
    val author: String,
    val year: String,
    val subject: String,
    val coverUrl: String,
    val infoUrl: String
)

data class CinemaDiscoveryItem(
    val id: String,
    val title: String,
    val genre: String,
    val rating: String,
    val premiered: String,
    val summary: String,
    val posterUrl: String
)

class SportAndDiscoveryService(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    // Popular football league IDs on TheSportsDB public v1/json/3 API
    // 4328 = Premier League, 4334 = Ligue 1, 4335 = La Liga, 4332 = Serie A, 4480 = Champions League
    suspend fun fetchLeagueMatches(leagueId: String = "4334"): Result<Pair<List<SportMatchItem>, List<SportMatchItem>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val nextJson = getJsonObject("https://www.thesportsdb.com/api/v1/json/3/eventsnextleague.php?id=$leagueId")
                val pastJson = getJsonObject("https://www.thesportsdb.com/api/v1/json/3/eventspastleague.php?id=$leagueId")
                val upcoming = parseEvents(nextJson?.get("events") as? JsonArray)
                val recent = parseEvents(pastJson?.get("events") as? JsonArray)
                if (upcoming.isEmpty() && recent.isEmpty()) {
                    error("Aucune donnée sportive disponible pour cette compétition actuellement.")
                }
                upcoming to recent
            }
        }

    suspend fun fetchLeagueStandings(leagueId: String = "4334", season: String = "2024-2025"): Result<List<SportStandingRow>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val obj = getJsonObject("https://www.thesportsdb.com/api/v1/json/3/lookuptable.php?l=$leagueId&s=$season")
                    ?: error("Classement indisponible (hors ligne ou service occupé).")
                val table = obj["table"] as? JsonArray ?: emptyArrayJson()
                table.mapNotNull { elem ->
                    val row = elem as? JsonObject ?: return@mapNotNull null
                    SportStandingRow(
                        rank = row.str("intRank")?.toIntOrNull() ?: 0,
                        teamName = row.str("strTeam").orEmpty(),
                        played = row.str("intPlayed")?.toIntOrNull() ?: 0,
                        won = row.str("intWin")?.toIntOrNull() ?: 0,
                        draw = row.str("intDraw")?.toIntOrNull() ?: 0,
                        loss = row.str("intLoss")?.toIntOrNull() ?: 0,
                        points = row.str("intPoints")?.toIntOrNull() ?: 0,
                        badgeUrl = row.str("strBadge").orEmpty()
                    )
                }.ifEmpty {
                    error("Tableau de classement vide pour cette saison.")
                }
            }
        }

    suspend fun fetchRssNews(feedUrl: String, sourceName: String): Result<List<NewsArticleItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val xml = getText(feedUrl) ?: error("Impossible de charger le flux $sourceName.")
                parseRss(xml, sourceName).ifEmpty { error("Aucun article trouvé dans $sourceName.") }
            }
        }

    suspend fun fetchCultureTopics(topics: List<String> = defaultCultureTopics): Result<List<CultureArticleItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val list = mutableListOf<CultureArticleItem>()
                for ((topic, category) in topics.zip(defaultCultureCategories)) {
                    val encoded = URLEncoder.encode(topic, "UTF-8").replace("+", "%20")
                    val obj = getJsonObject("https://fr.wikipedia.org/api/rest_v1/page/summary/$encoded")
                    if (obj != null) {
                        val title = obj.str("title").orEmpty()
                        val extract = obj.str("extract").orEmpty()
                        if (title.isNotBlank() && extract.isNotBlank()) {
                            val thumb = (obj["thumbnail"] as? JsonObject)?.str("source").orEmpty()
                            val pageUrl = ((obj["content_urls"] as? JsonObject)
                                ?.get("desktop") as? JsonObject)?.str("page").orEmpty()
                            list.add(
                                CultureArticleItem(
                                    title = title,
                                    subtitle = obj.str("description").orEmpty().ifBlank { category },
                                    extract = extract,
                                    imageUrl = thumb,
                                    pageUrl = pageUrl,
                                    category = category
                                )
                            )
                        }
                    }
                }
                list.ifEmpty { error("Impossible de charger les articles culturels (vérifiez la connexion Internet).") }
            }
        }

    suspend fun searchBooks(query: String = "cinema histoire science"): Result<List<BookItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val q = URLEncoder.encode(query.ifBlank { "cinema" }, "UTF-8")
                val obj = getJsonObject("https://openlibrary.org/search.json?q=$q&limit=18")
                    ?: error("Bibliothèque Open Library inaccessible hors ligne.")
                val docs = obj["docs"] as? JsonArray ?: error("Aucun résultat trouvé.")
                docs.mapIndexedNotNull { idx, elem ->
                    val doc = elem as? JsonObject ?: return@mapIndexedNotNull null
                    val title = doc.str("title") ?: return@mapIndexedNotNull null
                    val authors = (doc["author_name"] as? JsonArray)
                        ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                        ?.joinToString(", ")
                        .orEmpty()
                        .ifBlank { "Auteur inconnu" }
                    val year = doc.str("first_publish_year").orEmpty()
                    val coverId = doc.str("cover_i")
                    val coverUrl = if (!coverId.isNullOrBlank()) {
                        "https://covers.openlibrary.org/b/id/$coverId-M.jpg"
                    } else ""
                    val key = doc.str("key").orEmpty()
                    val subject = (doc["subject"] as? JsonArray)
                        ?.firstOrNull()
                        ?.let { (it as? JsonPrimitive)?.contentOrNull }
                        .orEmpty()
                    BookItem(
                        id = key.ifBlank { "book_$idx" },
                        title = title,
                        author = authors,
                        year = year,
                        subject = subject,
                        coverUrl = coverUrl,
                        infoUrl = if (key.isNotBlank()) "https://openlibrary.org$key" else ""
                    )
                }.ifEmpty { error("Aucun livre correspondant à « $query ».") }
            }
        }

    suspend fun fetchCinemaDiscovery(query: String = ""): Result<List<CinemaDiscoveryItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = if (query.isBlank()) {
                    "https://api.tvmaze.com/shows?page=0"
                } else {
                    "https://api.tvmaze.com/search/shows?q=${URLEncoder.encode(query, "UTF-8")}"
                }
                val arr = getJsonArray(url)
                val items = arr.take(24).mapNotNull { elem ->
                    val root = elem as? JsonObject ?: return@mapNotNull null
                    val show = (root["show"] as? JsonObject) ?: root
                    val id = show.str("id") ?: return@mapNotNull null
                    val name = show.str("name") ?: return@mapNotNull null
                    val genres = (show["genres"] as? JsonArray)
                        ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                        ?.joinToString(" • ")
                        .orEmpty()
                        .ifBlank { "Cinéma & Séries" }
                    val rating = (show["rating"] as? JsonObject)?.str("average").orEmpty()
                    val img = (show["image"] as? JsonObject)?.let {
                        it.str("original") ?: it.str("medium")
                    }.orEmpty()
                    val rawSummary = show.str("summary").orEmpty()
                        .replace(Regex("<[^>]+>"), "")
                        .trim()
                    CinemaDiscoveryItem(
                        id = id,
                        title = name,
                        genre = genres,
                        rating = rating,
                        premiered = show.str("premiered").orEmpty().take(4),
                        summary = rawSummary,
                        posterUrl = img
                    )
                }
                items.ifEmpty { error("Aucune découverte cinéma disponible (vérifiez la connexion).") }
            }
        }

    private fun parseEvents(arr: JsonArray?): List<SportMatchItem> {
        if (arr == null) return emptyList()
        return arr.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = obj.str("idEvent") ?: return@mapNotNull null
            SportMatchItem(
                id = id,
                league = obj.str("strLeague").orEmpty(),
                homeTeam = obj.str("strHomeTeam").orEmpty(),
                awayTeam = obj.str("strAwayTeam").orEmpty(),
                homeScore = obj.str("intHomeScore").orEmpty(),
                awayScore = obj.str("intAwayScore").orEmpty(),
                dateText = obj.str("dateEvent").orEmpty(),
                timeText = obj.str("strTime").orEmpty().take(5),
                statusText = obj.str("strStatus").orEmpty(),
                venue = obj.str("strVenue").orEmpty(),
                thumbUrl = obj.str("strThumb").orEmpty()
            )
        }
    }

    private fun parseRss(xml: String, sourceName: String): List<NewsArticleItem> {
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        val items = mutableListOf<NewsArticleItem>()
        var insideItem = false
        var title = ""
        var summary = ""
        var link = ""
        var pubDate = ""
        var imageUrl = ""
        var eventType = parser.eventType
        var idx = 0

        while (eventType != XmlPullParser.END_DOCUMENT && items.size < 25) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.orEmpty().lowercase()
                    if (tag == "item" || tag == "entry") {
                        insideItem = true
                        title = ""
                        summary = ""
                        link = ""
                        pubDate = ""
                        imageUrl = ""
                    } else if (insideItem) {
                        when (tag) {
                            "title" -> title = runCatching { parser.nextText() }.getOrDefault("").trim()
                            "description", "summary" -> summary = runCatching { parser.nextText() }.getOrDefault("")
                                .replace(Regex("<[^>]+>"), "").trim()
                            "link" -> {
                                val href = parser.getAttributeValue(null, "href")
                                link = href ?: runCatching { parser.nextText() }.getOrDefault("").trim()
                            }
                            "pubdate", "published", "updated" -> pubDate = runCatching { parser.nextText() }.getOrDefault("").trim()
                            "media:thumbnail", "media:content", "enclosure" -> {
                                val u = parser.getAttributeValue(null, "url")
                                if (!u.isNullOrBlank()) imageUrl = u
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.orEmpty().lowercase()
                    if ((tag == "item" || tag == "entry") && insideItem) {
                        if (title.isNotBlank()) {
                            items.add(
                                NewsArticleItem(
                                    id = "rss_${idx++}_${title.hashCode()}",
                                    title = title,
                                    summary = summary,
                                    source = sourceName,
                                    publishedAt = pubDate.take(16),
                                    linkUrl = link,
                                    imageUrl = imageUrl
                                )
                            )
                        }
                        insideItem = false
                    }
                }
            }
            eventType = parser.next()
        }
        return items
    }

    private fun getJsonObject(url: String): JsonObject? {
        val text = getText(url) ?: return null
        return runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
    }

    private fun getJsonArray(url: String): JsonArray {
        val text = getText(url) ?: return JsonArray(emptyList())
        return runCatching { json.parseToJsonElement(text).jsonArray }.getOrElse { JsonArray(emptyList()) }
    }

    private fun getText(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "LILI8K/1.0 (Android)")
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string()
            }
        }.getOrNull()
    }

    private fun emptyArrayJson(): JsonArray = JsonArray(emptyList())

    private fun JsonObject.str(key: String): String? {
        val elem: JsonElement = this[key] ?: return null
        val prim = elem as? JsonPrimitive ?: return null
        return prim.contentOrNull ?: prim.intOrNull?.toString()
    }

    companion object {
        private val defaultCultureTopics = listOf(
            "Cinéma",
            "Histoire_de_l'art",
            "Astronomie",
            "Architecture_islamique",
            "Musique_classique",
            "Patrimoine_mondial"
        )
        private val defaultCultureCategories = listOf(
            "Cinéma",
            "Beaux-Arts",
            "Sciences",
            "Patrimoine",
            "Musique",
            "Monde"
        )
    }
}
