package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

@Serializable
sealed interface LiliRoute {
    @Serializable data object Accueil : LiliRoute
    @Serializable data object LiveTv : LiliRoute
    @Serializable data object Films : LiliRoute
    @Serializable data object Series : LiliRoute
    @Serializable data object Kids : LiliRoute
    @Serializable data object Sport : LiliRoute
    @Serializable data object Replay : LiliRoute
    @Serializable data object Documentaires : LiliRoute
    @Serializable data object Cinema : LiliRoute
    @Serializable data object Culture : LiliRoute
    @Serializable data object Livres : LiliRoute
    @Serializable data object Musique : LiliRoute
    @Serializable data object Actualites : LiliRoute
    @Serializable data object Jeux : LiliRoute
    @Serializable data object Famille : LiliRoute
    @Serializable data object Islam : LiliRoute
    @Serializable data object Ramadan : LiliRoute
    @Serializable data object Favoris : LiliRoute
    @Serializable data object Parametres : LiliRoute
}

enum class LiliNavTab(
    val route: LiliRoute,
    val labelFr: String,
    val subtitleFr: String,
    val icon: ImageVector,
    val testTag: String
) {
    ACCUEIL(LiliRoute.Accueil, "Accueil", "Salon Cinéma 8K", Icons.Rounded.Home, "nav_accueil"),
    LIVE_TV(LiliRoute.LiveTv, "Live TV", "Direct HD & 8K", Icons.Rounded.LiveTv, "nav_live_tv"),
    FILMS(LiliRoute.Films, "Films", "Cinéma VOD", Icons.Rounded.Movie, "nav_films"),
    SERIES(LiliRoute.Series, "Séries", "Saisons & Épisodes", Icons.Rounded.Tv, "nav_series"),
    KIDS(LiliRoute.Kids, "Kids", "Enfants & Animation", Icons.Rounded.ChildCare, "nav_kids"),
    SPORT(LiliRoute.Sport, "Sport", "Matchs, Scores & Direct", Icons.Rounded.SportsSoccer, "nav_sport"),
    REPLAY(LiliRoute.Replay, "Replay", "Rattrapage +7J", Icons.Rounded.History, "nav_replay"),
    DOCUMENTAIRES(LiliRoute.Documentaires, "Documentaires", "Nature, Science & Histoire", Icons.Rounded.Public, "nav_documentaires"),
    CINEMA(LiliRoute.Cinema, "Cinéma", "Découverte & Sorties", Icons.Rounded.Theaters, "nav_cinema"),
    CULTURE(LiliRoute.Culture, "Culture", "Art, Patrimoine & Savoir", Icons.Rounded.Explore, "nav_culture"),
    LIVRES(LiliRoute.Livres, "Livres", "Bibliothèque & Lectures", Icons.Rounded.MenuBook, "nav_livres"),
    MUSIQUE(LiliRoute.Musique, "Musique", "Radio Direct & Audio", Icons.Rounded.MusicNote, "nav_musique"),
    ACTUALITES(LiliRoute.Actualites, "Actualités", "Info Continue & Monde", Icons.Rounded.Newspaper, "nav_actualites"),
    JEUX(LiliRoute.Jeux, "Jeux", "Quiz & Défis TV", Icons.Rounded.SportsEsports, "nav_jeux"),
    FAMILLE(LiliRoute.Famille, "Famille", "Espace Famille Protégé", Icons.Rounded.FamilyRestroom, "nav_famille"),
    ISLAM(LiliRoute.Islam, "Islam / Coran", "Coran, Prière & Qibla", Icons.Rounded.Mosque, "nav_islam"),
    RAMADAN(LiliRoute.Ramadan, "Ramadan", "Imsakiyah, Iftar & Douas", Icons.Rounded.NightlightRound, "nav_ramadan"),
    FAVORIS(LiliRoute.Favoris, "Favoris", "Ma Sélection", Icons.Rounded.Favorite, "nav_favoris"),
    PARAMETRES(LiliRoute.Parametres, "Paramètres", "Abonnements, QR & PIN", Icons.Rounded.Settings, "nav_parametres")
}
