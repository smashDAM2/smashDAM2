package dades

import dades.model.*

interface PersonatgeRepository {
    fun tots(): List<Personatge>
    fun perId(id: Int): Personatge?
}

interface MapaRepository {
    fun tots(): List<Mapa>
}

interface HistorialRepository {
    fun tot(): List<Partida>
    fun afegir(partida: Partida)
}
