package com.example.ai

import com.example.ui.navigation.LiliNavTab
import java.util.Locale

sealed interface LiliSmartCommand {
    data class OpenTab(val tab: LiliNavTab) : LiliSmartCommand
    data object ReloadVodOnly : LiliSmartCommand
    data object OpenSmartHub : LiliSmartCommand
    data object OpenScreensaver : LiliSmartCommand
    data object ReplayIntro : LiliSmartCommand
}

/**
 * Deterministic multilingual command parser (Arabic, French, English) for instant
 * voice/text navigation inside LILI8K without needing an external LLM round-trip.
 */
object LiliCommandRouter {

    fun parseCommand(rawInput: String): LiliSmartCommand? {
        val text = rawInput.trim().lowercase(Locale.ROOT)
        if (text.isBlank()) return null

        // Action commands
        if (containsAny(text, "recharger vod", "actualiser films", "reload vod", "تحديث الأفلام", "اعادة تحميل الافلام")) {
            return LiliSmartCommand.ReloadVodOnly
        }
        if (containsAny(text, "veille", "économiseur", "screensaver", "شاشة توقف")) {
            return LiliSmartCommand.OpenScreensaver
        }
        if (containsAny(text, "rejouer intro", "replay intro", "إعادة المقدمة", "مقدمة 3d")) {
            return LiliSmartCommand.ReplayIntro
        }

        // Only treat as navigation if short command or explicit navigation verb
        val isShortPhrase = text.split(Regex("\\s+")).size <= 5
        val hasNavVerb = containsAny(
            text,
            "ouvre", "ouvrir", "aller", "affiche", "montre", "open", "go to", "show",
            "افتح", "اذهب", "اعرض", "الانتقال"
        )
        if (!isShortPhrase && !hasNavVerb) return null

        return when {
            containsAny(text, "live", "direct", "chaîne", "chaine", "tv", "بث مباشر", "القنوات") ->
                LiliSmartCommand.OpenTab(LiliNavTab.LIVE_TV)
            containsAny(text, "film", "films", "movie", "movies", "فيلم", "أفلام", "افلام") ->
                LiliSmartCommand.OpenTab(LiliNavTab.FILMS)
            containsAny(text, "série", "serie", "séries", "series", "مسلسل", "مسلسلات") ->
                LiliSmartCommand.OpenTab(LiliNavTab.SERIES)
            containsAny(text, "sport", "foot", "match", "رياضة", "مباريات", "كرة") ->
                LiliSmartCommand.OpenTab(LiliNavTab.SPORT)
            containsAny(text, "kids", "enfant", "enfants", "أطفال", "اطفال") ->
                LiliSmartCommand.OpenTab(LiliNavTab.KIDS)
            containsAny(text, "replay", "rattrapage", "إعادة المشاهدة", "اعادة المشاهدة") ->
                LiliSmartCommand.OpenTab(LiliNavTab.REPLAY)
            containsAny(text, "doc", "documentaire", "وثائقي", "وثائقيات") ->
                LiliSmartCommand.OpenTab(LiliNavTab.DOCUMENTAIRES)
            containsAny(text, "cinéma", "cinema", "سينما") ->
                LiliSmartCommand.OpenTab(LiliNavTab.CINEMA)
            containsAny(text, "culture", "ثقافة") ->
                LiliSmartCommand.OpenTab(LiliNavTab.CULTURE)
            containsAny(text, "livre", "livres", "book", "books", "كتاب", "كتب") ->
                LiliSmartCommand.OpenTab(LiliNavTab.LIVRES)
            containsAny(text, "musique", "radio", "music", "موسيقى", "راديو") ->
                LiliSmartCommand.OpenTab(LiliNavTab.MUSIQUE)
            containsAny(text, "actualité", "actualite", "news", "أخبار", "اخبار") ->
                LiliSmartCommand.OpenTab(LiliNavTab.ACTUALITES)
            containsAny(text, "jeu", "jeux", "quiz", "game", "games", "ألعاب", "العاب") ->
                LiliSmartCommand.OpenTab(LiliNavTab.JEUX)
            containsAny(text, "famille", "family", "عائلة", "العائلة") ->
                LiliSmartCommand.OpenTab(LiliNavTab.FAMILLE)
            containsAny(text, "coran", "islam", "quran", "قرآن", "قران", "إسلام", "اسلام") ->
                LiliSmartCommand.OpenTab(LiliNavTab.ISLAM)
            containsAny(text, "ramadan", "رمضان") ->
                LiliSmartCommand.OpenTab(LiliNavTab.RAMADAN)
            containsAny(text, "favori", "favoris", "favorite", "favorites", "مفضلة", "المفضلة") ->
                LiliSmartCommand.OpenTab(LiliNavTab.FAVORIS)
            containsAny(text, "paramètre", "parametre", "settings", "réglage", "إعدادات", "اعدادات") ->
                LiliSmartCommand.OpenTab(LiliNavTab.PARAMETRES)
            containsAny(text, "accueil", "home", "رئيسية", "الرئيسية") ->
                LiliSmartCommand.OpenTab(LiliNavTab.ACCUEIL)
            else -> null
        }
    }

    private fun containsAny(haystack: String, vararg needles: String): Boolean =
        needles.any { haystack.contains(it) }
}
