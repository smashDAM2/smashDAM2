package dades.model

import kotlinx.serialization.Serializable

@Serializable
data class Personatge(
    val id: Int,
    val nom: String,
    val velocitat: Double,
    val forcaSalt: Double,
    val pes: Double,
    val danyAtac: Int,
    val nomHabilitat: String,
    val danyHabilitat: Int,
    val cooldownHabilitat: Int,
    val desbloquejat: Boolean = true
)

@Serializable
data class Plataforma(
    val x: Double,
    val y: Double,
    val amplada: Double,
    val travessable: Boolean = false
)

@Serializable
data class Posicio(val x: Double, val y: Double)

@Serializable
data class Mapa(
    val id: Int,
    val nom: String,
    val amplada: Int,
    val alcada: Int,
    val plataformes: List<Plataforma>,
    val posicionsInicials: List<Posicio> = emptyList(),
    val tema: String = "passadis",
    val fons: String = ""
)

@Serializable
data class Participacio(
    val idJugador: Int,
    val idPersonatge: Int,
    val videsRestants: Int,
    val danyCausat: Int,
    val guanyador: Boolean
)

@Serializable
data class Partida(
    val id: Int,
    val data: String, // ISO-8601, p. ex. "2026-12-13T10:15:00"
    val idMapa: Int,
    val duradaSegons: Int,
    val participacions: List<Participacio>
)
