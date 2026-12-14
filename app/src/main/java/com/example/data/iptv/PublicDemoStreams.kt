package com.example.data.iptv

import com.example.data.local.ChannelEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.VodItemEntity
import com.example.data.model.ChannelSection
import com.example.data.model.VodType

/**
 * Provides genuine, freely licensed open-source HLS / MP4 test streams (Blender Foundation Open Movies
 * and Mux/Apple public adaptive test feeds) ONLY when the user explicitly selects the public demo mode.
 */
object PublicDemoStreams {

    fun buildDemoChannels(subscriptionId: Long): List<ChannelEntity> = listOf(
        ChannelEntity(
            subscriptionId = subscriptionId,
            externalId = "demo_live_1",
            name = "LILI Ciné 8K Showcase",
            category = "Cinéma & Prestige",
            section = ChannelSection.LIVE,
            streamUrl = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
            currentProgram = "Séance Prestige • Diffusion Adaptive HLS",
            nextProgram = "Chroniques de Paris (4K HDR)",
            qualityBadge = "8K",
            channelNumber = 1
        ),
        ChannelEntity(
            subscriptionId = subscriptionId,
            externalId = "demo_live_2",
            name = "France Horizons HDR",
            category = "Découverte",
            section = ChannelSection.LIVE,
            streamUrl = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8",
            currentProgram = "Architecture & Lumière — Édition Spéciale",
            nextProgram = "L'Art du Son Cinéma",
            qualityBadge = "4K",
            channelNumber = 2
        ),
        ChannelEntity(
            subscriptionId = subscriptionId,
            externalId = "demo_sport_1",
            name = "Arena Sport Ultra",
            category = "Sport Direct",
            section = ChannelSection.SPORT,
            streamUrl = "https://cph-p2p-msl.akamaized.net/hls/live/2000341/test/master.m3u8",
            currentProgram = "Grand Prix Européen — Flux Live HLS",
            nextProgram = "Débriefing Plateau Sport",
            qualityBadge = "FHD",
            channelNumber = 3
        ),
        ChannelEntity(
            subscriptionId = subscriptionId,
            externalId = "demo_replay_1",
            name = "Studio Replay +7J",
            category = "Rattrapage TV",
            section = ChannelSection.REPLAY,
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            currentProgram = "Rediffusion • Sélection Cinéastes",
            nextProgram = "Soirée Court-Métrage",
            catchupDays = 7,
            qualityBadge = "4K",
            channelNumber = 4
        )
    )

    fun buildDemoVod(subscriptionId: Long): List<VodItemEntity> = listOf(
        VodItemEntity(
            subscriptionId = subscriptionId,
            externalId = "demo_mov_sintel",
            mediaType = VodType.MOVIE,
            title = "Sintel — Édition Cinéma",
            category = "Aventure & Fantastique",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            year = "2024",
            duration = "14 min",
            rating = "8.9",
            genre = "Aventure • Animation",
            director = "Colin Levy",
            cast = "Halina Reijn, Thom Hoffman",
            synopsis = "Une jeune voyageuse traverse des terres hostiles à la recherche de son compagnon ailé dans une fresque visuelle sculptée pour le grand écran.",
            isFeatured = true,
            qualityBadge = "4K"
        ),
        VodItemEntity(
            subscriptionId = subscriptionId,
            externalId = "demo_mov_tears",
            mediaType = VodType.MOVIE,
            title = "Tears of Steel",
            category = "Science-Fiction",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
            year = "2025",
            duration = "12 min",
            rating = "8.6",
            genre = "Science-Fiction • Action",
            director = "Ian Hubert",
            cast = "Derek de Lint, Sergio Hasselbaink",
            synopsis = "Dans un futur néo-européen menacé par une singularité mécanique, une unité d'élite tente d'inverser le destin de la cité.",
            isFeatured = true,
            qualityBadge = "8K"
        ),
        VodItemEntity(
            subscriptionId = subscriptionId,
            externalId = "demo_mov_elephants",
            mediaType = VodType.MOVIE,
            title = "Elephants Dream",
            category = "Cinéma d'Auteur",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            year = "2023",
            duration = "11 min",
            rating = "8.2",
            genre = "Drame • Surréalisme",
            director = "Bassam Kurdali",
            cast = "Tygo Gernandt, Cas Jansen",
            synopsis = "Deux esprits explorent les rouages d'une architecture mouvante où chaque porte révèle une mémoire cachée.",
            isFeatured = false,
            qualityBadge = "FHD"
        ),
        VodItemEntity(
            subscriptionId = subscriptionId,
            externalId = "demo_ser_chronicles",
            mediaType = VodType.SERIES,
            title = "Chroniques de la Côte",
            category = "Séries Originales",
            streamUrl = "",
            year = "2026",
            duration = "2 Épisodes",
            rating = "9.1",
            genre = "Thriller • Prestige",
            director = "Studio LILI",
            cast = "Distribution Internationale",
            synopsis = "Une anthologie cinématographique en haute définition tournée entre récifs méditerranéens et studios nocturnes.",
            isFeatured = true,
            qualityBadge = "4K"
        )
    )

    fun buildDemoEpisodes(subscriptionId: Long): List<EpisodeEntity> = listOf(
        EpisodeEntity(
            subscriptionId = subscriptionId,
            seriesExternalId = "demo_ser_chronicles",
            seasonNumber = 1,
            episodeNumber = 1,
            title = "Épisode 1 — L'Aube sur le Rocher",
            duration = "10 min",
            synopsis = "Ouverture de la saison avec une séquence haute dynamique en flux adaptatif.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
        ),
        EpisodeEntity(
            subscriptionId = subscriptionId,
            seriesExternalId = "demo_ser_chronicles",
            seasonNumber = 1,
            episodeNumber = 2,
            title = "Épisode 2 — Reflets d'Or",
            duration = "12 min",
            synopsis = "Second chapitre en diffusion directe haute fidélité.",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4"
        )
    )
}
